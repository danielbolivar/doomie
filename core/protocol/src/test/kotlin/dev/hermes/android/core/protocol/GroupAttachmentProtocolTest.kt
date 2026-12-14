package dev.hermes.android.core.protocol

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupAttachmentProtocolTest {

    @Test
    fun resolveGroupAttachmentKindAndMime_handlesLargeMarkdownTranscript() {
        val transcript = buildString {
            appendLine("# Meeting Transcript")
            repeat(500) { idx ->
                appendLine("- [00:${idx.toString().padStart(2, '0')}] Revisión de implementación #$idx con acentos áéíóúñ")
            }
        }.toByteArray(Charsets.UTF_8)

        val (kindMd, mimeMd) = HermesGatewayClient.resolveGroupAttachmentKindAndMime(
            bytes = transcript,
            declaredMime = "text/markdown; charset=utf-8",
            isImageHint = false,
        )
        assertEquals("file", kindMd)
        assertEquals("text/markdown", mimeMd)

        val (kindOctet, mimeOctet) = HermesGatewayClient.resolveGroupAttachmentKindAndMime(
            bytes = transcript,
            declaredMime = "application/octet-stream",
            isImageHint = false,
        )
        assertEquals("file", kindOctet)
        assertEquals("text/plain", mimeOctet)
    }

    @Test
    fun resolveGroupAttachmentKindAndMime_sniffsImagesPdfAndBinaryStrictly() {
        val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00)
        assertEquals(
            "image" to "image/png",
            HermesGatewayClient.resolveGroupAttachmentKindAndMime(pngBytes, "image/jpeg", true),
        )

        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        assertEquals(
            "image" to "image/jpeg",
            HermesGatewayClient.resolveGroupAttachmentKindAndMime(jpegBytes, "application/octet-stream", false),
        )

        val pdfBytes = "%PDF-1.7\n...".toByteArray(Charsets.US_ASCII)
        assertEquals(
            "pdf" to "application/pdf",
            HermesGatewayClient.resolveGroupAttachmentKindAndMime(pdfBytes, "application/octet-stream", false),
        )

        // Binary payload with NUL byte falsely labeled text/plain must fall back to application/octet-stream
        val binaryBytes = byteArrayOf(0x00, 0x01, 0x02, 0x7F, 0xFF.toByte())
        assertEquals(
            "file" to "application/octet-stream",
            HermesGatewayClient.resolveGroupAttachmentKindAndMime(binaryBytes, "text/plain", false),
        )
    }

    @Test
    fun groupSendParams_serializesExactManifestFields() {
        val params = GroupSendParams(
            roomId = "room-winpos",
            eventId = "ev-123",
            payload = GroupMessagePayloadDto(
                text = "Revisa el transcript",
                threadId = "ev-123",
                attachments = listOf(
                    GroupAttachmentManifestDto(
                        attachmentId = "att_0123456789abcdef0123456789abcdef",
                        kind = "file",
                        name = "Untitled note_1797237062586.md",
                        size = 42_180L,
                        mime = "text/markdown",
                    ),
                ),
            ),
        )
        val encoded = HermesJson.encodeToString(params)
        val root = HermesJson.parseToJsonElement(encoded) as JsonObject
        val payload = root["payload"] as JsonObject
        val attachments = payload["attachments"] as JsonArray
        assertEquals(1, attachments.size)
        val item = attachments[0] as JsonObject
        assertEquals(setOf("attachment_id", "kind", "name", "size", "mime"), item.keys)
        assertEquals("att_0123456789abcdef0123456789abcdef", (item["attachment_id"] as JsonPrimitive).contentOrNull)
        assertEquals("file", (item["kind"] as JsonPrimitive).contentOrNull)
        assertEquals("Untitled note_1797237062586.md", (item["name"] as JsonPrimitive).contentOrNull)
        assertEquals("text/markdown", (item["mime"] as JsonPrimitive).contentOrNull)
    }

    @Test
    fun groupRoomEventDto_parsesPayloadAttachmentsIntoChatAttachments() {
        val raw = """
            {
              "seq": 42,
              "event_id": "ev-42",
              "kind": "message.user",
              "actor": {"kind": "user", "id": "desktop"},
              "payload": {
                "text": "Transcript adjunto",
                "attachments": [
                  {
                    "attachment_id": "att_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                    "kind": "file",
                    "name": "meeting.md",
                    "size": 12345,
                    "mime": "text/markdown"
                  },
                  {
                    "attachment_id": "att_bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                    "kind": "image",
                    "name": "shot.png",
                    "size": 54321,
                    "mime": "image/png"
                  }
                ]
              }
            }
        """.trimIndent()

        val dto = HermesJson.decodeFromString(GroupRoomEventDto.serializer(), raw)
        val domain = dto.toDomain()

        assertEquals(2, domain.attachments.size)
        assertEquals("meeting.md", domain.attachments[0].name)
        assertEquals("text/markdown", domain.attachments[0].mimeType)
        assertEquals(12345L, domain.attachments[0].sizeBytes)
        assertFalse(domain.attachments[0].isImage)
        assertEquals("shot.png", domain.attachments[1].name)
        assertTrue(domain.attachments[1].isImage)
    }
}
