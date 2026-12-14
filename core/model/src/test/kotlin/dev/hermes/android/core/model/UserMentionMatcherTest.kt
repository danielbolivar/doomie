package dev.hermes.android.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserMentionMatcherTest {

    @Test
    fun matchesExplicitUserMentionsOnBoundaries() {
        assertTrue(UserMentionMatcher.containsUserMention("@user please check this"))
        assertTrue(UserMentionMatcher.containsUserMention("Hey @user, PR #42 is ready!"))
        assertTrue(UserMentionMatcher.containsUserMention("PING @USER!"))
        assertTrue(UserMentionMatcher.containsUserMention("Need input from `@user` before deploy"))
        assertTrue(UserMentionMatcher.containsUserMention("(cc @user)"))
    }

    @Test
    fun ignoresEmailsAndLongerHandles() {
        assertFalse(UserMentionMatcher.containsUserMention("Contact support@user.com for help"))
        assertFalse(UserMentionMatcher.containsUserMention("Assigned to @username"))
        assertFalse(UserMentionMatcher.containsUserMention("Ping @user-admin and @user_2"))
        assertFalse(UserMentionMatcher.containsUserMention("Regular update with no mention"))
        assertFalse(UserMentionMatcher.containsUserMention(""))
        assertFalse(UserMentionMatcher.containsUserMention(null))
    }
}
