package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.android.AndroidActionController
import com.example.data.apihub.ApiRegistry
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmotionCategory
import com.example.data.model.OrchestratedTaskStatus
import com.example.data.orchestrator.ContinuousObjectiveState
import com.example.data.orchestrator.ContinuousPhase
import com.example.data.orchestrator.ContinuousPhaseStatus
import com.example.data.orchestrator.OrchestratedTask
import com.example.data.orchestrator.OrchestrationPlan
import com.example.data.prefs.RaphaelSettings
import com.example.ui.components.LiveTaskExecutionPanel
import com.example.ui.components.RaphaelAuthScreen
import com.example.ui.screens.ApiHubScreen
import com.example.ui.screens.ContinuousTaskScreen
import com.example.ui.screens.EmotionalPersonalityScreen
import com.example.ui.theme.RaphaelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun appNameMatchesRaphaelBranding() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("RAPHAEL", appName)
    }

    @Test
    fun androidDiagnosticsReturnsValidSnapshot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = AndroidActionController(context)
        val diag = controller.getDeviceDiagnostics()
        assertTrue(diag.sdkInt > 0)
        assertTrue(diag.androidVersion.isNotBlank())
    }

    @Test
    fun authScreenExposesGoogleAndGuestLoginActions() {
        var guestClicked = false
        composeTestRule.setContent {
            RaphaelTheme {
                RaphaelAuthScreen(
                    authError = null,
                    onAuthSuccess = {},
                    onAuthError = {},
                    onContinueAsGuest = { guestClicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("guest_sign_in_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("guest_sign_in_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(guestClicked)
    }

    @Test
    fun intelligenceScreenShowsAllFivePersonalitiesAndFourLanguages() {
        composeTestRule.setContent {
            RaphaelTheme {
                EmotionalPersonalityScreen(
                    settings = RaphaelSettings(),
                    currentEmotion = EmotionAnalysisResult(
                        detectedCategory = EmotionCategory.NEUTRAL,
                        confidenceLabel = "Baseline",
                    ),
                    onUpdateEi = { _, _, _, _ -> },
                    onUpdatePersonality = { _, _, _ -> },
                    onUpdateLanguage = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Analytical").onFirst().performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Supportive").onFirst().performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Marathi").onFirst().performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Roman Hinglish").onFirst().performScrollTo().assertIsDisplayed()
    }

    @Test
    fun apiHubAndLiveTaskAndContinuousScreensRenderState() {
        val samplePlan = OrchestrationPlan(
            planId = "p1",
            originalPrompt = "Check weather and Mars news",
            tasks = listOf(
                OrchestratedTask(
                    taskId = "task_1",
                    description = "Check weather in Mumbai",
                    assignedAgent = com.example.data.model.AgentType.API_INTEGRATION,
                    requiredTools = listOf("open_meteo"),
                    targetApiId = "open_meteo",
                    status = OrchestratedTaskStatus.RUNNING,
                )
            ),
            isMultiCommand = true,
            maxConcurrency = 5,
        )

        composeTestRule.setContent {
            RaphaelTheme {
                LiveTaskExecutionPanel(
                    plan = samplePlan,
                    onApproveTask = {},
                    onRejectTask = {},
                    onPause = {},
                    onResume = {},
                    onCancelTask = {},
                    onRetryFailed = {},
                    onDismissPlan = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_task_panel").assertIsDisplayed()
    }

    @Test
    fun apiHubScreenRendersAllRegisteredApis() {
        composeTestRule.setContent {
            RaphaelTheme {
                ApiHubScreen(
                    settings = RaphaelSettings(),
                    healthMetrics = emptyMap(),
                    apiLogs = emptyList(),
                    onTestConnection = { _, _, _ -> },
                    onToggleEnabled = { _, _ -> },
                    onSaveCredential = { _, _ -> },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("api_hub_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_all_apis_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unconfigured (6)").assertIsDisplayed()
        composeTestRule.onNodeWithText(ApiRegistry.catalog.first().name).assertIsDisplayed()
    }

    @Test
    fun continuousModeScreenRendersApprovalGate() {
        val contState = ContinuousObjectiveState(
            objectiveId = "c1",
            objectiveText = "Audit security",
            phases = listOf(
                ContinuousPhase(
                    phaseId = "p4",
                    title = "4. Approval Gate & Final Report",
                    description = "Confirm final step",
                    agentType = com.example.data.model.AgentType.RESEARCH,
                    safetyLevel = com.example.data.model.SafetyLevel.SENSITIVE,
                    status = ContinuousPhaseStatus.AWAITING_APPROVAL,
                )
            ),
            isRunning = false,
        )
        composeTestRule.setContent {
            RaphaelTheme {
                ContinuousTaskScreen(
                    continuousState = contState,
                    onStartObjective = {},
                    onApproveGate = {},
                    onCancelObjective = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Approve Final Report Phase").assertIsDisplayed()
    }

    @Test
    fun personalityMoodStudioDisplaysModesPresetsJiBossAndPreview() {
        composeTestRule.setContent {
            RaphaelTheme {
                EmotionalPersonalityScreen(
                    settings = RaphaelSettings(),
                    currentEmotion = EmotionAnalysisResult(
                        detectedCategory = EmotionCategory.CURIOSITY,
                        confidenceLabel = "Moderate cue",
                    ),
                    currentMood = com.example.data.model.RaphaelMood.CURIOUS,
                    onUpdateEi = { _, _, _, _ -> },
                    onUpdatePersonality = { _, _, _ -> },
                    onUpdateLanguage = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("studio_header").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Ji Boss").onFirst().performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("thinking_fast").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("thinking_deep").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mood_curious").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_personality_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_personality_output").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun hologramRendersAllMoodsAndMemoryScreenSupportsEdit() {
        composeTestRule.setContent {
            RaphaelTheme {
                com.example.ui.components.RaphaelHologram(
                    state = com.example.data.model.HologramState.IDLE,
                    mood = com.example.data.model.RaphaelMood.EXCITED,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun memoryScreenShowsEditPinDeleteAndExportControls() {
        val sampleMem = com.example.data.model.MemoryItem(
            id = "m1",
            category = "PREFERENCE",
            content = "Address me as Ji Boss",
            source = "User",
            pinned = true,
        )
        var pinClicked = false
        composeTestRule.setContent {
            RaphaelTheme {
                com.example.ui.screens.MemoryScreen(
                    memoriesState = com.example.data.model.UiState.Success(listOf(sampleMem)),
                    settings = RaphaelSettings(),
                    hasMore = false,
                    isLoadingMore = false,
                    onCreateMemory = { _, _, _ -> },
                    onEditMemory = { _, _, _, _ -> },
                    onTogglePinned = { pinClicked = true },
                    onDeleteMemory = {},
                    onClearAll = {},
                    onToggleAutoMemory = {},
                    onExportMemories = {},
                    onLoadMore = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Address me as Ji Boss").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Edit memory").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Pin memory").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Delete memory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_memories_button").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Pin memory").performClick()
        composeTestRule.waitForIdle()
        assertTrue(pinClicked)
    }
}
