package dev.hermes.android.data

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.ToolStep

object DemoFixtures {
    val agents: List<AgentProfile> = listOf(
        AgentProfile(
            id = "hermes",
            displayName = "Hermes",
            description = "Everyday companion for quick tasks, notes, and voice chats",
            model = "claude-sonnet-4",
            provider = "anthropic",
            skillCount = 12,
            accentHex = 0xFF46DCA8,
            mood = BuddyMood.IDLE,
            lastSessionId = "sess-hermes-1",
            lastPreview = "Ready whenever you want to review today's plan.",
            lastUpdatedLabel = "Now",
        ),
        AgentProfile(
            id = "chispa",
            displayName = "Chispa",
            description = "Fast coding partner for builds, tests, and PR reviews",
            model = "claude-opus-4",
            provider = "anthropic",
            skillCount = 19,
            accentHex = 0xFF60A5FA,
            mood = BuddyMood.WAITING_APPROVAL,
            lastSessionId = "sess-chispa-1",
            lastPreview = "Waiting for approval to clear stale cache folder",
            lastUpdatedLabel = "2m",
            unreadCount = 1,
            hasPendingApproval = true,
        ),
        AgentProfile(
            id = "compass",
            displayName = "Compass",
            description = "Research buddy for docs, web comparisons, and summaries",
            model = "gemini-2.5-pro",
            provider = "google",
            skillCount = 8,
            accentHex = 0xFFF0B45A,
            mood = BuddyMood.USING_TOOL,
            lastSessionId = "sess-compass-1",
            lastPreview = "Comparing Android PackageInstaller session notes...",
            lastUpdatedLabel = "9m",
        ),
        AgentProfile(
            id = "crumbs",
            displayName = "Crumbs",
            description = "Home automation, calendar, and gentle daily reminders",
            model = "gpt-5-mini",
            provider = "openai",
            skillCount = 6,
            accentHex = 0xFF7DD3FC,
            mood = BuddyMood.HAPPY,
            lastSessionId = "sess-crumbs-1",
            lastPreview = "Morning briefing scheduled for 8:00 AM.",
            lastUpdatedLabel = "Yesterday",
        ),
    )

    val groups: List<GroupRoom> = listOf(
        GroupRoom(
            id = "design-squad",
            name = "Design Squad",
            memberIds = listOf("hermes", "compass"),
            memberNames = listOf("Hermes", "Compass"),
            lastPreview = "Compass: Midnight Mint contrast passes AA across all surfaces.",
            lastUpdatedLabel = "14m",
            unreadCount = 2,
            isActive = true,
        ),
        GroupRoom(
            id = "release-crew",
            name = "Release Crew",
            memberIds = listOf("chispa", "hermes"),
            memberNames = listOf("Chispa", "Hermes"),
            lastPreview = "Chispa: SHA256SUMS.txt verified and ready for GitHub Releases.",
            lastUpdatedLabel = "1h",
        ),
    )

    val projects: List<HermesProject> = listOf(
        HermesProject(
            id = "hermes-android",
            label = "hermes-android",
            agentProfileId = "chispa",
            branch = "main",
            sessionCount = 4,
            lastSessionId = "sess-proj-android",
            lastPreview = "All unit tests green across model, protocol, and updater.",
            lastUpdatedLabel = "5m",
            accentHex = 0xFF46DCA8,
        ),
        HermesProject(
            id = "home-lab",
            label = "home-lab",
            agentProfileId = "hermes",
            branch = "prod",
            sessionCount = 2,
            lastSessionId = "sess-proj-homelab",
            lastPreview = "Tailscale Serve routing checked on port 9120.",
            lastUpdatedLabel = "Yesterday",
            accentHex = 0xFF60A5FA,
        ),
    )

