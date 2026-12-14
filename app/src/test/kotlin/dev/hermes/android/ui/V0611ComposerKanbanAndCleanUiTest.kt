package dev.hermes.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.PreviewTextFormatter
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.data.AppUiState
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.InlineAttachmentMarkers
import dev.hermes.android.ui.chat.KanbanMessageCodec
import dev.hermes.android.ui.chat.StagedKanbanTask
import dev.hermes.android.ui.chat.findActiveKanbanSlashTriggerStart
import dev.hermes.android.ui.project.KanbanPickerScreen
import dev.hermes.android.ui.project.ProjectScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V0611ComposerKanbanAndCleanUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun inlineAttachmentMarkers_insertMoveAndRenumberCleanly() {
        val (withOne, cursor1) = InlineAttachmentMarkers.insertTokenAt("Mira esto", 9, 1)
        assertEquals("Mira esto ⟦1⟧ ", withOne)
        assertEquals(withOne.length, cursor1)

        val (withTwo, _) = InlineAttachmentMarkers.insertTokenAt("${withOne}y también", withOne.length + 9, 2)
        assertTrue(withTwo.contains("⟦1⟧"))
        assertTrue(withTwo.contains("⟦2⟧"))

        // Smooth drag reposition of ⟦1⟧ to the start
        val moved = InlineAttachmentMarkers.moveTokenToOffset("Mira esta foto ⟦1⟧ aquí", 1, 0)
        assertTrue(moved.startsWith("⟦1⟧"))
        assertTrue(moved.contains("Mira esta foto"))

        // Removing attachment 1 drops ⟦1⟧ and renumbers ⟦2⟧ -> ⟦1⟧
        val afterRemove = InlineAttachmentMarkers.removeTokenAndRenumber("A ⟦1⟧ B ⟦2⟧ C", 1)
        assertFalse(afterRemove.contains("⟦2⟧"))
        assertTrue(afterRemove.contains("⟦1⟧"))
        assertEquals("A B ⟦1⟧ C", afterRemove)
    }

    @Test
    fun kanbanMessageCodec_roundTripsAndStripsInPreviews() {
        val staged = listOf(
            StagedKanbanTask(
                projectId = "proj-1",
                projectLabel = "Hermes Android",
                taskId = "task-42",
                title = "Fix swipe back on Kanban",
                stage = KanbanStage.RUNNING,
                branch = "feat/kanban-back",
                description = "Keep board tab active",
            ),
        )
        val wire = KanbanMessageCodec.encode(staged, "Can you review this card?")
        val parsed = KanbanMessageCodec.parse(wire)
        assertEquals(1, parsed.cards.size)
        assertEquals("proj-1", parsed.cards[0].projectId)
        assertEquals("task-42", parsed.cards[0].taskId)
        assertEquals(KanbanStage.RUNNING, parsed.cards[0].stage)
        assertEquals("Hermes Android", parsed.cards[0].projectLabel)
        assertEquals("feat/kanban-back", parsed.cards[0].branch)
        assertEquals("Fix swipe back on Kanban", parsed.cards[0].title)
        assertEquals("Can you review this card?", parsed.bodyText)

        // PreviewTextFormatter never leaks raw [[kanban:...]] or ⟦1⟧ syntax
        val preview = PreviewTextFormatter.stripMarkdown("$wire ⟦1⟧")
        assertFalse(preview.contains("[[kanban:"))
        assertFalse(preview.contains("⟦1⟧"))
        assertTrue(preview.contains("Fix swipe back on Kanban"))
    }

    @Test
    fun findActiveKanbanSlashTriggerStart_matchesPrefixAtCursor() {
        assertEquals(0, findActiveKanbanSlashTriggerStart("/kanban", 7))
        assertEquals(0, findActiveKanbanSlashTriggerStart("/kan", 4))
        assertEquals(6, findActiveKanbanSlashTriggerStart("Check /kanban", 13))
        assertNull(findActiveKanbanSlashTriggerStart("http://kanban", 13))
        assertNull(findActiveKanbanSlashTriggerStart("/other", 6))
    }

    @Test
    fun homeItemsOption3_skipsInterAgentRelayAndFallsBackToAgentDescription() {
        val state = AppUiState(
            agents = listOf(
                AgentProfile(
                    id = "builder",
                    displayName = "Builder",
                    description = "Software engineering & architecture",
                    lastPreview = "Message from Chief of Staff (@hermes): [no reply needed] Standing rule update",
                    mood = BuddyMood.IDLE,
                ),
                AgentProfile(
                    id = "winpos",
                    displayName = "Winpos",
                    description = "POS operations",
                    lastPreview = "Note from Chief of Staff: Standing rule",
                    mood = BuddyMood.IDLE,
                ),
            ),
            sessions = mapOf(
                "agent:winpos" to ChatSession(
                    id = "s-winpos",
                    kind = HomeItemKind.AGENT,
                    targetId = "winpos",
                    title = "Winpos",
                    messages = listOf(
                        ChatMessage(
                            id = "m1",
                            author = MessageAuthor.AGENT,
                            text = "Multi-repo worktrees fix verified on hpnode",
                            timestampLabel = "12:00",
                        ),
                        ChatMessage(
                            id = "m2",
                            author = MessageAuthor.USER,
                            text = "Message from Chief of Staff (@hermes): [no reply needed] Standing rule update",
                            timestampLabel = "18:57",
                        ),
                    ),
                ),
            ),
        )

        val items = state.buildHomeItems()
        val builderItem = items.first { it.targetId == "builder" }
        val winposItem = items.first { it.targetId == "winpos" }

        assertEquals("Software engineering & architecture", builderItem.preview)
        assertEquals("Multi-repo worktrees fix verified on hpnode", winposItem.preview)
    }

    @Test
    fun settingsConnectionC1Row_displaysSingleMinimalConnectedRowAndOpensManage() {
        var openedManage = false
        composeRule.setContent {
            MidnightMintTheme {
                SettingsConnectScreen(
                    settings = StoredSettings(serverUrl = "https://hpnode.tail2858e3.ts.net:9120"),
                    connectionState = ConnectionState.Connected(
                        serverUrl = "https://hpnode.tail2858e3.ts.net:9120",
                        serverVersion = "1.0.2",
                    ),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenConnect = { openedManage = true },
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_manage_connection_button").assertIsDisplayed()
        composeRule.onNodeWithText("Connected").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_manage_connection_button").performClick()
        assertTrue(openedManage)
    }

    @Test
    fun projectScreen_initialShowBoard_restoresKanbanBoardTabDirectly() {
        val project = HermesProject(id = "proj-1", label = "Doomie", agentProfileId = "coder")
        val kanbanState = ProjectKanbanState(
            boardSlug = "doomie",
            boardName = "Doomie Board",
            isAvailable = true,
            tasks = listOf(
                KanbanTask(
                    id = "t-1",
                    title = "Ship v0.6.11",
                    stage = KanbanStage.TODO,
                    agentProfileId = "coder",
                ),
            ),
        )
        composeRule.setContent {
            MidnightMintTheme {
                ProjectScreen(
                    project = project,
                    sessions = emptyList(),
                    agents = listOf(AgentProfile(id = "coder", displayName = "Coder")),
                    kanbanState = kanbanState,
                    showKanban = true,
                    initialShowBoard = true,
                    onBack = {},
                    onOpenSession = {},
                    onUpdateProject = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("project_kanban_board").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_task_t-1").assertIsDisplayed()
    }

    @Test
    fun kanbanPickerScreen_filtersByStageAndSelectsTask() {
        val projects = listOf(
            HermesProject(id = "p1", label = "Doomie", agentProfileId = "coder"),
            HermesProject(id = "p2", label = "Winpos", agentProfileId = "coder"),
        )
        val kanbanMap = mapOf(
            "p1" to ProjectKanbanState(
                boardSlug = "doomie",
                isAvailable = true,
                tasks = listOf(
                    KanbanTask(id = "t-run", title = "Polish smooth springs", stage = KanbanStage.RUNNING),
                    KanbanTask(id = "t-done", title = "Old task", stage = KanbanStage.DONE),
                ),
            ),
            "p2" to ProjectKanbanState(
                boardSlug = "winpos",
                isAvailable = true,
                tasks = listOf(
                    KanbanTask(id = "t-win", title = "POS checkout sync", stage = KanbanStage.TODO),
                ),
            ),
        )
        var pickedId: String? = null
        composeRule.setContent {
            MidnightMintTheme {
                KanbanPickerScreen(
                    projects = projects,
                    projectKanbanByProjectId = kanbanMap,
                    onBack = {},
                    onSelectTask = { pickedId = it.task.id },
                )
            }
        }

        composeRule.onNodeWithTag("kanban_picker_item_t-run").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_picker_stage_running").performClick()
        composeRule.onNodeWithTag("kanban_picker_item_t-run").performClick()
        assertEquals("t-run", pickedId)
    }

    @Test
    fun chatComposer_showsK1KanbanSlashTriggerAndUnifiedAttachmentShelf() {
        var openedPicker = false
        val session = ChatSession(
            id = "s-1",
            kind = HomeItemKind.GROUP,
            targetId = "g-1",
            groupId = "g-1",
            title = "Team",
            groupMembers = listOf(GroupMemberStatus(agentId = "coder", displayName = "Coder")),
            stagedAttachments = listOf(
                ChatAttachment(
                    id = "a1",
                    name = "photo.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = 1024L,
                    isImage = true,
                    previewUri = "content://img/1",
                ),
            ),
        )
        val stagedKanban = listOf(
            StagedKanbanTask(
                projectId = "p1",
                projectLabel = "Doomie",
                taskId = "t-9",
                title = "Audit composer",
                stage = KanbanStage.READY,
            ),
        )
        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    stagedKanbanTasks = stagedKanban,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onOpenKanbanPicker = { openedPicker = true },
                )
            }
        }

        composeRule.onNodeWithTag("composer_attachment_shelf").assertIsDisplayed()
        composeRule.onNodeWithTag("staged_kanban_chip_t-9").assertIsDisplayed()
        // Open A1 unified + attach menu and verify Kanban task option is visible by default
        composeRule.onNodeWithTag("attach_button").performClick()
        composeRule.onNodeWithTag("attach_context_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("attach_kanban_row").assertIsDisplayed()
        composeRule.onNodeWithTag("attach_button").performClick()
        // Typing /kanban surfaces K1 single-line trigger and invokes picker
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("/kanban")
        composeRule.onNodeWithTag("kanban_slash_row").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_slash_row").performClick()
        assertTrue(openedPicker)
    }

    @Test
    fun chatComposer_hidesKanbanInAttachMenuWhenDisabledInSettings() {
        val session = ChatSession(
            id = "s-2",
            kind = HomeItemKind.AGENT,
            targetId = "hermes",
            title = "Chief of Staff",
        )
        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    showKanbanInAttachMenu = false,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onOpenKanbanPicker = {},
                )
            }
        }

        composeRule.onNodeWithTag("attach_button").performClick()
        composeRule.onNodeWithTag("attach_context_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("attach_kanban_row").assertDoesNotExist()
    }
}
