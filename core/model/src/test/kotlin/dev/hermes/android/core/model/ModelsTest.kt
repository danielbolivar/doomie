package dev.hermes.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    @Test
    fun `high risk approval strips ALWAYS choice as safety guardrail`() {
        val highRisk = ApprovalRequest(
            requestId = "req-1",
            sessionId = "sess-1",
            toolName = "terminal",
            command = "rm -rf ./build-cache",
            risk = RiskLevel.HIGH,
            choices = listOf(
                ApprovalChoice.ONCE,
                ApprovalChoice.SESSION,
                ApprovalChoice.ALWAYS,
                ApprovalChoice.DENY,
            ),
        )

        val secondary = highRisk.effectiveSecondaryChoices()
        assertFalse(secondary.contains(ApprovalChoice.ALWAYS))
        assertTrue(secondary.contains(ApprovalChoice.SESSION))
    }

    @Test
    fun `low risk approval keeps SESSION and ALWAYS when server offers them`() {
        val lowRisk = ApprovalRequest(
            requestId = "req-2",
            sessionId = "sess-1",
            toolName = "terminal",
            command = "./gradlew test",
            risk = RiskLevel.LOW,
            choices = listOf(
                ApprovalChoice.ONCE,
                ApprovalChoice.SESSION,
                ApprovalChoice.ALWAYS,
                ApprovalChoice.DENY,
            ),
        )

        assertEquals(
            listOf(ApprovalChoice.SESSION, ApprovalChoice.ALWAYS),
            lowRisk.effectiveSecondaryChoices(),
        )
    }

    @Test
    fun `sortHomeItems places pinned items first and respects filter and query`() {
        val items = listOf(
            HomeListItem(
                key = "agent:hermes",
                kind = HomeItemKind.AGENT,
                targetId = "hermes",
                title = "Hermes",
                preview = "Ready to help",
                timestampLabel = "Now",
                isPinned = false,
            ),
            HomeListItem(
                key = "group:design",
                kind = HomeItemKind.GROUP,
                targetId = "design",
                title = "Design Squad",
                preview = "Reviewing mockups",
                timestampLabel = "2m",
                isPinned = true,
            ),
            HomeListItem(
                key = "project:android",
                kind = HomeItemKind.PROJECT,
                targetId = "android",
                title = "hermes-android",
                preview = "Gradle build green",
                timestampLabel = "5m",
                isPinned = true,
            ),
        )

        val allSorted = sortHomeItems(items, HomeFilter.ALL, "")
        assertEquals(listOf("group:design", "project:android", "agent:hermes"), allSorted.map { it.key })

        val onlyProjects = sortHomeItems(items, HomeFilter.PROJECTS, "")
        assertEquals(listOf("project:android"), onlyProjects.map { it.key })

        val searched = sortHomeItems(items, HomeFilter.ALL, "gradle")
        assertEquals(listOf("project:android"), searched.map { it.key })
    }
}
