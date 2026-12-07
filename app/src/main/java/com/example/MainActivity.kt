package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.android.AndroidActionController
import com.example.android.VoiceController
import com.example.data.ai.AiEngine
import com.example.data.apihub.ApiHubEngine
import com.example.data.intelligence.EmotionalIntelligenceEngine
import com.example.data.intelligence.PersonalityEngine
import com.example.data.local.LocalGuestStore
import com.example.data.model.UiState
import com.example.data.orchestrator.RaphaelOrchestrator
import com.example.data.plugins.PluginEngine
import com.example.data.prefs.RaphaelPreferences
import com.example.data.prefs.RaphaelSettings
import com.example.data.repository.RaphaelRepository
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.getFirebaseAuthOrNull
import com.example.firebase.deleteCurrentFirebaseUser
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOut
import com.example.ui.components.RaphaelAuthScreen
import com.example.ui.components.RaphaelDrawerSheetContent
import com.example.ui.components.RaphaelRoute
import com.example.ui.components.RaphaelTopBar
import com.example.ui.screens.ActivityLogsScreen
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.ApiHubScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.BackgroundJobsScreen
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ContinuousTaskScreen
import com.example.ui.screens.CustomPromptsScreen
import com.example.ui.screens.EmotionalPersonalityScreen
import com.example.ui.screens.FeaturesScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.PluginsScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.RaphaelTheme
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.SurfaceSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OptimisticNotice
import com.example.viewmodel.RaphaelViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            RaphaelTheme {
                RaphaelRootApp()
            }
        }
    }
}

@Composable
private fun RaphaelRootApp() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val preferences = remember(appContext) { RaphaelPreferences(appContext) }

    val firebaseAuth = remember(appContext) { getFirebaseAuthOrNull(appContext) }
    val currentUser by (firebaseAuth?.authStateFlow() ?: flowOf(null))
        .collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)
    val rootSettings by preferences.settingsFlow
        .collectAsStateWithLifecycle(initialValue = RaphaelSettings())
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (firebaseAuth != null && currentUser == null && !rootSettings.isGuestSession) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { authError = null },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    val guestActive = user == null && rootSettings.isGuestSession && rootSettings.guestUid.isNotBlank()

    val triggerGoogleUpgrade: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { authError = null },
            onAuthError = { err -> authError = err },
            scope = scope,
        )
    }

    if (user == null && !guestActive) {
        RaphaelAuthScreen(
            authError = authError,
            onAuthSuccess = { authError = null },
            onAuthError = { err -> authError = err },
            onContinueAsGuest = {
                authError = null
                scope.launch { preferences.startGuestSession() }
            },
        )
    } else {
        val activeUid = user?.uid ?: rootSettings.guestUid
        val displayName = user?.displayName.orEmpty().ifBlank { if (guestActive) "Guest User" else "RAPHAEL User" }
        val email = user?.email.orEmpty()
        key(activeUid, guestActive) {
            RaphaelAuthenticatedShell(
                activeUid = activeUid,
                userDisplayName = displayName,
                userEmail = email,
                isGuestSession = guestActive,
                credentialManager = credentialManager,
                onUpgradeToGoogle = triggerGoogleUpgrade,
                onSignOut = {
                    if (guestActive) {
                        scope.launch { preferences.endGuestSession(clearGuestUid = false) }
                    } else {
                        signOut(credentialManager, scope)
                    }
                },
            )
        }
    }
}