    fun initialSessions(): Map<String, ChatSession> = mapOf(
        "agent:hermes" to ChatSession(
            id = "sess-hermes-1",
            kind = HomeItemKind.AGENT,
            targetId = "hermes",
            title = "Hermes",
            subtitle = "Default companion · Ready",
            agentProfileId = "hermes",
            activeMood = BuddyMood.IDLE,
            messages = listOf(
                ChatMessage(
                    id = "m-h1",
                    author = MessageAuthor.USER,
                    text = "Give me a quick recap of what's lined up for today.",
                    timestampLabel = "09:12",
                ),
                ChatMessage(
                    id = "m-h2",
                    author = MessageAuthor.AGENT,
                    senderName = "Hermes",
                    senderAccentHex = 0xFF46DCA8,
                    text = "You have two items on deck:\n\n1. Finish the Android Gradle build & smoke-test the debug APK.\n2. Tag v0.1.0 on GitHub Releases once you verify it on your phone.\n\nTap the mic anytime if you want to talk through it hands-free.",
                    timestampLabel = "09:12",
                    thinkingText = "Checked active project milestones and prioritized the Android build verification first.",
                    toolSteps = listOf(
                        ToolStep(
                            id = "t-h1",
                            name = "memory_search",
                            preview = "today priorities android",
                            summary = "Found 2 active tasks",
                            durationSeconds = 0.4,
                        ),
                    ),
                ),
            ),
        ),
        "agent:chispa" to ChatSession(
            id = "sess-chispa-1",
            kind = HomeItemKind.AGENT,
            targetId = "chispa",
            title = "Chispa",
            subtitle = "Waiting for your approval",
            agentProfileId = "chispa",
            activeMood = BuddyMood.WAITING_APPROVAL,
            pendingApproval = ApprovalRequest(
                requestId = "req-demo-rm",
                sessionId = "sess-chispa-1",
                toolName = "terminal",
                command = "rm -rf ./build-cache/stale-tmp",
                description = "Delete old temporary build cache before running a clean release build",
                path = "~/projects/hermes-android",
                risk = RiskLevel.HIGH,
                choices = listOf(
                    ApprovalChoice.ONCE,
                    ApprovalChoice.SESSION,
                    ApprovalChoice.ALWAYS,
                    ApprovalChoice.DENY,
                ),
            ),
            messages = listOf(
                ChatMessage(
                    id = "m-c1",
                    author = MessageAuthor.USER,
                    text = "Clean the stale cache and run the unit test suite.",
                    timestampLabel = "09:20",
                ),
                ChatMessage(
                    id = "m-c2",
                    author = MessageAuthor.AGENT,
                    senderName = "Chispa",
                    senderAccentHex = 0xFF60A5FA,
                    text = "I found an old temporary cache directory. Approve this command and I will clear it and kick off the full Gradle test suite.",
                    timestampLabel = "09:20",
                    thinkingText = "The command uses rm -rf, so Hermes flagged it as high risk and paused for explicit human approval.",
                    toolSteps = listOf(
                        ToolStep(
                            id = "t-c1",
                            name = "inspect_workspace",
                            preview = "du -sh build-cache/*",
                            summary = "stale-tmp: 412 MB",
                            durationSeconds = 0.6,
                        ),
                    ),
                ),
            ),
        ),
        "agent:compass" to ChatSession(
            id = "sess-compass-1",
            kind = HomeItemKind.AGENT,
            targetId = "compass",
            title = "Compass",
            subtitle = "Research buddy",
            agentProfileId = "compass",
            activeMood = BuddyMood.USING_TOOL,
            activeToolLabel = "Reading Android PackageInstaller docs",
            messages = listOf(
                ChatMessage(
                    id = "m-co1",
                    author = MessageAuthor.USER,
                    text = "What is the cleanest way to verify APKs from GitHub Releases?",
                    timestampLabel = "09:05",
                ),
                ChatMessage(
                    id = "m-co2",
                    author = MessageAuthor.AGENT,
                    senderName = "Compass",
                    senderAccentHex = 0xFFF0B45A,
                    text = "Fetch `/releases/latest` with `If-None-Match` ETag caching, verify the downloaded APK against `SHA256SUMS.txt` before opening a `PackageInstaller` session, and sign every tag with the same stable keystore stored in GitHub Secrets.",
                    timestampLabel = "09:05",
                    toolSteps = listOf(
                        ToolStep(
                            id = "t-co1",
                            name = "web_search",
                            preview = "Android PackageInstaller Session API self update",
                            summary = "Reviewed Android Developers guide",
                            durationSeconds = 1.2,
                        ),
                    ),
                ),
            ),
        ),
        "group:design-squad" to ChatSession(
            id = "sess-grp-design",
            kind = HomeItemKind.GROUP,
            targetId = "design-squad",
            title = "Design Squad",
            subtitle = "Hermes, Compass · 2 agents",
            groupId = "design-squad",
            activeMood = BuddyMood.IDLE,
            messages = listOf(
                ChatMessage(
                    id = "m-g1",
                    author = MessageAuthor.USER,
                    text = "Does the Midnight Mint palette stay crisp without any glow effects?",
                    timestampLabel = "08:50",
                ),
                ChatMessage(
                    id = "m-g2",
                    author = MessageAuthor.AGENT,
                    senderName = "Hermes",
                    senderAccentHex = 0xFF46DCA8,
                    text = "Yes — flat matte surfaces (#0E1117 and #171B24) with crisp 1dp hairlines let the Mint primary button (#46DCA8) lead every screen cleanly.",
                    timestampLabel = "08:50",
                ),
                ChatMessage(
                    id = "m-g3",
                    author = MessageAuthor.AGENT,
                    senderName = "Compass",
                    senderAccentHex = 0xFFF0B45A,
                    text = "Verified contrast: dark ink #06180F on Mint #46DCA8 is well above WCAG AA, and Amber #F0B45A separates approval cards immediately.",
                    timestampLabel = "08:51",
                ),
            ),
        ),
        "project:hermes-android" to ChatSession(
            id = "sess-proj-android",
            kind = HomeItemKind.PROJECT,
            targetId = "hermes-android",
            title = "hermes-android",
            subtitle = "Project · main · Chispa",
            agentProfileId = "chispa",
            projectId = "hermes-android",
            activeMood = BuddyMood.IDLE,
            messages = listOf(
                ChatMessage(
                    id = "m-p1",
                    author = MessageAuthor.USER,
                    text = "Summarize the current module architecture for this repo.",
                    timestampLabel = "09:02",
                ),
                ChatMessage(
                    id = "m-p2",
                    author = MessageAuthor.AGENT,
                    senderName = "Chispa",
                    senderAccentHex = 0xFF46DCA8,
                    text = "The repo is organized into four clean Gradle modules:\n• `:core:model` — pure Kotlin domain models & risk guardrails\n• `:core:protocol` — Hermes 1.0.x OpenRPC WebSocket & REST client\n• `:core:updater` — GitHub Releases API + SHA-256 + PackageInstaller\n• `:app` — Midnight Mint Compose UI, Voice, and Settings.",
                    timestampLabel = "09:02",
                    toolSteps = listOf(
                        ToolStep(
                            id = "t-p1",
                            name = "project_tree",
                            preview = "hermes-android (main)",
                            summary = "4 Gradle modules indexed",
                            durationSeconds = 0.3,
                        ),
                    ),
                ),
            ),
        ),
    )
}
