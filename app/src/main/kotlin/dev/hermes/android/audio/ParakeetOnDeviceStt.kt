package dev.hermes.android.audio

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableJob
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
import java.security.MessageDigest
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
 *
 * Production downloads are backed by [ParakeetDownloadWorker] (`WorkManager`) with foreground
 * progress notifications, HTTP `Range` `.part` resumption across interruptions, and SHA-256
 * verification against pinned model digests.
 */
class ParakeetOnDeviceStt internal constructor(
    private val modelsRootDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val fileDownloader: (suspend (String, File, (Long) -> Unit) -> Unit)? = null,
    private val transcribeOverride: (suspend (FloatArray, Int) -> String)? = null,
    private val appContext: Context? = null,
    private val modelFiles: List<ModelFileSpec> = MODEL_FILES,
    private val workEnqueuer: ((allowMetered: Boolean, policy: ExistingWorkPolicy) -> Unit)? = null,
    private val workCanceller: (() -> Unit)? = null,
) {
    constructor(
        modelsRootDir: File,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        fileDownloader: (suspend (String, File, (Long) -> Unit) -> Unit)? = null,
        transcribeOverride: (suspend (FloatArray, Int) -> String)? = null,
    ) : this(
        modelsRootDir = modelsRootDir,
        ioDispatcher = ioDispatcher,
        fileDownloader = fileDownloader,
        transcribeOverride = transcribeOverride,
        appContext = null,
    )

    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        modelsRootDir = File(context.applicationContext.filesDir, "models"),
        ioDispatcher = ioDispatcher,
        appContext = context.applicationContext,
    )

    private val modelDir: File = File(modelsRootDir, MODEL_DIR_NAME)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val recognizerMutex = Mutex()
    private val downloadMutex = Mutex()

    @Volatile
    private var recognizer: OfflineRecognizer? = null

    @Volatile
    private var downloadJob: Job? = null

    @Volatile
    private var lastObservedWorkState: WorkInfo.State? = null

    private val _modelState = MutableStateFlow(
        if (isModelReady()) ParakeetModelState.Ready else ParakeetModelState.NotDownloaded,
    )
    val modelState: StateFlow<ParakeetModelState> = _modelState.asStateFlow()

    init {
        if (appContext != null && fileDownloader == null && workEnqueuer == null) {
            observeWorkManagerState(appContext)
        }
    }

    fun isModelReady(): Boolean = isModelReadyInDir(modelDir, modelFiles)

    fun isMeteredNetwork(): Boolean = appContext?.let { isMeteredNetwork(it) } ?: false

    fun startDownload(): Job = startDownload(allowMetered = false)

    fun startDownload(allowMetered: Boolean = false): Job {
        if (isModelReady()) {
            _modelState.value = ParakeetModelState.Ready
            return completedJob()
        }

        if (workEnqueuer != null) {
            val policy = if (allowMetered && lastObservedWorkState == WorkInfo.State.ENQUEUED) {
                ExistingWorkPolicy.REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            }
            val snapshot = computeCurrentDownloadSnapshot(modelDir, modelFiles)
            _modelState.value = ParakeetModelState.Downloading(
                progress = snapshot.progress,
                downloadedMb = snapshot.downloadedMb,
                totalMb = snapshot.totalMb,
            )
            workEnqueuer.invoke(allowMetered, policy)
            return completedJob()
        }

        val ctx = appContext
        if (ctx != null && fileDownloader == null) {
            val policy = if (allowMetered && lastObservedWorkState == WorkInfo.State.ENQUEUED) {
                ExistingWorkPolicy.REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            }
            val snapshot = computeCurrentDownloadSnapshot(modelDir, modelFiles)
            _modelState.value = ParakeetModelState.Downloading(
                progress = snapshot.progress,
                downloadedMb = snapshot.downloadedMb,
                totalMb = snapshot.totalMb,
            )
            ParakeetDownloadWorker.enqueue(
                context = ctx,
                allowMetered = allowMetered,
                existingWorkPolicy = policy,
            )
            return completedJob()
        }

        downloadJob?.takeIf { it.isActive }?.let { return it }
        val job = scope.launch {
            downloadModel()
        }
        downloadJob = job
        return job
    }

    suspend fun downloadModel(
        onProgress: (suspend (progress: Float, downloadedMb: Int, totalMb: Int, verifying: Boolean) -> Unit)? = null,
    ): Result<Unit> = downloadMutex.withLock {
        return withContext(ioDispatcher) {
            if (isModelReady() && verifyExistingFilesIfNeeded()) {
                _modelState.value = ParakeetModelState.Ready
                return@withContext Result.success(Unit)
            }
            try {
                downloadAllFilesToDir(
                    modelDir = modelDir,
                    modelFiles = modelFiles,
                    fileDownloader = fileDownloader,
                    onStateUpdate = { state ->
                        _modelState.value = state
                    },
                    onProgress = onProgress,
                )
                _modelState.value = if (isModelReady()) {
                    ParakeetModelState.Ready
                } else {
                    ParakeetModelState.Error("Parakeet model files are incomplete.")
                }
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                cleanupLegacyTmpFiles(modelDir)
                _modelState.value = if (isModelReady()) ParakeetModelState.Ready else ParakeetModelState.NotDownloaded
                throw cancelled
            } catch (t: Throwable) {
                cleanupLegacyTmpFiles(modelDir)
                _modelState.value = ParakeetModelState.Error(t.message ?: "Failed to download Parakeet model")
                Result.failure(t)
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        workCanceller?.invoke()
        appContext?.let { ctx ->
            runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(ParakeetDownloadWorker.WORK_NAME) }
        }
        cleanupLegacyTmpFiles(modelDir)
        _modelState.value = if (isModelReady()) ParakeetModelState.Ready else ParakeetModelState.NotDownloaded
    }

    suspend fun deleteModel() {
        downloadJob?.cancel()
        downloadJob = null
        workCanceller?.invoke()
        appContext?.let { ctx ->
            runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(ParakeetDownloadWorker.WORK_NAME) }
        }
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

    private suspend fun verifyExistingFilesIfNeeded(): Boolean {
        for (spec in modelFiles) {
            val file = File(modelDir, spec.fileName)
            if (!file.isFile || file.length() < spec.minBytes) return false
            if (spec.sha256.isNotBlank()) {
                val ok = runCatching { verifyFileSha256(file, spec.sha256) }.getOrDefault(false)
                if (!ok) {
                    file.delete()
                    return false
                }
            }
        }
        return true
    }

    private fun observeWorkManagerState(context: Context) {
        scope.launch {
            runCatching {
                val wm = WorkManager.getInstance(context)
                wm.getWorkInfosForUniqueWorkFlow(ParakeetDownloadWorker.WORK_NAME).collect { infos ->
                    val info = infos.firstOrNull() ?: return@collect
                    lastObservedWorkState = info.state
                    when (info.state) {
                        WorkInfo.State.ENQUEUED,
                        WorkInfo.State.BLOCKED,
                        WorkInfo.State.RUNNING,
                        -> {
                            val totalMb = info.progress.getInt(
                                ParakeetDownloadWorker.KEY_TOTAL_MB,
                                ESTIMATED_TOTAL_MB,
                            ).coerceAtLeast(1)
                            val fallback = computeCurrentDownloadSnapshot(modelDir, modelFiles)
                            val progress = if (info.progress.keyValueMap.containsKey(ParakeetDownloadWorker.KEY_PROGRESS)) {
                                info.progress.getFloat(ParakeetDownloadWorker.KEY_PROGRESS, fallback.progress)
                            } else {
                                fallback.progress
                            }
                            val downloadedMb = if (info.progress.keyValueMap.containsKey(ParakeetDownloadWorker.KEY_DOWNLOADED_MB)) {
                                info.progress.getInt(ParakeetDownloadWorker.KEY_DOWNLOADED_MB, fallback.downloadedMb)
                            } else {
                                fallback.downloadedMb
                            }
                            _modelState.value = ParakeetModelState.Downloading(
                                progress = progress.coerceIn(0f, 0.99f),
                                downloadedMb = downloadedMb.coerceAtLeast(0),
                                totalMb = totalMb,
                            )
                        }

                        WorkInfo.State.SUCCEEDED -> {
                            _modelState.value = if (isModelReady()) {
                                ParakeetModelState.Ready
                            } else {
                                ParakeetModelState.Error("Parakeet model files are incomplete.")
                            }
                        }

                        WorkInfo.State.FAILED -> {
                            val msg = info.outputData.getString(ParakeetDownloadWorker.KEY_ERROR_MESSAGE)
                                ?: "Failed to download Parakeet model"
                            _modelState.value = ParakeetModelState.Error(msg)
                        }

                        WorkInfo.State.CANCELLED -> {
                            _modelState.value = if (isModelReady()) {
                                ParakeetModelState.Ready
                            } else {
                                ParakeetModelState.NotDownloaded
                            }
                        }
                    }
                }
            }
        }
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

    private fun completedJob(): CompletableJob = Job().apply { complete() }

    internal data class ModelFileSpec(
        val fileName: String,
        val expectedBytes: Long,
        val minBytes: Long,
        val sha256: String = "",
    )

    internal data class DownloadProgressSnapshot(
        val progress: Float,
        val downloadedMb: Int,
        val totalMb: Int,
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

        // Verified SHA-256 digests from csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8
        internal const val SHA256_ENCODER =
            "269c3819b33395c9a85b68afa6378d76cb52ccb2f38cb9e657285c23e0a1ebe8"
        internal const val SHA256_DECODER =
            "0222a86147299d4dee90edf95b6d13827edb42ad8b7c9cf0b2582f030937c0b5"
        internal const val SHA256_JOINER =
            "cbd02f3696e9944970111fb439d9c3fd365a80374565f13f2b9c7007d253fc98"
        internal const val SHA256_TOKENS =
            "d58544679ea4bc6ac563d1f545eb7d474bd6cfa467f0a6e2c1dc1c7d37e3c35d"

        private const val BYTES_PER_MB = 1024L * 1024L
        private const val MAX_REDIRECTS = 8
        private const val PROGRESS_EMIT_INTERVAL_BYTES = 256L * 1024L

        internal val MODEL_FILES = listOf(
            ModelFileSpec(
                fileName = FILE_ENCODER,
                expectedBytes = 653_312_901L,
                minBytes = 100_000_000L,
                sha256 = SHA256_ENCODER,
            ),
            ModelFileSpec(
                fileName = FILE_DECODER,
                expectedBytes = 11_845_274L,
                minBytes = 1_000_000L,
                sha256 = SHA256_DECODER,
            ),
            ModelFileSpec(
                fileName = FILE_JOINER,
                expectedBytes = 6_355_277L,
                minBytes = 500_000L,
                sha256 = SHA256_JOINER,
            ),
            ModelFileSpec(
                fileName = FILE_TOKENS,
                expectedBytes = 93_939L,
                minBytes = 1_000L,
                sha256 = SHA256_TOKENS,
            ),
        )

        /**
         * Returns `true` if the active system network is metered (e.g., cellular data) so the UI
         * can prompt before downloading ~640 MB of model weights.
         */
        @Suppress("DEPRECATION")
        fun isMeteredNetwork(context: Context): Boolean {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork
            val caps = activeNetwork?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }
            if (caps != null) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
                    return false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED)
                ) {
                    return false
                }
                return true
            }
            return cm.isActiveNetworkMetered
        }

        internal fun isModelReadyInDir(
            modelDir: File,
            modelFiles: List<ModelFileSpec> = MODEL_FILES,
        ): Boolean = modelFiles.all { spec ->
            val file = File(modelDir, spec.fileName)
            file.isFile && file.length() >= spec.minBytes
        }

        internal fun computeCurrentDownloadSnapshot(
            modelDir: File,
            modelFiles: List<ModelFileSpec> = MODEL_FILES,
        ): DownloadProgressSnapshot {
            val totalBytes = modelFiles.sumOf { it.expectedBytes.coerceAtLeast(it.minBytes) }.coerceAtLeast(1L)
            val totalMb = (totalBytes / BYTES_PER_MB).toInt().coerceAtLeast(1)
            var downloadedBytes = 0L
            for (spec in modelFiles) {
                val targetFile = File(modelDir, spec.fileName)
                val partFile = File(modelDir, "${spec.fileName}.part")
                downloadedBytes += when {
                    targetFile.isFile && targetFile.length() >= spec.minBytes -> targetFile.length()
                    partFile.isFile -> partFile.length()
                    else -> 0L
                }
            }
            val progress = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
            val downloadedMb = (downloadedBytes / BYTES_PER_MB).toInt().coerceAtLeast(0)
            return DownloadProgressSnapshot(
                progress = progress,
                downloadedMb = downloadedMb,
                totalMb = totalMb,
            )
        }

        internal suspend fun downloadAllFilesToDir(
            modelDir: File,
            modelFiles: List<ModelFileSpec> = MODEL_FILES,
            baseUrl: String = MODEL_BASE_URL,
            fileDownloader: (suspend (String, File, (Long) -> Unit) -> Unit)? = null,
            onStateUpdate: (ParakeetModelState) -> Unit = {},
            onProgress: (suspend (progress: Float, downloadedMb: Int, totalMb: Int, verifying: Boolean) -> Unit)? = null,
        ) {
            modelDir.mkdirs()
            cleanupLegacyTmpFiles(modelDir)

            val totalBytes = modelFiles.sumOf { it.expectedBytes.coerceAtLeast(it.minBytes) }.coerceAtLeast(1L)
            val totalMb = (totalBytes / BYTES_PER_MB).toInt().coerceAtLeast(1)
            var completedBeforeCurrent = 0L

            val initialSnapshot = computeCurrentDownloadSnapshot(modelDir, modelFiles)
            onStateUpdate(
                ParakeetModelState.Downloading(
                    progress = initialSnapshot.progress,
                    downloadedMb = initialSnapshot.downloadedMb,
                    totalMb = totalMb,
                ),
            )
            onProgress?.invoke(initialSnapshot.progress, initialSnapshot.downloadedMb, totalMb, false)

            for (spec in modelFiles) {
                coroutineContext.ensureActive()
                val targetFile = File(modelDir, spec.fileName)
                if (targetFile.isFile && targetFile.length() >= spec.minBytes) {
                    val checksumValid = spec.sha256.isBlank() || verifyFileSha256(targetFile, spec.sha256)
                    if (checksumValid) {
                        completedBeforeCurrent += targetFile.length()
                        val progress = (completedBeforeCurrent.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                        val downloadedMb = (completedBeforeCurrent / BYTES_PER_MB).toInt()
                        onStateUpdate(
                            ParakeetModelState.Downloading(
                                progress = progress,
                                downloadedMb = downloadedMb,
                                totalMb = totalMb,
                            ),
                        )
                        onProgress?.invoke(progress, downloadedMb, totalMb, false)
                        continue
                    } else {
                        targetFile.delete()
                    }
                }

                val partFile = File(modelDir, "${spec.fileName}.part")
                val url = baseUrl + spec.fileName

                val emitBytes: suspend (Long) -> Unit = { fileBytes ->
                    val soFar = completedBeforeCurrent + fileBytes
                    val progress = (soFar.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                    val downloadedMb = (soFar / BYTES_PER_MB).toInt()
                    onStateUpdate(
                        ParakeetModelState.Downloading(
                            progress = progress,
                            downloadedMb = downloadedMb,
                            totalMb = totalMb,
                        ),
                    )
                    onProgress?.invoke(progress, downloadedMb, totalMb, false)
                }

                val hadResumedPart = partFile.isFile && partFile.length() > 0L
                if (fileDownloader != null) {
                    if (partFile.exists()) partFile.delete()
                    fileDownloader.invoke(url, partFile) { fileBytes ->
                        val soFar = completedBeforeCurrent + fileBytes
                        val progress = (soFar.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                        val downloadedMb = (soFar / BYTES_PER_MB).toInt()
                        onStateUpdate(
                            ParakeetModelState.Downloading(
                                progress = progress,
                                downloadedMb = downloadedMb,
                                totalMb = totalMb,
                            ),
                        )
                    }
                } else {
                    downloadFileWithRangeResume(
                        initialUrl = url,
                        partFile = partFile,
                        spec = spec,
                        onBytesRead = emitBytes,
                    )
                }

                if (!partFile.isFile || partFile.length() < spec.minBytes) {
                    throw IOException("Downloaded ${spec.fileName} is incomplete (${partFile.length()} bytes)")
                }

                if (spec.sha256.isNotBlank()) {
                    val soFar = completedBeforeCurrent + partFile.length()
                    val progress = (soFar.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                    val downloadedMb = (soFar / BYTES_PER_MB).toInt()
                    onProgress?.invoke(progress, downloadedMb, totalMb, true)

                    var checksumOk = verifyFileSha256(partFile, spec.sha256)
                    if (!checksumOk && hadResumedPart && fileDownloader == null) {
                        // A stale/corrupted .part from an earlier interrupted run can cause SHA-256 mismatch
                        // after HTTP Range resume — wipe it cleanly and retry once from byte 0.
                        partFile.delete()
                        downloadFileWithRangeResume(
                            initialUrl = url,
                            partFile = partFile,
                            spec = spec,
                            onBytesRead = emitBytes,
                        )
                        checksumOk = partFile.isFile &&
                            partFile.length() >= spec.minBytes &&
                            verifyFileSha256(partFile, spec.sha256)
                    }
                    if (!checksumOk) {
                        partFile.delete()
                        throw IOException("SHA-256 checksum mismatch for ${spec.fileName}")
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                completedBeforeCurrent += targetFile.length()
            }
        }

        internal suspend fun downloadFileWithRangeResume(
            initialUrl: String,
            partFile: File,
            spec: ModelFileSpec,
            onBytesRead: suspend (Long) -> Unit,
        ) {
            partFile.parentFile?.mkdirs()

            if (partFile.isFile && spec.expectedBytes > 0L) {
                val len = partFile.length()
                if (len == spec.expectedBytes) {
                    onBytesRead(len)
                    return
                }
                if (len > spec.expectedBytes) {
                    partFile.delete()
                }
            }

            var retryWithoutRange = false
            for (attempt in 0..1) {
                coroutineContext.ensureActive()
                val existingOffset = if (!retryWithoutRange && partFile.isFile) partFile.length() else 0L
                val result = performRangeHttpGet(
                    initialUrl = initialUrl,
                    partFile = partFile,
                    requestedOffset = existingOffset,
                    spec = spec,
                    onBytesRead = onBytesRead,
                )
                if (result == RangeAttemptResult.RETRY_FROM_ZERO) {
                    partFile.delete()
                    retryWithoutRange = true
                    continue
                }
                return
            }
        }

        private enum class RangeAttemptResult {
            COMPLETED,
            RETRY_FROM_ZERO,
        }

        private suspend fun performRangeHttpGet(
            initialUrl: String,
            partFile: File,
            requestedOffset: Long,
            spec: ModelFileSpec,
            onBytesRead: suspend (Long) -> Unit,
        ): RangeAttemptResult {
            var currentUrl = initialUrl
            var redirects = 0
            var connection: HttpURLConnection? = null
            try {
                var responseCode = -1
                while (redirects < MAX_REDIRECTS) {
                    coroutineContext.ensureActive()
                    val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 20_000
                        readTimeout = 60_000
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "Doomie-Android/ParakeetSTT")
                        if (requestedOffset > 0L) {
                            setRequestProperty("Range", "bytes=$requestedOffset-")
                        }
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
                    responseCode = code
                    connection = conn
                    break
                }

                val activeConn = connection ?: throw IOException("Too many redirects downloading ${spec.fileName}")

                if (responseCode == 416) {
                    activeConn.disconnect()
                    if (partFile.isFile && partFile.length() >= spec.minBytes &&
                        (spec.sha256.isBlank() || verifyFileSha256(partFile, spec.sha256))
                    ) {
                        onBytesRead(partFile.length())
                        return RangeAttemptResult.COMPLETED
                    }
                    return RangeAttemptResult.RETRY_FROM_ZERO
                }

                if (responseCode != HttpURLConnection.HTTP_OK && responseCode != HttpURLConnection.HTTP_PARTIAL) {
                    activeConn.disconnect()
                    throw IOException("HTTP $responseCode while downloading ${spec.fileName}")
                }

                val appendMode: Boolean
                var total: Long
                if (responseCode == HttpURLConnection.HTTP_PARTIAL && requestedOffset > 0L) {
                    val contentRange = activeConn.getHeaderField("Content-Range")
                    val rangeStart = parseContentRangeStart(contentRange)
                    when {
                        rangeStart == null || rangeStart == requestedOffset -> {
                            appendMode = true
                            total = requestedOffset
                        }
                        rangeStart == 0L -> {
                            appendMode = false
                            total = 0L
                        }
                        else -> {
                            activeConn.disconnect()
                            return RangeAttemptResult.RETRY_FROM_ZERO
                        }
                    }
                } else {
                    // HTTP 200 OK (or requestedOffset == 0): server returned full body from byte 0
                    appendMode = false
                    total = 0L
                }

                activeConn.inputStream.use { input ->
                    FileOutputStream(partFile, appendMode).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastEmitted = total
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
                return RangeAttemptResult.COMPLETED
            } finally {
                connection?.disconnect()
            }
        }

        internal fun parseContentRangeStart(header: String?): Long? {
            if (header.isNullOrBlank()) return null
            val trimmed = header.trim()
            if (!trimmed.startsWith("bytes ", ignoreCase = true)) return null
            val spec = trimmed.substring(6).trim().substringBefore('/')
            val startStr = spec.substringBefore('-').trim()
            return startStr.toLongOrNull()
        }

        internal suspend fun verifyFileSha256(file: File, expectedSha256: String): Boolean {
            if (!file.isFile) return false
            val expected = expectedSha256.trim().lowercase()
            if (expected.isBlank()) return true
            val actual = computeFileSha256(file)
            return actual == expected
        }

        internal suspend fun computeFileSha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            file.inputStream().use { input ->
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) md.update(buffer, 0, read)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        private fun cleanupLegacyTmpFiles(modelDir: File) {
            runCatching {
                modelDir.listFiles { file -> file.name.endsWith(".tmp") }?.forEach { it.delete() }
            }
        }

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
