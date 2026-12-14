package dev.hermes.android.core.model

/**
 * Structured representation of a Hermes inter-agent relay message persisted as `role = "user"`
 * (e.g. `Message from 🤖 Chief of Staff (@hermes): [no reply needed] Standing rule update...`).
 */
data class InterAgentRelayMessage(
    val senderName: String,
    val senderHandle: String? = null,
    val noReplyNeeded: Boolean = false,
    val previewLine: String = "",
    val bodyMarkdown: String = "",
)

object InterAgentMessageParser {
    // Matches:
    //   "Message from 🤖 Chief of Staff (@hermes): ..."
    //   "[Message from Chief of Staff (@chief)]: ..."
    //   "Message from Builder: ..."
    private val HEADER_REGEX = Regex(
        pattern = """^\[?\s*(?:Message|Note|Direct message|DM)\s+from\s+([^\n:]{1,96}?)\s*\]?\s*:\s*([\s\S]*)$""",
        option = RegexOption.IGNORE_CASE,
    )
    private val HANDLE_REGEX = Regex("""\(@([A-Za-z0-9._-]+)\)""")
    private val NO_REPLY_TAG_REGEX = Regex("""(?i)\s*[\[(]\s*no\s+reply\s+needed\s*[\])]""")
    private val LEADING_EMOJI_REGEX = Regex("""^[^\p{L}\p{N}]+""")

    fun isInterAgentMessage(raw: String): Boolean = parse(raw) != null

    fun parse(raw: String): InterAgentRelayMessage? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val match = HEADER_REGEX.matchEntire(trimmed) ?: return null

        val rawSender = match.groupValues[1].trim()
        val rawBody = match.groupValues[2].trim()
        if (rawSender.isEmpty() || rawBody.isEmpty()) return null

        val handle = HANDLE_REGEX.find(rawSender)?.groupValues?.getOrNull(1)?.trim()?.lowercase()
        val senderNoHandle = HANDLE_REGEX.replace(rawSender, "").trim()
        val cleanSender = LEADING_EMOJI_REGEX.replace(senderNoHandle, "").trim()
            .ifEmpty { handle?.replaceFirstChar { it.uppercase() } ?: "Agent" }

        val noReplyNeeded = NO_REPLY_TAG_REGEX.containsMatchIn(rawBody)
        val cleanedBody = NO_REPLY_TAG_REGEX.replace(rawBody, "")
            .replace(Regex("""[ \t]+:"""), ":")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .trim()
            .ifEmpty { rawBody }

        val firstNonBlankLine = cleanedBody
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        val preview = PreviewTextFormatter.stripMarkdown(firstNonBlankLine)
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimEnd(':')
            .take(120)

        return InterAgentRelayMessage(
            senderName = cleanSender,
            senderHandle = handle,
            noReplyNeeded = noReplyNeeded,
            previewLine = preview,
            bodyMarkdown = cleanedBody,
        )
    }
}
