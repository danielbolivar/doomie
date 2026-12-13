package dev.hermes.android.audio

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParakeetDownloadTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `resumes partial download via HTTP Range and 206 Partial Content and verifies SHA-256`() = runBlocking {
        val payload = ByteArray(2048) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val expectedHash = sha256Hex(payload)
        val receivedRanges = mutableListOf<String?>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/model.onnx") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            receivedRanges += range
            val start = range?.removePrefix("bytes=")?.substringBefore('-')?.toIntOrNull()
            if (start != null && start in 1 until payload.size) {
                val slice = payload.copyOfRange(start, payload.size)
                exchange.responseHeaders.add(
                    "Content-Range",
                    "bytes $start-${payload.size - 1}/${payload.size}",
                )
                exchange.sendResponseHeaders(206, slice.size.toLong())
                exchange.responseBody.use { it.write(slice) }
            } else {
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
        }
        server.start()

        try {
            val modelDir = tempFolder.newFolder("parakeet-range")
            val partFile = File(modelDir, "model.onnx.part")
            partFile.writeBytes(payload.copyOfRange(0, 512))

            val spec = ParakeetOnDeviceStt.ModelFileSpec(
                fileName = "model.onnx",
                expectedBytes = payload.size.toLong(),
                minBytes = 1024L,
                sha256 = expectedHash,
            )

            ParakeetOnDeviceStt.downloadAllFilesToDir(
                modelDir = modelDir,
                modelFiles = listOf(spec),
                baseUrl = "http://127.0.0.1:${server.address.port}/",
            )

            assertEquals(listOf("bytes=512-"), receivedRanges)
            val target = File(modelDir, "model.onnx")
            assertTrue(target.isFile)
            assertFalse(partFile.exists())
            assertArrayEquals(payload, target.readBytes())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `restarts cleanly when server responds 200 OK instead of 206 Partial Content`() = runBlocking {
        val payload = ByteArray(1536) { idx -> ((idx * 17 + 3) and 0xFF).toByte() }
        val expectedHash = sha256Hex(payload)
        var requestedRange: String? = null

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/decoder.onnx") { exchange ->
            requestedRange = exchange.requestHeaders.getFirst("Range")
            // Server ignores Range and returns full 200 OK
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()

        try {
            val modelDir = tempFolder.newFolder("parakeet-200")
            val partFile = File(modelDir, "decoder.onnx.part")
            partFile.writeBytes(ByteArray(400) { 0x7F })

            val spec = ParakeetOnDeviceStt.ModelFileSpec(
                fileName = "decoder.onnx",
                expectedBytes = payload.size.toLong(),
                minBytes = 512L,
                sha256 = expectedHash,
            )

            ParakeetOnDeviceStt.downloadAllFilesToDir(
                modelDir = modelDir,
                modelFiles = listOf(spec),
                baseUrl = "http://127.0.0.1:${server.address.port}/",
            )

            assertEquals("bytes=400-", requestedRange)
            val target = File(modelDir, "decoder.onnx")
            assertTrue(target.isFile)
            assertFalse(partFile.exists())
            assertArrayEquals(payload, target.readBytes())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `rejects corrupted file on SHA-256 mismatch and deletes corrupted part file`() = runBlocking {
        val payload = ByteArray(1024) { 0x2A }
        val wrongHash = "0".repeat(64)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/joiner.onnx") { exchange ->
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()

        try {
            val modelDir = tempFolder.newFolder("parakeet-bad-sha")
            val spec = ParakeetOnDeviceStt.ModelFileSpec(
                fileName = "joiner.onnx",
                expectedBytes = payload.size.toLong(),
                minBytes = 512L,
                sha256 = wrongHash,
            )

            var failure: Throwable? = null
            try {
                ParakeetOnDeviceStt.downloadAllFilesToDir(
                    modelDir = modelDir,
                    modelFiles = listOf(spec),
                    baseUrl = "http://127.0.0.1:${server.address.port}/",
                )
            } catch (t: Throwable) {
                failure = t
            }

            assertTrue(failure is IOException)
            assertTrue(failure?.message?.contains("SHA-256", ignoreCase = true) == true)
            assertFalse(File(modelDir, "joiner.onnx").exists())
            assertFalse(File(modelDir, "joiner.onnx.part").exists())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `pinned MODEL_FILES all carry valid 64-char SHA-256 digests`() {
        assertEquals(4, ParakeetOnDeviceStt.MODEL_FILES.size)
        for (spec in ParakeetOnDeviceStt.MODEL_FILES) {
            assertEquals(64, spec.sha256.length)
            assertTrue(spec.sha256.all { it in '0'..'9' || it in 'a'..'f' })
        }
    }

    @Test
    fun `isMeteredNetwork distinguishes cellular metered from unmetered Wi-Fi`() {
        val context = RuntimeEnvironment.getApplication()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = shadowOf(cm)
        val network = cm.activeNetwork!!

        // Metered cellular (missing NET_CAPABILITY_NOT_METERED)
        val meteredCaps = ShadowNetworkCapabilities.newInstance()
        shadowOf(meteredCaps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowCm.setNetworkCapabilities(network, meteredCaps)
        assertTrue(ParakeetOnDeviceStt.isMeteredNetwork(context))

        // Unmetered Wi-Fi
        val wifiCaps = ShadowNetworkCapabilities.newInstance()
        shadowOf(wifiCaps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(wifiCaps).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        shadowCm.setNetworkCapabilities(network, wifiCaps)
        assertFalse(ParakeetOnDeviceStt.isMeteredNetwork(context))
    }

    @Test
    fun `ParakeetDownloadWorker request sets UNMETERED vs CONNECTED constraints and KEEP policy`() {
        val unmeteredReq = ParakeetDownloadWorker.buildRequest(allowMetered = false)
        assertEquals(NetworkType.UNMETERED, unmeteredReq.workSpec.constraints.requiredNetworkType)
        assertFalse(unmeteredReq.workSpec.input.getBoolean(ParakeetDownloadWorker.KEY_ALLOW_METERED, true))

        val meteredReq = ParakeetDownloadWorker.buildRequest(allowMetered = true)
        assertEquals(NetworkType.CONNECTED, meteredReq.workSpec.constraints.requiredNetworkType)
        assertTrue(meteredReq.workSpec.input.getBoolean(ParakeetDownloadWorker.KEY_ALLOW_METERED, false))

        var capturedAllowMetered: Boolean? = null
        var capturedPolicy: ExistingWorkPolicy? = null
        val stt = ParakeetOnDeviceStt(
            modelsRootDir = tempFolder.newFolder("models-root"),
            workEnqueuer = { allowMetered, policy ->
                capturedAllowMetered = allowMetered
                capturedPolicy = policy
            },
        )
        stt.startDownload(allowMetered = true)
        assertEquals(true, capturedAllowMetered)
        assertEquals(ExistingWorkPolicy.KEEP, capturedPolicy)
        assertTrue(stt.modelState.value is ParakeetModelState.Downloading)
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
