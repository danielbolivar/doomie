package dev.hermes.android.audio

import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

/**
 * Download and readiness state for the on-device NVIDIA Parakeet TDT 0.6B v3 INT8 model.
 */
sealed interface ParakeetModelState {
    data object NotDownloaded : ParakeetModelState
    data class Downloading(
        val progress: Float,
        val downloadedMb: Int,
        val totalMb: Int,
    ) : ParakeetModelState

    data object Ready : ParakeetModelState
    data class Error(val message: String) : ParakeetModelState
}

/**
 * On-device speech-to-text powered by NVIDIA Parakeet TDT 0.6B v3 INT8 via `sherpa-onnx`.
 *
 * Model files (~640 MB total, multilingual Spanish + English + 23 EU languages) are downloaded
 * on demand into `context.filesDir/models/parakeet-tdt-0.6b-v3-int8` so the APK stays small.
 */
class ParakeetOnDeviceStt(
    private val modelsRootDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val fileDownloader: (suspend (String, File, (Long) -> Unit) -> Unit)? = null,
    private val transcribeOverride: (suspend (FloatArray, Int) -> String)? = null,
) {
    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        modelsRootDir = File(context.applicationContext.filesDir, "models"),
        ioDispatcher = ioDispatcher,
    )

    private val modelDir: File = File(modelsRootDir, MODEL_DIR_NAME)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val recognizerMutex = Mutex()
    private val downloadMutex = Mutex()

    @Volatile
    private var recognizer: OfflineRecognizer? = null

    @Volatile
    private var downloadJob: Job? = null

    private val _modelState = MutableStateFlow(
        if (isModelReady()) ParakeetModelState.Ready else ParakeetModelState.NotDownloaded,
    )
    val modelState: StateFlow<ParakeetModelState> = _modelState.asStateFlow()

    fun isModelReady(): Boolean = MODEL_FILES.all { spec ->
        val file = File(modelDir, spec.fileName)
        file.isFile && file.length() >= spec.minBytes
    }

    fun startDownload(): Job {
        downloadJob?.takeIf { it.isActive }?.let { return it }
        val job = scope.launch {
            downloadModel()
        }
        downloadJob = job
        return job
    }

    suspend fun downloadModel(): Result<Unit> = downloadMutex.withLock {
        if (isModelReady()) {
            _modelState.value = ParakeetModelState.Ready
            return Result.success(Unit)
        }
        return withContext(ioDispatcher) {
            try {
                modelDir.mkdirs()
                val totalBytes = MODEL_FILES.sumOf { it.expectedBytes }
                val totalMb = (totalBytes / BYTES_PER_MB).toInt().coerceAtLeast(1)
                var completedBeforeCurrent = 0L

                _modelState.value = ParakeetModelState.Downloading(
                    progress = 0f,
                    downloadedMb = 0,
                    totalMb = totalMb,
                )

                for (spec in MODEL_FILES) {
                    coroutineContext.ensureActive()
                    val targetFile = File(modelDir, spec.fileName)
                    if (targetFile.isFile && targetFile.length() >= spec.minBytes) {
                        completedBeforeCurrent += targetFile.length()
                        val progress = (completedBeforeCurrent.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        _modelState.value = ParakeetModelState.Downloading(
                            progress = progress,
                            downloadedMb = (completedBeforeCurrent / BYTES_PER_MB).toInt(),
                            totalMb = totalMb,
                        )
                        continue
                    }

                    val tmpFile = File(modelDir, "${spec.fileName}.tmp")
                    if (tmpFile.exists()) tmpFile.delete()

                    val url = MODEL_BASE_URL + spec.fileName
                    val onChunkProgress: (Long) -> Unit = { fileBytes ->
                        val soFar = completedBeforeCurrent + fileBytes
                        val progress = (soFar.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                        _modelState.value = ParakeetModelState.Downloading(
                            progress = progress,
                            downloadedMb = (soFar / BYTES_PER_MB).toInt(),
                            totalMb = totalMb,
                        )
                    }

                    if (fileDownloader != null) {
                        fileDownloader.invoke(url, tmpFile, onChunkProgress)
                    } else {
                        downloadFileFollowingRedirects(url, tmpFile, onChunkProgress)
                    }

                    if (!tmpFile.isFile || tmpFile.length() < spec.minBytes) {
                        tmpFile.delete()
                        throw IOException("Downloaded ${spec.fileName} is incomplete (${tmpFile.length()} bytes)")
                    }
                    if (targetFile.exists()) targetFile.delete()
                    if (!tmpFile.renameTo(targetFile)) {
                        tmpFile.copyTo(targetFile, overwrite = true)
                        tmpFile.delete()
                    }
                    completedBeforeCurrent += targetFile.length()
                }

                _modelState.value = if (isModelReady()) {
                    ParakeetModelState.Ready
                } else {
                    ParakeetModelState.Error("Parakeet model files are incomplete.")
                }
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                cleanupTempFiles()
                _modelState.value = if (isModelReady()) ParakeetModelState.Ready else ParakeetModelState.NotDownloaded
                throw cancelled
            } catch (t: Throwable) {
                cleanupTempFiles()
                _modelState.value = ParakeetModelState.Error(t.message ?: "Failed to download Parakeet model")
                Result.failure(t)
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        cleanupTempFiles()
        _modelState.value = if (isModelReady()) ParakeetModelState.Ready else ParakeetModelState.NotDownloaded
    }

    suspend fun deleteModel() {
        downloadJob?.cancel()
        downloadJob = null
        recognizerMutex.withLock {
            runCatching { recognizer?.release() }
            recognizer = null
        }
        withContext(ioDispatcher) {
            runCatching { modelDir.deleteRecursively() }
        }
        _modelState.value = ParakeetModelState.NotDownloaded
    }

    suspend fun transcribePcm16(
        pcm16Bytes: ByteArray,
        sampleRateHz: Int = VoiceStreamEngine.DEFAULT_STT_SAMPLE_RATE,
    ): Result<String> = withContext(ioDispatcher) {
        if (pcm16Bytes.size < 2) {
            return@withContext Result.success("")
        }
        val samples = pcm16LeToFloatArray(pcm16Bytes)
        if (transcribeOverride != null) {
            return@withContext runCatching { transcribeOverride.invoke(samples, sampleRateHz).trim() }
        }
        if (!isModelReady()) {
            _modelState.value = ParakeetModelState.NotDownloaded
            return@withContext Result.failure(
                IllegalStateException("Parakeet model is not downloaded on this device."),
            )
        }
        runCatching {
            recognizerMutex.withLock {
                val engine = recognizer ?: createRecognizer().also { recognizer = it }
                val stream = engine.createStream()
                try {
                    stream.acceptWaveform(samples, sampleRateHz)
                    engine.decode(stream)
                    engine.getResult(stream).text.trim()
                } finally {
                    runCatching { stream.release() }
                }
            }
        }
    }

    fun release() {
        downloadJob?.cancel()
        downloadJob = null
        runCatching { recognizer?.release() }
        recognizer = null
    }

    private fun createRecognizer(): OfflineRecognizer {
        val encoderPath = File(modelDir, FILE_ENCODER).absolutePath
        val decoderPath = File(modelDir, FILE_DECODER).absolutePath
        val joinerPath = File(modelDir, FILE_JOINER).absolutePath
        val tokensPath = File(modelDir, FILE_TOKENS).absolutePath

        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(
                sampleRate = VoiceStreamEngine.DEFAULT_STT_SAMPLE_RATE,
                featureDim = 80,
            ),
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = encoderPath,
                    decoder = decoderPath,
                    joiner = joinerPath,
                ),
                tokens = tokensPath,
                numThreads = threads,
                debug = false,
                modelType = "nemo_transducer",
            ),
            decodingMethod = "greedy_search",
        )
        return OfflineRecognizer(assetManager = null, config = config)
    }

    private fun cleanupTempFiles() {
        runCatching {
            modelDir.listFiles { file -> file.name.endsWith(".tmp") }?.forEach { it.delete() }
        }
    }

    private suspend fun downloadFileFollowingRedirects(
        initialUrl: String,
        targetFile: File,
        onBytesRead: (Long) -> Unit,
    ) {
        var currentUrl = initialUrl
        var redirects = 0
        var connection: HttpURLConnection? = null
        try {
            while (redirects < MAX_REDIRECTS) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Doomie-Android/ParakeetSTT")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IOException("Redirect without Location header (HTTP $code)")
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IOException("HTTP $code while downloading ${targetFile.name}")
                }
                connection = conn
                break
            }
            val activeConn = connection ?: throw IOException("Too many redirects downloading ${targetFile.name}")
            activeConn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    var lastEmitted = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                        if (total - lastEmitted >= PROGRESS_EMIT_INTERVAL_BYTES) {
                            lastEmitted = total
                            onBytesRead(total)
                        }
                    }
                    onBytesRead(total)
                    output.flush()
                }
            }
        } finally {
            connection?.disconnect()
        }
    }

    internal data class ModelFileSpec(
        val fileName: String,
        val expectedBytes: Long,
        val minBytes: Long,
    )

    companion object {
        const val MODEL_DIR_NAME = "parakeet-tdt-0.6b-v3-int8"
        const val MODEL_BASE_URL =
            "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8/resolve/main/"
        const val ESTIMATED_TOTAL_MB = 640

        private const val FILE_ENCODER = "encoder.int8.onnx"
        private const val FILE_DECODER = "decoder.int8.onnx"
        private const val FILE_JOINER = "joiner.int8.onnx"
        private const val FILE_TOKENS = "tokens.txt"

        private const val BYTES_PER_MB = 1024L * 1024L
        private const val MAX_REDIRECTS = 8
        private const val PROGRESS_EMIT_INTERVAL_BYTES = 256L * 1024L

        internal val MODEL_FILES = listOf(
            ModelFileSpec(FILE_ENCODER, expectedBytes = 652_282_294L, minBytes = 100_000_000L),
            ModelFileSpec(FILE_DECODER, expectedBytes = 11_845_274L, minBytes = 1_000_000L),
            ModelFileSpec(FILE_JOINER, expectedBytes = 6_355_277L, minBytes = 500_000L),
            ModelFileSpec(FILE_TOKENS, expectedBytes = 93_939L, minBytes = 1_000L),
        )

        fun pcm16LeToFloatArray(pcmBytes: ByteArray): FloatArray {
            val sampleCount = pcmBytes.size / 2
            val out = FloatArray(sampleCount)
            val buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                out[i] = (buffer.short.toInt() / 32768f).coerceIn(-1f, 1f)
            }
            return out
        }
    }
}
