package dev.hermes.android.core.model

/**
 * Matches explicit `@user` mentions (including backtick-wrapped `` `@user` ``) on word/punctuation
 * boundaries while ignoring email addresses (`foo@user.com`) and longer handles (`@username`).
 */
object UserMentionMatcher {
    private val USER_MENTION_REGEX = Regex(
        pattern = """(?i)(?:^|[\s(\[{"'`,])@user(?![\p{L}\p{N}_-])""",
    )

    fun containsUserMention(text: String?): Boolean {
        if (text.isNullOrBlank() || '@' !in text) return false
        return USER_MENTION_REGEX.containsMatchIn(text)
    }
}