@Composable
private fun RaphaelAuthenticatedShell(
    activeUid: String,
    userDisplayName: String,
    userEmail: String,
    isGuestSession: Boolean,
    credentialManager: CredentialManager,
    onUpgradeToGoogle: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }

    val viewModel: RaphaelViewModel = viewModel(
        key = "${activeUid}_$isGuestSession",
        factory = viewModelFactory {
            initializer {
                val aiEngine = AiEngine()
                val apiHubEngine = ApiHubEngine()
                val androidController = AndroidActionController(appContext)
                RaphaelViewModel(
                    currentUserId = activeUid,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    isGuestSession = isGuestSession,
                    repository = RaphaelRepository {
                        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                    },
                    localGuestStore = LocalGuestStore(appContext),
                    preferences = RaphaelPreferences(appContext),
                    aiEngine = aiEngine,
                    pluginEngine = PluginEngine(),
                    eiEngine = EmotionalIntelligenceEngine(),
                    personalityEngine = PersonalityEngine(),
                    apiHubEngine = apiHubEngine,
                    orchestrator = RaphaelOrchestrator(aiEngine, apiHubEngine, androidController),
                    voiceController = VoiceController(appContext),
                    androidController = androidController,
                )
            }
        },
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hologramState by viewModel.hologramState.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val femaleVoices by viewModel.femaleVoices.collectAsStateWithLifecycle()
    val allVoices by viewModel.allVoices.collectAsStateWithLifecycle()
    val providerTelemetry by viewModel.providerTelemetry.collectAsStateWithLifecycle()
    val apiHealthMetrics by viewModel.apiHealthMetrics.collectAsStateWithLifecycle()
    val apiCallLogs by viewModel.apiCallLogs.collectAsStateWithLifecycle()
    val apiTestReport by viewModel.apiTestReport.collectAsStateWithLifecycle()
    val isTestingAllApis by viewModel.isTestingAllApis.collectAsStateWithLifecycle()
    val orchestrationPlan by viewModel.orchestrationPlan.collectAsStateWithLifecycle()
    val continuousState by viewModel.continuousState.collectAsStateWithLifecycle()
    val currentEmotion by viewModel.currentEmotionAnalysis.collectAsStateWithLifecycle()
    val currentMood by viewModel.currentMood.collectAsStateWithLifecycle()
    val lastThinkingResolution by viewModel.lastThinkingResolution.collectAsStateWithLifecycle()
    val lastLanguageResolution by viewModel.lastLanguageResolution.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isExecuting by viewModel.isExecuting.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val permissionSnapshot by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val capturedNotifications by viewModel.capturedNotifications.collectAsStateWithLifecycle()
    val lastFileAttachmentNames by viewModel.lastFileAttachmentNames.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val automationsState by viewModel.automationsState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val customPromptsState by viewModel.customPromptsState.collectAsStateWithLifecycle()
    val activityLogsState by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val backgroundJobsState by viewModel.backgroundJobsState.collectAsStateWithLifecycle()
    val agentRunsState by viewModel.agentRunsState.collectAsStateWithLifecycle()
    val pluginsState by viewModel.pluginsState.collectAsStateWithLifecycle()
    val hasMoreConversations by viewModel.hasMoreConversations.collectAsStateWithLifecycle()
    val hasMoreTasks by viewModel.hasMoreTasks.collectAsStateWithLifecycle()
    val hasMoreMemories by viewModel.hasMoreMemories.collectAsStateWithLifecycle()
    val hasMoreLogs by viewModel.hasMoreLogs.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteStr = backStackEntry?.destination?.route ?: RaphaelRoute.CHAT.route
    val currentRoute = RaphaelRoute.entries.firstOrNull { it.route == currentRouteStr } ?: RaphaelRoute.CHAT

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navigateTo: (RaphaelRoute) -> Unit = { target ->
        scope.launch { drawerState.close() }
        if (currentRoute != target) {
            navController.navigate(target.route) {
                popUpTo(RaphaelRoute.CHAT.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(notice) {
        val current = notice
        if (current != null && !current.isError) {
            delay(4000L)
            viewModel.clearNotice()
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = SurfaceSecondary) {
                RaphaelDrawerSheetContent(
                    currentRoute = currentRoute,
                    userName = userDisplayName,
                    userEmail = userEmail,
                    isGuestSession = isGuestSession,
                    onUpgradeToGoogle = {
                        scope.launch { drawerState.close() }
                        onUpgradeToGoogle()
                    },
                    onSelectRoute = navigateTo,
                    onNewChat = {
                        viewModel.startNewChat()
                        navigateTo(RaphaelRoute.CHAT)
                    },
                )
            }
        },
    ) {
        Scaffold(
            containerColor = BackgroundBlack,
            topBar = {
                if (currentRoute != RaphaelRoute.SEARCH) {
                    val hasActiveChatMessages = ((messagesState as? UiState.Success)?.data?.isNotEmpty() == true) ||
                        streamingText != null ||
                        isThinking
                    RaphaelTopBar(
                        title = currentRoute.title,
                        isOnline = diagnostics.networkConnected,
                        hologramState = hologramState,
                        showCompactHologram = currentRoute == RaphaelRoute.CHAT && hasActiveChatMessages,
                        voiceAmplitude = voiceAmplitude,
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onNewChatClick = {
                            viewModel.startNewChat()
                            navigateTo(RaphaelRoute.CHAT)
                        },
                        onSearchClick = { navigateTo(RaphaelRoute.SEARCH) },
                        mood = currentMood,
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BackgroundBlack)
                    .padding(innerPadding),
            ) {
                notice?.let { activeNotice ->
                    OptimisticNoticeBanner(
                        notice = activeNotice,
                        onDismiss = { viewModel.clearNotice() },
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NavHost(
                        navController = navController,
                        startDestination = RaphaelRoute.CHAT.route,
                    ) {
                        composable(RaphaelRoute.CHAT.route) {
                            ChatScreen(
                                messagesState = messagesState,
                                streamingText = streamingText,
                                isThinking = isThinking,
                                hologramState = hologramState,
                                voiceAmplitude = voiceAmplitude,
                                isListening = isListening,
                                isSpeaking = isSpeaking,
                                pendingAttachment = pendingAttachment,
                                settings = settings,
                                orchestrationPlan = orchestrationPlan,
                                emotionAnalysis = currentEmotion,
                                currentMood = currentMood,
                                thinkingResolution = lastThinkingResolution,
                                languageResolution = lastLanguageResolution,
                                onSendMessage = { viewModel.sendMessage(it) },
                                onStopStreaming = { viewModel.stopStreaming() },
                                onRegenerate = { viewModel.regenerateLastResponse() },
                                onRetryFailed = { viewModel.retryFailedMessage(it) },
                                onSpeakMessage = { viewModel.speakText(it) },
                                onStopSpeaking = { viewModel.stopSpeaking() },
                                onStartVoiceInput = { callback -> viewModel.startVoiceDictation(callback) },
                                onStopVoiceInput = { viewModel.stopVoiceDictation() },
                                onOpenVoiceMode = { navigateTo(RaphaelRoute.VOICE) },
                                onAttachImage = { uri -> viewModel.attachImageFromUri(appContext, uri) },
                                onAttachDocument = { uri -> viewModel.attachDocumentFromUri(appContext, uri) },
                                onClearAttachment = { viewModel.clearPendingAttachment() },
                                onApproveTask = { viewModel.approveOrchestratedTask(it) },
                                onRejectTask = { viewModel.rejectOrchestratedTask(it) },
                                onPausePlan = { viewModel.pauseOrchestration() },
                                onResumePlan = { viewModel.resumeOrchestration() },
                                onCancelTask = { viewModel.cancelOrchestratedTask(it) },
                                onRetryFailedPlan = { viewModel.retryFailedOrchestratedTasks() },
                                onDismissPlan = { viewModel.clearOrchestrationPlan() },
                            )
                        }

                        composable(RaphaelRoute.SEARCH.route) {
                            GlobalSearchScreen(
                                conversations = (conversationsState as? UiState.Success)?.data.orEmpty(),
                                tasks = (tasksState as? UiState.Success)?.data.orEmpty(),
                                memories = (memoriesState as? UiState.Success)?.data.orEmpty(),
                                plugins = (pluginsState as? UiState.Success)?.data.orEmpty(),
                                recentFiles = lastFileAttachmentNames,
                                recentSearches = settings.recentSearches,
                                onBack = { navController.popBackStack() },
                                onSaveRecentSearch = { viewModel.addRecentSearch(it) },
                                onOpenConversation = { convId ->
                                    viewModel.selectConversation(convId)
                                    navigateTo(RaphaelRoute.CHAT)
                                },
                                onNavigateRoute = navigateTo,
                            )
                        }

                        composable(RaphaelRoute.HISTORY.route) {
                            ChatHistoryScreen(
                                conversationsState = conversationsState,
                                hasMore = hasMoreConversations,
                                isLoadingMore = isLoadingMore,
                                onSelectConversation = { convId ->
                                    viewModel.selectConversation(convId)
                                    navigateTo(RaphaelRoute.CHAT)
                                },
                                onRenameConversation = { id, title -> viewModel.renameConversation(id, title) },
                                onToggleArchive = { viewModel.toggleArchiveConversation(it) },
                                onDeleteConversation = { viewModel.deleteConversation(it) },
                                onLoadMore = { viewModel.loadMoreConversations() },
                            )
                        }

                        composable(RaphaelRoute.AGENTS.route) {
                            AgentsScreen(
                                agentRunsState = agentRunsState,
                                isExecuting = isExecuting,
                                onRunAgent = { type, input -> viewModel.runAgent(type, input) },
                                onCancelAgent = { viewModel.cancelActiveAgent() },
                            )
                        }

                        composable(RaphaelRoute.API_HUB.route) {
                            ApiHubScreen(
                                settings = settings,
                                healthMetrics = apiHealthMetrics,
                                apiLogs = apiCallLogs,
                                apiTestReport = apiTestReport,
                                isTestingAll = isTestingAllApis,
                                onTestAllApis = { viewModel.testAllApis() },
                                onTestConnection = { entry, query, cred ->
                                    viewModel.testApiConnection(entry, query, cred)
                                },
                                onToggleEnabled = { apiId, enabled ->
                                    viewModel.toggleApiEnabled(apiId, enabled)
                                },
                                onSaveCredential = { apiId, cred ->
                                    viewModel.saveApiCredential(apiId, cred)
                                },
                            )
                        }

                        composable(RaphaelRoute.INTELLIGENCE.route) {
                            EmotionalPersonalityScreen(
                                settings = settings,
                                currentEmotion = currentEmotion,
                                currentMood = currentMood,
                                availableVoices = allVoices.ifEmpty { femaleVoices },
                                onUpdateEi = { enabled, transparency, moodCheckIn, lastMood ->
                                    viewModel.updateEmotionalIntelligence(enabled, transparency, moodCheckIn, lastMood)
                                },
                                onUpdatePersonality = { profile, length, humor ->
                                    viewModel.updatePersonality(profile, length, humor)
                                },
                                onUpdateLanguage = { lang ->
                                    viewModel.updateVoiceSettings(
                                        language = lang,
                                        preferFemale = settings.preferFemaleVoice,
                                        rate = settings.ttsSpeechRate,
                                        pitch = settings.ttsPitch,
                                        autoSpeak = settings.autoSpeakResponses,
                                        wakePhrase = settings.wakePhrase,
                                        wakeEnabled = settings.wakePhraseDetectionEnabled,
                                    )
                                },
                                onUpdateThinkingAndMood = { tMode, autoMood, manMood ->
                                    viewModel.updateThinkingAndMood(tMode, autoMood, manMood)
                                },
                                onUpdatePersonalityStudio = { preset, tone, humorLvl, formality, len, proact, empathy, addr, customTitle, langMode, customLang, script, instr ->
                                    viewModel.updatePersonalityStudio(
                                        preset, tone, humorLvl, formality, len, proact, empathy,
                                        addr, customTitle, langMode, customLang, script, instr,
                                    )
                                },
                                onSelectVoice = { viewModel.updateSelectedVoice(it) },
                                onUpdateSpeechRate = { r ->
                                    viewModel.updateVoiceSettings(
                                        language = settings.voiceLanguage,
                                        preferFemale = settings.preferFemaleVoice,
                                        rate = r,
                                        pitch = settings.ttsPitch,
                                        autoSpeak = settings.autoSpeakResponses,
                                        wakePhrase = settings.wakePhrase,
                                        wakeEnabled = settings.wakePhraseDetectionEnabled,
                                    )
                                },
                                onPreviewVoice = { viewModel.speakText(it) },
                                onSaveProfile = { name, isDef -> viewModel.saveProfileFromCurrent(name, isDef) },
                                onRenameProfile = { id, newName -> viewModel.renameProfile(id, newName) },
                                onDuplicateProfile = { viewModel.duplicateProfile(it) },
                                onDeleteProfile = { viewModel.deleteProfile(it) },
                                onActivateProfile = { viewModel.activateProfile(it) },
                                onDeactivateCustomProfile = { viewModel.deactivateCustomProfile() },
                                onSetDefaultProfile = { viewModel.setDefaultProfile(it) },
                                onResetToDefault = { viewModel.resetPersonalityToDefaults() },
                            )
                        }

                        composable(RaphaelRoute.CONTINUOUS_MODE.route) {
                            ContinuousTaskScreen(
                                continuousState = continuousState,
                                onStartObjective = { viewModel.startContinuousObjective(it) },
                                onApproveGate = { viewModel.approveContinuousGate() },
                                onCancelObjective = { viewModel.cancelContinuousObjective() },
                            )
                        }

                        composable(RaphaelRoute.VOICE.route) {
                            VoiceAssistantScreen(
                                hologramState = hologramState,
                                voiceAmplitude = voiceAmplitude,
                                isListening = isListening,
                                isSpeaking = isSpeaking,
                                partialTranscript = partialTranscript,
                                femaleVoices = femaleVoices,
                                allVoices = allVoices,
                                currentMood = currentMood,
                                settings = settings,
                                onStartListening = {
                                    viewModel.startVoiceDictation { transcript ->
                                        viewModel.sendMessage(transcript, speakResponse = true)
                                    }
                                },
                                onStopListening = { viewModel.stopVoiceDictation() },
                                onSpeakSample = { viewModel.speakText(it) },
                                onStopSpeaking = { viewModel.stopSpeaking() },
                                onSelectVoice = { viewModel.updateSelectedVoice(it) },
                                onUpdateVoiceSettings = { lang, female, rate, pitch, autoSpeak, wake, wakeEnabled ->
                                    viewModel.updateVoiceSettings(lang, female, rate, pitch, autoSpeak, wake, wakeEnabled)
                                },
                            )
                        }

                        composable(RaphaelRoute.TASKS.route) {
                            TasksScreen(
                                tasksState = tasksState,
                                hasMore = hasMoreTasks,
                                isLoadingMore = isLoadingMore,
                                onCreateTask = { t, n, p, due, rem -> viewModel.createTask(t, n, p, due, rem) },
                                onToggleComplete = { viewModel.toggleTaskCompleted(it) },
                                onEditTask = { task, t, n, p -> viewModel.editTask(task, t, n, p) },
                                onDeleteTask = { viewModel.deleteTask(it) },
                                onAddToCalendar = { task ->
                                    val start = if (task.dueAtMillis > 0L) task.dueAtMillis else System.currentTimeMillis() + 3_600_000L
                                    viewModel.androidController.createCalendarEvent(task.title, task.notes, start)
                                },
                                onLoadMore = { viewModel.loadMoreTasks() },
                            )
                        }

                        composable(RaphaelRoute.AUTOMATION.route) {
                            AutomationScreen(
                                automationsState = automationsState,
                                onCreateAutomation = { name, trigType, trigVal, actType, payload, confirm ->
                                    viewModel.createAutomation(name, trigType, trigVal, actType, payload, confirm)
                                },
                                onToggleEnabled = { viewModel.toggleAutomationEnabled(it) },
                                onExecuteAutomation = { viewModel.executeAutomation(it) },
                                onDeleteAutomation = { viewModel.deleteAutomation(it) },
                            )
                        }

                        composable(RaphaelRoute.MEMORY.route) {
                            MemoryScreen(
                                memoriesState = memoriesState,
                                settings = settings,
                                hasMore = hasMoreMemories,
                                isLoadingMore = isLoadingMore,
                                onCreateMemory = { cat, content, pinned -> viewModel.createMemory(cat, content, pinned) },
                                onEditMemory = { mem, cat, content, pinned -> viewModel.editMemory(mem, cat, content, pinned) },
                                onTogglePinned = { viewModel.toggleMemoryPinned(it) },
                                onDeleteMemory = { viewModel.deleteMemory(it) },
                                onClearAll = { viewModel.clearAllMemories() },
                                onToggleAutoMemory = { enabled ->
                                    viewModel.updatePrivacyAndNotifications(
                                        autoMemory = enabled,
                                        redact = settings.privacyRedactSensitiveNotifications,
                                        announce = settings.notificationAnnounceEnabled,
                                        apps = settings.allowedNotificationApps,
                                    )
                                },
                                onExportMemories = { uri -> viewModel.exportMemoriesToUri(appContext, uri) },
                                onLoadMore = { viewModel.loadMoreMemories() },
                            )
                        }

                        composable(RaphaelRoute.PROVIDERS.route) {
                            ProvidersScreen(
                                settings = settings,
                                telemetry = providerTelemetry,
                                onSelectProvider = { viewModel.updateProvider(it) },
                                onSaveModels = { gem, oa, or -> viewModel.updateModels(gem, oa, or) },
                                onSaveKeys = { oa, or -> viewModel.updateProviderKeys(oa, or) },
                                onSaveOptions = { fb, timeout -> viewModel.updateProviderOptions(fb, timeout) },
                                onTestConnection = { viewModel.testProviderConnection(it) },
                            )
                        }

                        composable(RaphaelRoute.PLUGINS.route) {
                            PluginsScreen(
                                pluginsState = pluginsState,
                                onTestAndConnect = { plugin, cred -> viewModel.testAndConnectPlugin(plugin, cred) },
                                onDisconnect = { viewModel.disconnectPlugin(it) },
                            )
                        }

                        composable(RaphaelRoute.PERMISSIONS.route) {
                            PermissionsScreen(
                                snapshot = permissionSnapshot,
                                diagnostics = diagnostics,
                                settings = settings,
                                capturedNotifications = capturedNotifications,
                                onRefresh = { viewModel.refreshDeviceState() },
                                onOpenNotificationListenerSettings = {
                                    viewModel.androidController.openNotificationListenerSettings()
                                },
                                onOpenAppSettings = { viewModel.androidController.openAppSettings() },
                                onStartTimer = { sec, label -> viewModel.androidController.startTimer(sec, label) },
                                onUpdateNotificationPrivacy = { redact, announce, apps ->
                                    viewModel.updatePrivacyAndNotifications(
                                        autoMemory = settings.autoMemoryEnabled,
                                        redact = redact,
                                        announce = announce,
                                        apps = apps,
                                    )
                                },
                            )
                        }

                        composable(RaphaelRoute.ACTIVITY_LOGS.route) {
                            ActivityLogsScreen(
                                logsState = activityLogsState,
                                hasMore = hasMoreLogs,
                                isLoadingMore = isLoadingMore,
                                onLoadMore = { viewModel.loadMoreActivityLogs() },
                            )
                        }

                        composable(RaphaelRoute.BACKGROUND_JOBS.route) {
                            BackgroundJobsScreen(
                                jobsState = backgroundJobsState,
                                onEnqueueJob = { title, type -> viewModel.enqueueBackgroundJob(title, type) },
                                onRetryJob = { viewModel.retryBackgroundJob(it) },
                            )
                        }

                        composable(RaphaelRoute.FEATURES.route) {
                            FeaturesScreen(
                                settings = settings,
                                onUpdateFeatureFlags = { v, ag, pl, au ->
                                    viewModel.updateFeatureFlags(v, ag, pl, au)
                                },
                            )
                        }

                        composable(RaphaelRoute.PROMPTS.route) {
                            CustomPromptsScreen(
                                promptsState = customPromptsState,
                                onCreatePrompt = { t, p, c -> viewModel.createCustomPrompt(t, p, c) },
                                onToggleActive = { viewModel.toggleCustomPromptActive(it) },
                                onDeletePrompt = { viewModel.deleteCustomPrompt(it) },
                            )
                        }

                        composable(RaphaelRoute.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                userName = userDisplayName,
                                userEmail = userEmail,
                                isGuestSession = isGuestSession,
                                onUpdateAppearanceAndPerformance = { hd, pt, ps ->
                                    viewModel.updateAppearanceAndPerformance(hd, pt, ps)
                                },
                                onUpdateOrchestratorControls = { maxC, cont ->
                                    viewModel.updateOrchestratorControls(maxC, cont)
                                },
                                onNavigateRoute = navigateTo,
                                onUpgradeToGoogle = onUpgradeToGoogle,
                                onSignOut = onSignOut,
                                onDeleteAccount = {
                                    viewModel.deleteAccountDataAndSignOut {
                                        deleteCurrentFirebaseUser(credentialManager)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptimisticNoticeBanner(
    notice: OptimisticNotice,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (notice.isError) ErrorContainer else SurfaceGraphite)
            .border(
                1.dp,
                if (notice.isError) ErrorRed else BorderGraphite,
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = notice.message,
            style = MaterialTheme.typography.bodySmall,
            color = if (notice.isError) ErrorRed else TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            notice.retryAction?.let { retry ->
                TextButton(onClick = {
                    onDismiss()
                    retry()
                }) {
                    Text("Retry", color = PrimaryGold)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss notice", tint = TextSecondary)
            }
        }
    }
}
