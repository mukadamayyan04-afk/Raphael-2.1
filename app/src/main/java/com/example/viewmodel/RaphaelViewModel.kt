package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.AndroidActionController
import com.example.android.CapturedNotification
import com.example.android.PermissionStatusSnapshot
import com.example.android.RaphaelNotificationListenerService
import com.example.android.VoiceController
import com.example.data.ai.AiEngine
import com.example.data.apihub.ApiCallLog
import com.example.data.apihub.ApiCatalogEntry
import com.example.data.apihub.ApiHealthMetrics
import com.example.data.apihub.ApiHubEngine
import com.example.data.apihub.ApiTestSuiteReport
import com.example.data.intelligence.EmotionalIntelligenceEngine
import com.example.data.intelligence.LanguageEngine
import com.example.data.intelligence.LanguageResolution
import com.example.data.intelligence.MoodEngine
import com.example.data.intelligence.PersonalityEngine
import com.example.data.intelligence.ThinkingEngine
import com.example.data.local.LocalGuestStore
import com.example.data.model.ActivityLog
import com.example.data.model.AddressingStyle
import com.example.data.model.AgentRun
import com.example.data.model.AgentType
import com.example.data.model.AiProviderType
import com.example.data.model.AutomationRule
import com.example.data.model.BackgroundJob
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.CustomPrompt
import com.example.data.model.DeviceDiagnostics
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmpathyLevel
import com.example.data.model.FormalityLevel
import com.example.data.model.HologramState
import com.example.data.model.HumorLevel
import com.example.data.model.HumorPreference
import com.example.data.model.LanguageMode
import com.example.data.model.MemoryItem
import com.example.data.model.OrchestratedTaskStatus
import com.example.data.model.PersonalityPreset
import com.example.data.model.PersonalityProfile
import com.example.data.model.PluginConnection
import com.example.data.model.ProactivityLevel
import com.example.data.model.ProviderTelemetry
import com.example.data.model.RaphaelMood
import com.example.data.model.ResponseLength
import com.example.data.model.SavedPersonalityProfile
import com.example.data.model.ScriptPreference
import com.example.data.model.TaskItem
import com.example.data.model.ThinkingMode
import com.example.data.model.ThinkingResolution
import com.example.data.model.ToneStyle
import com.example.data.model.UiState
import com.example.data.model.VoiceLanguage
import com.example.data.orchestrator.ContinuousObjectiveState
import com.example.data.orchestrator.MultiCommandParser
import com.example.data.orchestrator.OrchestrationPlan
import com.example.data.orchestrator.RaphaelOrchestrator
import com.example.data.plugins.PluginEngine
import com.example.data.prefs.RaphaelPreferences
import com.example.data.prefs.RaphaelSettings
import com.example.data.repository.RaphaelRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

private const val TAG = "RaphaelVM"

data class PendingAttachment(
    val label: String,
    val type: String, // "image" or "document"
    val bitmap: Bitmap? = null,
    val documentText: String? = null,
)

data class OptimisticNotice(
    val message: String,
    val isError: Boolean = false,
    val retryAction: (() -> Unit)? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RaphaelViewModel(
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    val isGuestSession: Boolean,
    private val repository: RaphaelRepository,
    private val localGuestStore: LocalGuestStore,
    private val preferences: RaphaelPreferences,
    private val aiEngine: AiEngine,
    private val pluginEngine: PluginEngine,
    private val eiEngine: EmotionalIntelligenceEngine,
    private val personalityEngine: PersonalityEngine,
    val apiHubEngine: ApiHubEngine,
    val orchestrator: RaphaelOrchestrator,
    val voiceController: VoiceController,
    val androidController: AndroidActionController,
    private val thinkingEngine: ThinkingEngine = ThinkingEngine(),
    private val moodEngine: MoodEngine = MoodEngine(),
    private val languageEngine: LanguageEngine = LanguageEngine(),
) : ViewModel() {

    val settings: StateFlow<RaphaelSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), RaphaelSettings())

    val providerTelemetry: StateFlow<Map<AiProviderType, ProviderTelemetry>> = aiEngine.telemetry
    val apiHealthMetrics: StateFlow<Map<String, ApiHealthMetrics>> = apiHubEngine.healthMetrics
    val apiCallLogs: StateFlow<List<ApiCallLog>> = apiHubEngine.apiLogs
    private val _apiTestReport = MutableStateFlow<ApiTestSuiteReport?>(null)
    val apiTestReport: StateFlow<ApiTestSuiteReport?> = _apiTestReport.asStateFlow()
    private val _isTestingAllApis = MutableStateFlow(false)
    val isTestingAllApis: StateFlow<Boolean> = _isTestingAllApis.asStateFlow()
    val orchestrationPlan: StateFlow<OrchestrationPlan?> = orchestrator.parallelEngine.planState
    val continuousState: StateFlow<ContinuousObjectiveState?> = orchestrator.continuousState

    val isListening: StateFlow<Boolean> = voiceController.isListening
    val isSpeaking: StateFlow<Boolean> = voiceController.isSpeaking
    val voiceAmplitude: StateFlow<Float> = voiceController.voiceAmplitude
    val partialTranscript: StateFlow<String> = voiceController.partialTranscript
    val femaleVoices: StateFlow<List<String>> = voiceController.availableFemaleVoices
    val allVoices: StateFlow<List<String>> = voiceController.availableVoices
    val capturedNotifications: StateFlow<List<CapturedNotification>> =
        RaphaelNotificationListenerService.capturedNotifications

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _notice = MutableStateFlow<OptimisticNotice?>(null)
    val notice: StateFlow<OptimisticNotice?> = _notice.asStateFlow()

    private val _currentEmotionAnalysis = MutableStateFlow(EmotionAnalysisResult())
    val currentEmotionAnalysis: StateFlow<EmotionAnalysisResult> = _currentEmotionAnalysis.asStateFlow()

    private val _currentMood = MutableStateFlow(RaphaelMood.NEUTRAL)
    val currentMood: StateFlow<RaphaelMood> = _currentMood.asStateFlow()

    private val _lastThinkingResolution = MutableStateFlow<ThinkingResolution?>(null)
    val lastThinkingResolution: StateFlow<ThinkingResolution?> = _lastThinkingResolution.asStateFlow()

    private val _lastLanguageResolution = MutableStateFlow<LanguageResolution?>(null)
    val lastLanguageResolution: StateFlow<LanguageResolution?> = _lastLanguageResolution.asStateFlow()

    private val _permissionSnapshot = MutableStateFlow(androidController.getPermissionSnapshot())
    val permissionSnapshot: StateFlow<PermissionStatusSnapshot> = _permissionSnapshot.asStateFlow()

    private val _diagnostics = MutableStateFlow(androidController.getDeviceDiagnostics())
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    private val _lastFileAttachmentNames = MutableStateFlow<List<String>>(emptyList())
    val lastFileAttachmentNames: StateFlow<List<String>> = _lastFileAttachmentNames.asStateFlow()

    // Optimistic override maps
    private val _optimisticTaskCompleted = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _optimisticAutomationEnabled = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _optimisticMemoryPinned = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _optimisticPromptActive = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _optimisticConvArchived = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    // Extra paged items beyond the live page
    private val _extraConversations = MutableStateFlow<List<Conversation>>(emptyList())
    private var convCursor: DocumentSnapshot? = null
    private val _hasMoreConversations = MutableStateFlow(!isGuestSession)
    val hasMoreConversations: StateFlow<Boolean> = _hasMoreConversations.asStateFlow()

    private val _extraTasks = MutableStateFlow<List<TaskItem>>(emptyList())
    private var taskCursor: DocumentSnapshot? = null
    private val _hasMoreTasks = MutableStateFlow(!isGuestSession)
    val hasMoreTasks: StateFlow<Boolean> = _hasMoreTasks.asStateFlow()

    private val _extraMemories = MutableStateFlow<List<MemoryItem>>(emptyList())
    private var memoryCursor: DocumentSnapshot? = null
    private val _hasMoreMemories = MutableStateFlow(!isGuestSession)
    val hasMoreMemories: StateFlow<Boolean> = _hasMoreMemories.asStateFlow()

    private val _extraLogs = MutableStateFlow<List<ActivityLog>>(emptyList())
    private var logCursor: DocumentSnapshot? = null
    private val _hasMoreLogs = MutableStateFlow(!isGuestSession)
    val hasMoreLogs: StateFlow<Boolean> = _hasMoreLogs.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private var activeStreamJob: Job? = null
    private var activeAgentJob: Job? = null
    private var activeOrchestrationJob: Job? = null
    private var activeContinuousJob: Job? = null
    private var activeOrchestrationConvId: String? = null

    val hologramState: StateFlow<HologramState> = combine(
        isListening,
        isSpeaking,
        _isThinking,
        _isExecuting,
        orchestrationPlan,
        _chatError,
    ) { arr ->
        val listening = arr[0] as Boolean
        val speaking = arr[1] as Boolean
        val thinking = arr[2] as Boolean
        val executing = arr[3] as Boolean
        val plan = arr[4] as OrchestrationPlan?
        val err = arr[5] as String?
        val planRunning = (plan?.runningCount ?: 0) > 0
        when {
            !err.isNullOrBlank() || (plan != null && plan.failedCount > 0 && !planRunning) -> HologramState.ERROR
            listening -> HologramState.LISTENING
            speaking -> HologramState.SPEAKING
            executing || planRunning -> HologramState.EXECUTING
            thinking -> HologramState.THINKING
            else -> HologramState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), HologramState.IDLE)

    private fun <T> Flow<List<T>>.asUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = combine(
        if (isGuestSession) localGuestStore.observeConversations()
        else repository.observeConversations(currentUserId, limit = 26),
        _extraConversations,
        _optimisticConvArchived,
    ) { live, extra, overrides ->
        (live + extra).distinctBy { it.id }.map { conv ->
            val ov = overrides[conv.id]
            if (ov != null) conv.copy(archived = ov) else conv
        }
    }.asUiState("conversations")

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            when {
                convId.isNullOrBlank() -> flowOf(emptyList())
                isGuestSession -> localGuestStore.observeMessages(convId)
                else -> repository.observeMessages(currentUserId, convId)
            }
        }
        .asUiState("messages")

    val tasksState: StateFlow<UiState<List<TaskItem>>> = combine(
        if (isGuestSession) localGuestStore.observeTasks()
        else repository.observeTasks(currentUserId, limit = 26),
        _extraTasks,
        _optimisticTaskCompleted,
    ) { live, extra, overrides ->
        (live + extra).distinctBy { it.id }.map { task ->
            val ov = overrides[task.id]
            if (ov != null) task.copy(completed = ov) else task
        }
    }.asUiState("tasks")

    val automationsState: StateFlow<UiState<List<AutomationRule>>> = combine(
        if (isGuestSession) localGuestStore.observeAutomations()
        else repository.observeAutomations(currentUserId, limit = 26),
        _optimisticAutomationEnabled,
    ) { live, overrides ->
        live.map { rule ->
            val ov = overrides[rule.id]
            if (ov != null) rule.copy(enabled = ov) else rule
        }
    }.asUiState("automations")

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = combine(
        if (isGuestSession) localGuestStore.observeMemories()
        else repository.observeMemories(currentUserId, limit = 26),
        _extraMemories,
        _optimisticMemoryPinned,
    ) { live, extra, overrides ->
        (live + extra).distinctBy { it.id }.map { mem ->
            val ov = overrides[mem.id]
            if (ov != null) mem.copy(pinned = ov) else mem
        }
    }.asUiState("memories")

    val customPromptsState: StateFlow<UiState<List<CustomPrompt>>> = combine(
        if (isGuestSession) localGuestStore.observeCustomPrompts()
        else repository.observeCustomPrompts(currentUserId, limit = 26),
        _optimisticPromptActive,
    ) { live, overrides ->
        live.map { p ->
            val ov = overrides[p.id]
            if (ov != null) p.copy(active = ov) else p
        }
    }.asUiState("custom prompts")

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> = combine(
        if (isGuestSession) localGuestStore.observeActivityLogs()
        else repository.observeActivityLogs(currentUserId, limit = 26),
        _extraLogs,
    ) { live, extra ->
        (live + extra).distinctBy { it.id }
    }.asUiState("activity logs")

    val backgroundJobsState: StateFlow<UiState<List<BackgroundJob>>> =
        (if (isGuestSession) localGuestStore.observeBackgroundJobs()
        else repository.observeBackgroundJobs(currentUserId, limit = 26)).asUiState("background jobs")

    val agentRunsState: StateFlow<UiState<List<AgentRun>>> =
        (if (isGuestSession) localGuestStore.observeAgentRuns()
        else repository.observeAgentRuns(currentUserId, limit = 26)).asUiState("agent runs")

    val pluginsState: StateFlow<UiState<List<PluginConnection>>> =
        (if (isGuestSession) localGuestStore.observePlugins()
        else repository.observePlugins(currentUserId)).asUiState("plugins")

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { s ->
                apiHubEngine.syncCredentialState(s.apiCredentials)
                if (!s.autoMoodEnabled) {
                    _currentMood.value = s.manualMood
                }
            }
        }
        viewModelScope.launch {
            if (!isGuestSession) {
                if (localGuestStore.hasPendingUpgradeData()) {
                    val migRes = repository.migrateGuestSnapshotToFirestore(
                        uid = currentUserId,
                        snapshot = localGuestStore.getSnapshot(),
                        displayName = userDisplayName,
                        email = userEmail,
                    )
                    migRes.onSuccess { sum ->
                        if (sum.failedItems == 0) {
                            localGuestStore.clearAllGuestData()
                            preferences.endGuestSession(clearGuestUid = true)
                            val totalMigrated = sum.migratedConversations + sum.migratedTasks +
                                sum.migratedMemories + sum.migratedAutomations + sum.migratedPrompts
                            if (totalMigrated > 0) {
                                _notice.value = OptimisticNotice(
                                    "Upgraded guest data to Google Account ($totalMigrated items preserved)."
                                )
                            }
                        } else {
                            _notice.value = OptimisticNotice(
                                "Guest upgrade partially synced (${sum.failedItems} item(s) retained locally for recovery).",
                                isError = true,
                            )
                        }
                    }.onFailure { err ->
                        _notice.value = OptimisticNotice(
                            "Guest data kept safely on device (${err.localizedMessage ?: "sync deferred"}).",
                            isError = true,
                        )
                    }
                } else {
                    repository.ensureUserProfile(currentUserId, userDisplayName, userEmail)
                }
                repository.seedPluginCatalogIfEmpty(currentUserId)
            }
        }
    }

    fun refreshDeviceState() {
        _permissionSnapshot.value = androidController.getPermissionSnapshot()
        _diagnostics.value = androidController.getDeviceDiagnostics()
    }

    fun clearNotice() {
        _notice.value = null
    }

    // --- Chat, Emotional Intelligence & Multi-Command Orchestrator ---

    fun startNewChat() {
        activeStreamJob?.cancel()
        activeOrchestrationJob?.cancel()
        orchestrator.parallelEngine.clearPlan()
        _isThinking.value = false
        _isExecuting.value = false
        _streamingText.value = null
        _chatError.value = null
        _activeConversationId.value = null
        _pendingAttachment.value = null
    }

    fun selectConversation(conversationId: String) {
        activeStreamJob?.cancel()
        _isThinking.value = false
        _streamingText.value = null
        _chatError.value = null
        _activeConversationId.value = conversationId
    }

    fun attachImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream) ?: return@withContext null
                    val maxDim = 1024
                    if (raw.width > maxDim || raw.height > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(raw.width, raw.height)
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true,
                        )
                    } else raw
                }
            }
            if (bitmap != null) {
                val name = resolveUriDisplayName(context, uri) ?: "image.jpg"
                _pendingAttachment.value = PendingAttachment(label = name, type = "image", bitmap = bitmap)
                _lastFileAttachmentNames.value = (listOf(name) + _lastFileAttachmentNames.value).distinct().take(10)
            } else {
                _notice.value = OptimisticNotice("Unable to decode selected image.", isError = true)
            }
        }
    }

    fun attachDocumentFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val name = resolveUriDisplayName(context, uri) ?: "document.txt"
            val textContent = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream)).readText().take(12_000)
                    } ?: ""
                } catch (_: Exception) {
                    ""
                }
            }
            _pendingAttachment.value = PendingAttachment(
                label = name,
                type = "document",
                documentText = textContent.ifBlank { "[Binary or unreadable document: $name]" },
            )
            _lastFileAttachmentNames.value = (listOf(name) + _lastFileAttachmentNames.value).distinct().take(10)
        }
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    private fun resolveUriDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildSystemInstruction(
        emotionAnalysis: EmotionAnalysisResult? = null,
        mood: RaphaelMood = _currentMood.value,
        thinkingResolution: ThinkingResolution? = _lastThinkingResolution.value,
        languageResolution: LanguageResolution? = _lastLanguageResolution.value,
    ): String {
        val currentSettings = settings.value
        val activePrompts = (customPromptsState.value as? UiState.Success)?.data
            ?.filter { it.active }
            .orEmpty()
        val pinnedMemories = (memoriesState.value as? UiState.Success)?.data
            ?.filter { it.pinned }
            .orEmpty()

        return personalityEngine.buildSystemInstruction(
            settings = currentSettings,
            pinnedMemories = pinnedMemories,
            activePrompts = activePrompts,
            emotionAnalysis = emotionAnalysis,
            mood = mood,
            thinkingResolution = thinkingResolution,
            languageResolution = languageResolution,
        )
    }

    private suspend fun persistMessage(
        conversationId: String,
        role: String,
        content: String,
        providerName: String,
        modelName: String,
        attachmentLabel: String? = null,
        attachmentType: String? = null,
        failed: Boolean = false,
        errorMessage: String? = null,
    ) {
        if (isGuestSession) {
            localGuestStore.addMessage(
                uid = currentUserId,
                conversationId = conversationId,
                role = role,
                content = content,
                providerName = providerName,
                modelName = modelName,
                attachmentLabel = attachmentLabel,
                attachmentType = attachmentType,
                failed = failed,
                errorMessage = errorMessage,
            )
        } else {
            repository.addMessage(
                uid = currentUserId,
                conversationId = conversationId,
                role = role,
                content = content,
                providerName = providerName,
                modelName = modelName,
                attachmentLabel = attachmentLabel,
                attachmentType = attachmentType,
                failed = failed,
                errorMessage = errorMessage,
            )
        }
    }

    private suspend fun recordActivity(category: String, title: String, detail: String, status: String) {
        if (isGuestSession) {
            localGuestStore.logActivity(currentUserId, category, title, detail, status)
        } else {
            repository.logActivity(currentUserId, category, title, detail, status)
        }
    }

    fun sendMessage(rawPrompt: String, speakResponse: Boolean = false) {
        val prompt = rawPrompt.trim()
        val attachment = _pendingAttachment.value
        if (prompt.isEmpty() && attachment == null) return

        val effectivePrompt = prompt.ifEmpty { "Analyze the attached ${attachment?.type ?: "file"}." }
        val dedupKey = "${_activeConversationId.value.orEmpty()}|$effectivePrompt|${attachment != null}"
        if (aiEngine.isDuplicateInFlight(dedupKey)) {
            return
        }

        _chatError.value = null
        _pendingAttachment.value = null
        activeStreamJob?.cancel()

        activeStreamJob = viewModelScope.launch {
            try {
                val currentSettings = settings.value
                val historySnapshot = (messagesState.value as? UiState.Success)?.data.orEmpty()

                // 1. User Emotional Intelligence & Curiosity cue analysis (uncertain, non-diagnostic)
                val eiResult = if (currentSettings.eiEnabled) {
                    eiEngine.analyzeMessage(
                        message = effectivePrompt,
                        recentHistory = historySnapshot,
                        voiceAmplitude = voiceAmplitude.value,
                        explicitMoodCheckIn = if (currentSettings.eiMoodCheckInEnabled) currentSettings.lastMoodCheckIn else null,
                    )
                } else {
                    EmotionAnalysisResult()
                }
                _currentEmotionAnalysis.value = eiResult

                // 2. Language detection & script resolution (supports mid-conversation switching & Roman Hinglish)
                val langResolution = languageEngine.resolveLanguage(
                    mode = currentSettings.languageMode,
                    scriptPreference = currentSettings.scriptPreference,
                    customLanguageName = currentSettings.customLanguageName,
                    userMessage = effectivePrompt,
                    fallbackVoiceLanguage = currentSettings.voiceLanguage,
                )
                _lastLanguageResolution.value = langResolution

                // 3. Parse multi-command / API routing plan
                val parser = MultiCommandParser(
                    disabledApiIds = currentSettings.disabledApiIds,
                    configuredApiIds = currentSettings.apiCredentials.keys,
                )
                val plan = if (attachment?.bitmap == null) {
                    parser.parseToPlan(
                        planId = "plan_${UUID.randomUUID().toString().take(8)}",
                        rawPrompt = effectivePrompt,
                        maxConcurrency = currentSettings.maxConcurrentTasks,
                    )
                } else null

                val shouldOrchestrate = plan != null &&
                    (plan.isMultiCommand || plan.tasks.firstOrNull()?.targetApiId != null)

                // 4. Adaptive Fast/Balanced/Deep Thinking resolution
                val thinkingRes = thinkingEngine.resolveThinking(
                    requestedMode = currentSettings.thinkingMode,
                    prompt = effectivePrompt,
                    configuredGeminiModel = currentSettings.geminiModel,
                    hasAttachment = attachment != null,
                    isMultiCommand = shouldOrchestrate,
                )
                _lastThinkingResolution.value = thinkingRes

                // 5. Dynamic deterministic Mood resolution (13 expressive states)
                val resolvedMood = moodEngine.resolveMood(
                    autoMoodEnabled = currentSettings.autoMoodEnabled,
                    manualMood = currentSettings.manualMood,
                    currentMood = _currentMood.value,
                    prompt = effectivePrompt,
                    emotionAnalysis = eiResult,
                    resolvedThinking = thinkingRes.resolvedMode,
                    preset = currentSettings.personalityPreset,
                )
                _currentMood.value = resolvedMood

                val sysInstruction = buildSystemInstruction(
                    emotionAnalysis = eiResult,
                    mood = resolvedMood,
                    thinkingResolution = thinkingRes,
                    languageResolution = langResolution,
                )

                val convId = _activeConversationId.value ?: run {
                    val newId = if (isGuestSession) {
                        localGuestStore.createConversation(
                            uid = currentUserId,
                            title = effectivePrompt.take(54),
                            providerUsed = currentSettings.selectedProvider.displayName,
                        )
                    } else {
                        repository.createConversation(
                            uid = currentUserId,
                            title = effectivePrompt.take(54),
                            providerUsed = currentSettings.selectedProvider.displayName,
                        ).getOrElse { err ->
                            _chatError.value = err.localizedMessage ?: "Failed to create conversation"
                            return@launch
                        }
                    }
                    _activeConversationId.value = newId
                    newId
                }

                val modelId = when (currentSettings.selectedProvider) {
                    AiProviderType.GEMINI -> thinkingRes.recommendedGeminiModel
                    AiProviderType.OPENAI -> currentSettings.openAiModel
                    AiProviderType.OPENROUTER -> currentSettings.openRouterModel
                }

                persistMessage(
                    conversationId = convId,
                    role = "user",
                    content = effectivePrompt,
                    providerName = currentSettings.selectedProvider.displayName,
                    modelName = modelId,
                    attachmentLabel = attachment?.label,
                    attachmentType = attachment?.type,
                )

                val allowOrchestrationFlow = shouldOrchestrate &&
                    !(thinkingRes.skipUnnecessaryTools && plan?.isMultiCommand == false && plan.tasks.firstOrNull()?.targetApiId == null)

                if (allowOrchestrationFlow && plan != null) {
                    activeOrchestrationConvId = convId
                    _isExecuting.value = true
                    try {
                        val finishedPlan = orchestrator.executeMultiCommandPlan(
                            plan = plan,
                            scope = viewModelScope,
                            settings = currentSettings,
                            systemInstruction = sysInstruction,
                            attachedDocumentText = attachment?.documentText,
                            onCreateTaskRecord = { tTitle, tNotes ->
                                if (isGuestSession) {
                                    localGuestStore.createTask(currentUserId, tTitle, tNotes, "MEDIUM", 0L, false)
                                } else {
                                    repository.createTask(currentUserId, tTitle, tNotes, "MEDIUM", 0L, false)
                                }
                            },
                            onLogActivity = { cat, title, detail, status ->
                                recordActivity(cat, title, detail, status)
                            },
                        )
                        val report = orchestrator.formatAggregatedReport(finishedPlan)
                        orchestrator.parallelEngine.setAggregatedSummary(report)
                        persistMessage(
                            conversationId = convId,
                            role = "model",
                            content = report,
                            providerName = "${currentSettings.selectedProvider.displayName} • Orchestrator",
                            modelName = modelId,
                            failed = finishedPlan.failedCount == finishedPlan.totalCount && finishedPlan.totalCount > 0,
                        )
                        if (speakResponse || currentSettings.autoSpeakResponses) {
                            speakText(report, langResolution.voiceLanguage)
                        }
                    } finally {
                        _isExecuting.value = false
                    }
                    return@launch
                }

                // Standard streaming chat response with ThinkingMode & safe TTL response cache
                _isThinking.value = true
                _streamingText.value = ""

                var finalContent = ""
                var usedProvider = currentSettings.selectedProvider
                var usedModel = modelId

                try {
                    aiEngine.streamChatResponse(
                        promptText = effectivePrompt,
                        history = historySnapshot,
                        attachedImage = attachment?.bitmap,
                        attachedDocumentText = attachment?.documentText,
                        systemInstruction = sysInstruction,
                        settings = currentSettings,
                        thinkingResolution = thinkingRes,
                        allowSafeCache = historySnapshot.isEmpty() && !speakResponse,
                    ).collect { event ->
                        _isThinking.value = false
                        _streamingText.value = event.accumulatedText
                        finalContent = event.accumulatedText
                        usedProvider = event.providerUsed
                        usedModel = event.modelUsed
                    }

                    _isThinking.value = false
                    _streamingText.value = null

                    if (finalContent.isNotBlank()) {
                        persistMessage(
                            conversationId = convId,
                            role = "model",
                            content = finalContent,
                            providerName = usedProvider.displayName,
                            modelName = usedModel,
                        )
                        recordActivity(
                            "AI_REQUEST",
                            "${usedProvider.displayName} (${thinkingRes.resolvedMode.label})",
                            "Model: $usedModel • Mood: ${resolvedMood.label} (${finalContent.length} chars)",
                            "SUCCESS",
                        )
                        if (speakResponse || currentSettings.autoSpeakResponses) {
                            speakText(finalContent, langResolution.voiceLanguage)
                        }
                    }
                } catch (e: CancellationException) {
                    _isThinking.value = false
                    _streamingText.value = null
                    throw e
                } catch (e: Exception) {
                    _isThinking.value = false
                    _streamingText.value = null
                    val errMsg = e.localizedMessage ?: "AI request failed."
                    _chatError.value = errMsg
                    persistMessage(
                        conversationId = convId,
                        role = "model",
                        content = "Request failed: $errMsg",
                        providerName = usedProvider.displayName,
                        modelName = usedModel,
                        failed = true,
                        errorMessage = errMsg,
                    )
                    recordActivity("ERROR", "AI generation failed", errMsg, "FAILED")
                }
            } finally {
                aiEngine.clearInFlight(dedupKey)
            }
        }
    }

    fun stopStreaming() {
        activeStreamJob?.cancel()
        orchestrator.parallelEngine.cancelAll()
        _isThinking.value = false
        _isExecuting.value = false
        _streamingText.value = null
    }

    // --- Live Orchestration Controls ---

    fun approveOrchestratedTask(taskId: String) {
        viewModelScope.launch { orchestrator.parallelEngine.approveTask(taskId) }
    }

    fun rejectOrchestratedTask(taskId: String) {
        viewModelScope.launch { orchestrator.parallelEngine.rejectTask(taskId) }
    }

    fun pauseOrchestration() {
        viewModelScope.launch { orchestrator.parallelEngine.pauseExecution() }
    }

    fun resumeOrchestration() {
        viewModelScope.launch { orchestrator.parallelEngine.resumeExecution() }
    }

    fun cancelOrchestratedTask(taskId: String) {
        viewModelScope.launch { orchestrator.parallelEngine.cancelTask(taskId) }
    }

    fun retryFailedOrchestratedTasks() {
        activeOrchestrationJob?.cancel()
        activeOrchestrationJob = viewModelScope.launch {
            _isExecuting.value = true
            try {
                val updated = orchestrator.retryFailedInCurrentPlan(
                    scope = viewModelScope,
                    settings = settings.value,
                    systemInstruction = buildSystemInstruction(_currentEmotionAnalysis.value),
                    attachedDocumentText = null,
                    onCreateTaskRecord = { tTitle, tNotes ->
                        if (isGuestSession) localGuestStore.createTask(currentUserId, tTitle, tNotes, "MEDIUM", 0L, false)
                        else repository.createTask(currentUserId, tTitle, tNotes, "MEDIUM", 0L, false)
                    },
                    onLogActivity = { c, t, d, s -> recordActivity(c, t, d, s) },
                )
                val convId = activeOrchestrationConvId ?: _activeConversationId.value
                if (updated != null && convId != null && updated.isFinished) {
                    val report = orchestrator.formatAggregatedReport(updated)
                    persistMessage(
                        conversationId = convId,
                        role = "model",
                        content = "Retry Update:\n\n$report",
                        providerName = "${settings.value.selectedProvider.displayName} • Orchestrator",
                        modelName = settings.value.geminiModel,
                    )
                }
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun clearOrchestrationPlan() {
        orchestrator.parallelEngine.clearPlan()
    }

    // --- Continuous Task Mode ---

    fun startContinuousObjective(objective: String) {
        if (objective.isBlank()) return
        activeContinuousJob?.cancel()
        orchestrator.startContinuousObjective(objective)
        activeContinuousJob = viewModelScope.launch {
            orchestrator.runNextContinuousPhases(
                settings = settings.value,
                systemInstruction = buildSystemInstruction(_currentEmotionAnalysis.value),
            )
        }
    }

    fun approveContinuousGate() {
        activeContinuousJob?.cancel()
        activeContinuousJob = viewModelScope.launch {
            orchestrator.approveContinuousGateAndResume(
                settings = settings.value,
                systemInstruction = buildSystemInstruction(_currentEmotionAnalysis.value),
            )
        }
    }

    fun cancelContinuousObjective() {
        activeContinuousJob?.cancel()
        orchestrator.cancelContinuousObjective()
    }

    // --- Universal API Hub Controls ---

    fun testApiConnection(entry: ApiCatalogEntry, query: String, credential: String) {
        viewModelScope.launch {
            val existingCred = settings.value.apiCredentials[entry.id]
            if (credential.isNotBlank() && credential != existingCred) {
                preferences.saveApiCredential(entry.id, credential)
            }
            val effectiveCred = credential.ifBlank { existingCred }
            _notice.value = OptimisticNotice("Testing ${entry.name}...")
            val res = apiHubEngine.execute(entry, query.ifBlank { entry.sampleQuery }, effectiveCred, bypassCache = true)
            res.onSuccess { exec ->
                _notice.value = OptimisticNotice("${entry.name}: HTTP ${exec.httpStatus} (${exec.latencyMs}ms)")
                recordActivity("PLUGIN", "API Hub Test: ${entry.name}", exec.summary.take(200), "SUCCESS")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "API test failed"
                _notice.value = OptimisticNotice("${entry.name}: $msg", isError = true)
                recordActivity("ERROR", "API Hub Test Failed: ${entry.name}", msg, "FAILED")
            }
        }
    }

    fun testAllApis() {
        if (_isTestingAllApis.value) return
        viewModelScope.launch {
            _isTestingAllApis.value = true
            _notice.value = OptimisticNotice("Testing all registered public-apis endpoints...")
            try {
                val s = settings.value
                val report = apiHubEngine.testAllIntegrations(
                    credentials = s.apiCredentials,
                    disabledApiIds = s.disabledApiIds,
                    bypassCache = true,
                )
                _apiTestReport.value = report
                val summary = "API Suite: ${report.working.size} working, ${report.failed.size} failed, ${report.unconfigured.size} unconfigured"
                _notice.value = OptimisticNotice(summary, isError = report.failed.isNotEmpty())
                recordActivity("PLUGIN", "API Hub Suite Test", summary, if (report.failed.isEmpty()) "SUCCESS" else "PARTIAL")
            } finally {
                _isTestingAllApis.value = false
            }
        }
    }

    fun toggleApiEnabled(apiId: String, enabled: Boolean) {
        viewModelScope.launch { preferences.setApiEnabled(apiId, enabled) }
    }

    fun saveApiCredential(apiId: String, secret: String) {
        viewModelScope.launch {
            preferences.saveApiCredential(apiId, secret)
            val updatedCreds = settings.value.apiCredentials.toMutableMap()
            if (secret.isBlank()) updatedCreds.remove(apiId) else updatedCreds[apiId] = secret.trim()
            apiHubEngine.syncCredentialState(updatedCreds)
            _notice.value = OptimisticNotice(
                if (secret.isBlank()) "Credential removed from local vault." else "Credential updated securely in local vault."
            )
        }
    }

    fun retryFailedMessage(failedMessage: ChatMessage) {
        val messages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val idx = messages.indexOfFirst { it.id == failedMessage.id }
        val precedingUser = if (idx > 0) {
            messages.subList(0, idx).lastOrNull { it.role == "user" }
        } else null
        if (precedingUser != null) {
            sendMessage(precedingUser.content)
        }
    }

    fun regenerateLastResponse() {
        val messages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val lastUser = messages.lastOrNull { it.role == "user" } ?: return
        sendMessage(lastUser.content)
    }

    // --- Voice ---

    fun startVoiceDictation(onTranscriptReady: (String) -> Unit) {
        val lang = settings.value.voiceLanguage
        voiceController.startListening(
            language = lang,
            onResult = { text -> onTranscriptReady(text) },
            onError = { err -> _notice.value = OptimisticNotice(err, isError = true) },
        )
    }

    fun stopVoiceDictation() = voiceController.stopListening()

    fun speakText(text: String, overrideLanguage: VoiceLanguage? = null) {
        val s = settings.value
        val lang = overrideLanguage ?: _lastLanguageResolution.value?.voiceLanguage ?: s.voiceLanguage
        voiceController.speak(
            text = text,
            language = lang,
            preferFemale = s.preferFemaleVoice,
            speechRate = s.ttsSpeechRate,
            pitch = s.ttsPitch,
            selectedVoiceName = s.selectedVoiceName,
        )
    }

    fun stopSpeaking() = voiceController.stopSpeaking()

    // --- Conversations Management ---

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateConversation(conversationId, title = newTitle)
            } else {
                repository.updateConversation(currentUserId, conversationId, title = newTitle)
                    .onFailure { _notice.value = OptimisticNotice(it.localizedMessage ?: "Rename failed", isError = true) }
            }
        }
    }

    fun toggleArchiveConversation(conv: Conversation) {
        val target = !conv.archived
        _optimisticConvArchived.value = _optimisticConvArchived.value + (conv.id to target)
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateConversation(conv.id, archived = target)
                _optimisticConvArchived.value = _optimisticConvArchived.value - conv.id
            } else {
                val res = repository.updateConversation(currentUserId, conv.id, archived = target)
                if (res.isFailure) {
                    _optimisticConvArchived.value = _optimisticConvArchived.value - conv.id
                    _notice.value = OptimisticNotice(
                        message = "Failed to update archive status",
                        isError = true,
                        retryAction = { toggleArchiveConversation(conv) },
                    )
                } else {
                    _optimisticConvArchived.value = _optimisticConvArchived.value - conv.id
                }
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            if (isGuestSession) localGuestStore.deleteConversation(conversationId)
            else repository.deleteConversation(currentUserId, conversationId)
        }
    }

    fun loadMoreConversations() {
        if (isGuestSession || _isLoadingMore.value || !_hasMoreConversations.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            val res = repository.loadConversationsPage(currentUserId, settings.value.pageSize, convCursor)
            res.onSuccess { page ->
                convCursor = page.lastSnapshot
                _hasMoreConversations.value = page.hasMore
                _extraConversations.value = (_extraConversations.value + page.items).distinctBy { it.id }
            }
            _isLoadingMore.value = false
        }
    }

    // --- Agents ---

    fun runAgent(agentType: AgentType, input: String) {
        val cleanInput = input.trim()
        if (cleanInput.isEmpty()) return
        activeAgentJob?.cancel()
        activeAgentJob = viewModelScope.launch {
            _isExecuting.value = true
            val runId = if (isGuestSession) {
                localGuestStore.createAgentRun(currentUserId, agentType, cleanInput)
            } else {
                repository.createAgentRun(currentUserId, agentType, cleanInput).getOrElse { err ->
                    _isExecuting.value = false
                    _notice.value = OptimisticNotice(err.localizedMessage ?: "Failed to start agent", isError = true)
                    return@launch
                }
            }

            try {
                val contextEnrichment = when (agentType) {
                    AgentType.RESEARCH -> {
                        val web = pluginEngine.searchWeb(cleanInput).getOrNull()
                        val parser = MultiCommandParser(settings.value.disabledApiIds, settings.value.apiCredentials.keys)
                        val route = parser.routeClause(cleanInput)
                        val apiText = route.targetApiId?.let { apiId ->
                            com.example.data.apihub.ApiRegistry.findById(apiId)?.let { entry ->
                                apiHubEngine.execute(
                                    entry,
                                    route.parameters["query"] ?: cleanInput,
                                    settings.value.apiCredentials[entry.id],
                                ).getOrNull()?.let { "\n\nVerified ${entry.name} Output:\n${it.summary}" }
                            }
                        }.orEmpty()
                        val webText = if (!web.isNullOrBlank()) "\n\nLive Web Context:\n$web" else ""
                        "$webText$apiText"
                    }
                    AgentType.ANDROID -> {
                        val diag = androidController.getDeviceDiagnostics()
                        "\n\nDevice Telemetry: ${diag.manufacturer} ${diag.deviceModel}, Android ${diag.androidVersion} (SDK ${diag.sdkInt}), Network: ${diag.networkType}, Battery: ${diag.batteryPercent}%, RAM: ${diag.availableRamMb}/${diag.totalRamMb} MB"
                    }
                    AgentType.API_INTEGRATION -> {
                        val parser = MultiCommandParser(settings.value.disabledApiIds, settings.value.apiCredentials.keys)
                        val route = parser.routeClause(cleanInput)
                        val apiId = route.targetApiId ?: "wikipedia_summary"
                        val entry = com.example.data.apihub.ApiRegistry.findById(apiId)
                        if (entry != null) {
                            val res = apiHubEngine.execute(entry, route.parameters["query"] ?: cleanInput, settings.value.apiCredentials[entry.id])
                            res.fold(
                                onSuccess = { "\n\nVerified ${entry.name} Output:\n${it.summary}\n${it.rawJson.take(1500)}" },
                                onFailure = { "\n\nAPI Integration Notice (${entry.name}): ${it.localizedMessage}" },
                            )
                        } else ""
                    }
                    else -> ""
                }

                val buffer = StringBuilder()
                aiEngine.streamChatResponse(
                    promptText = "$cleanInput$contextEnrichment",
                    history = emptyList(),
                    attachedImage = null,
                    attachedDocumentText = null,
                    systemInstruction = "${buildSystemInstruction()}\n\n${agentType.systemPrompt}",
                    settings = settings.value,
                ).collect { ev ->
                    buffer.clear()
                    buffer.append(ev.accumulatedText)
                }

                val finalOutput = buffer.toString().ifBlank { "Agent completed with empty response." }
                if (isGuestSession) localGuestStore.updateAgentRun(runId, "COMPLETED", finalOutput, null)
                else repository.updateAgentRun(currentUserId, runId, status = "COMPLETED", output = finalOutput)
                recordActivity("AGENT", "${agentType.title} completed", cleanInput.take(120), "SUCCESS")
            } catch (e: CancellationException) {
                if (isGuestSession) localGuestStore.updateAgentRun(runId, "CANCELLED", "Execution cancelled.", null)
                else repository.updateAgentRun(currentUserId, runId, status = "CANCELLED", output = "Execution cancelled.")
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Agent execution failed"
                if (isGuestSession) localGuestStore.updateAgentRun(runId, "FAILED", "", msg)
                else repository.updateAgentRun(currentUserId, runId, status = "FAILED", output = "", errorMessage = msg)
                recordActivity("ERROR", "${agentType.title} failed", msg, "FAILED")
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun cancelActiveAgent() {
        activeAgentJob?.cancel()
        _isExecuting.value = false
    }

    // --- Tasks & Automations ---

    fun createTask(title: String, notes: String, priority: String, dueAtMillis: Long, reminderEnabled: Boolean) {
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.createTask(currentUserId, title, notes, priority, dueAtMillis, reminderEnabled)
                recordActivity("ANDROID_ACTION", "Task created", title, "SUCCESS")
            } else {
                repository.createTask(currentUserId, title, notes, priority, dueAtMillis, reminderEnabled)
                    .onSuccess { recordActivity("ANDROID_ACTION", "Task created", title, "SUCCESS") }
                    .onFailure { _notice.value = OptimisticNotice(it.localizedMessage ?: "Failed to create task", isError = true) }
            }
        }
    }

    fun toggleTaskCompleted(task: TaskItem) {
        val next = !task.completed
        _optimisticTaskCompleted.value = _optimisticTaskCompleted.value + (task.id to next)
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateTask(task.id, task.title, task.notes, task.priority, task.dueAtMillis, task.reminderEnabled, next)
                _optimisticTaskCompleted.value = _optimisticTaskCompleted.value - task.id
            } else {
                val res = repository.updateTask(
                    currentUserId, task.id, task.title, task.notes, task.priority, task.dueAtMillis, task.reminderEnabled, next
                )
                if (res.isFailure) {
                    _optimisticTaskCompleted.value = _optimisticTaskCompleted.value - task.id
                    _notice.value = OptimisticNotice("Failed to update task — rolled back", isError = true, retryAction = { toggleTaskCompleted(task) })
                } else {
                    _optimisticTaskCompleted.value = _optimisticTaskCompleted.value - task.id
                }
            }
        }
    }

    fun editTask(task: TaskItem, title: String, notes: String, priority: String) {
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateTask(task.id, title, notes, priority, task.dueAtMillis, task.reminderEnabled, task.completed)
            } else {
                repository.updateTask(currentUserId, task.id, title, notes, priority, task.dueAtMillis, task.reminderEnabled, task.completed)
                    .onFailure { _notice.value = OptimisticNotice(it.localizedMessage ?: "Update failed", isError = true) }
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            if (isGuestSession) localGuestStore.deleteTask(taskId)
            else repository.deleteTask(currentUserId, taskId)
        }
    }

    fun loadMoreTasks() {
        if (isGuestSession || _isLoadingMore.value || !_hasMoreTasks.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            repository.loadTasksPage(currentUserId, settings.value.pageSize, taskCursor).onSuccess { page ->
                taskCursor = page.lastSnapshot
                _hasMoreTasks.value = page.hasMore
                _extraTasks.value = (_extraTasks.value + page.items).distinctBy { it.id }
            }
            _isLoadingMore.value = false
        }
    }

    fun createAutomation(
        name: String,
        triggerType: String,
        triggerValue: String,
        actionType: String,
        actionPayload: String,
        requiresConfirmation: Boolean,
    ) {
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.createAutomation(currentUserId, name, triggerType, triggerValue, actionType, actionPayload, requiresConfirmation)
            } else {
                repository.createAutomation(currentUserId, name, triggerType, triggerValue, actionType, actionPayload, requiresConfirmation)
                    .onFailure { _notice.value = OptimisticNotice(it.localizedMessage ?: "Failed to create automation", isError = true) }
            }
        }
    }

    fun toggleAutomationEnabled(rule: AutomationRule) {
        val next = !rule.enabled
        _optimisticAutomationEnabled.value = _optimisticAutomationEnabled.value + (rule.id to next)
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateAutomation(rule.id, enabled = next, lastRunStatus = null)
                _optimisticAutomationEnabled.value = _optimisticAutomationEnabled.value - rule.id
            } else {
                val res = repository.updateAutomation(currentUserId, rule.id, enabled = next)
                if (res.isFailure) {
                    _optimisticAutomationEnabled.value = _optimisticAutomationEnabled.value - rule.id
                    _notice.value = OptimisticNotice("Failed to toggle automation — rolled back", isError = true)
                } else {
                    _optimisticAutomationEnabled.value = _optimisticAutomationEnabled.value - rule.id
                }
            }
        }
    }

    fun executeAutomation(rule: AutomationRule) {
        viewModelScope.launch {
            _isExecuting.value = true
            try {
                when (rule.actionType) {
                    "AI_BRIEFING" -> {
                        sendMessage(rule.actionPayload.ifBlank { "Give a crisp 3-point briefing." }, speakResponse = true)
                    }
                    "CREATE_TASK" -> createTask(rule.actionPayload.ifBlank { rule.name }, "Automation: ${rule.name}", "MEDIUM", 0L, false)
                    "OPEN_APP" -> {
                        val res = androidController.openSupportedApp(rule.actionPayload.trim())
                        if (res.isFailure) _notice.value = OptimisticNotice(res.exceptionOrNull()?.message ?: "Failed to open app", isError = true)
                    }
                    "ANNOUNCE_TTS" -> speakText(rule.actionPayload.ifBlank { rule.name })
                }
                if (isGuestSession) localGuestStore.updateAutomation(rule.id, null, "SUCCESS")
                else repository.updateAutomation(currentUserId, rule.id, lastRunStatus = "SUCCESS")
                recordActivity("AUTOMATION", "Executed ${rule.name}", rule.actionType, "SUCCESS")
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun deleteAutomation(id: String) {
        viewModelScope.launch {
            if (isGuestSession) localGuestStore.deleteAutomation(id)
            else repository.deleteAutomation(currentUserId, id)
        }
    }

    // --- Memories & Export ---

    fun createMemory(category: String, content: String, pinned: Boolean) {
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.createMemory(currentUserId, category, content, "User", pinned)
            } else {
                repository.createMemory(currentUserId, category, content, "User", pinned)
                    .onFailure { _notice.value = OptimisticNotice(it.localizedMessage ?: "Failed to save memory", isError = true) }
            }
        }
    }

    fun editMemory(memory: MemoryItem, newCategory: String, newContent: String, pinned: Boolean) {
        val clean = newContent.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateMemory(memory.id, newCategory, clean, pinned)
                _notice.value = OptimisticNotice("Memory updated.")
            } else {
                repository.updateMemory(currentUserId, memory.id, newCategory, clean, pinned)
                    .onSuccess { _notice.value = OptimisticNotice("Memory updated.") }
                    .onFailure { _notice.value = OptimisticNotice(it.localizedMessage ?: "Failed to update memory", isError = true) }
            }
        }
    }

    fun toggleMemoryPinned(memory: MemoryItem) {
        val next = !memory.pinned
        _optimisticMemoryPinned.value = _optimisticMemoryPinned.value + (memory.id to next)
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateMemory(memory.id, memory.category, memory.content, next)
                _optimisticMemoryPinned.value = _optimisticMemoryPinned.value - memory.id
            } else {
                val res = repository.updateMemory(currentUserId, memory.id, memory.category, memory.content, next)
                if (res.isFailure) {
                    _optimisticMemoryPinned.value = _optimisticMemoryPinned.value - memory.id
                    _notice.value = OptimisticNotice("Failed to update memory", isError = true)
                } else {
                    _optimisticMemoryPinned.value = _optimisticMemoryPinned.value - memory.id
                }
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            if (isGuestSession) localGuestStore.deleteMemory(memoryId)
            else repository.deleteMemory(currentUserId, memoryId)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            if (isGuestSession) localGuestStore.clearAllMemories()
            else repository.clearAllMemories(currentUserId)
        }
    }

    fun exportMemoriesToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
            val arr = JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("category", m.category)
                        put("content", m.content)
                        put("source", m.source)
                        put("pinned", m.pinned)
                    })
                }
            }
            val payload = JSONObject().apply {
                put("exportedAtMillis", System.currentTimeMillis())
                put("accountType", if (isGuestSession) "Guest" else "Google")
                put("memoryCount", memories.size)
                put("memories", arr)
            }.toString(2)

            val ok = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        true
                    } ?: false
                } catch (_: Exception) {
                    false
                }
            }
            _notice.value = if (ok) {
                OptimisticNotice("Exported ${memories.size} memory record(s) to JSON.")
            } else {
                OptimisticNotice("Unable to write memory export file.", isError = true)
            }
        }
    }

    fun loadMoreMemories() {
        if (isGuestSession || _isLoadingMore.value || !_hasMoreMemories.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            repository.loadMemoriesPage(currentUserId, settings.value.pageSize, memoryCursor).onSuccess { page ->
                memoryCursor = page.lastSnapshot
                _hasMoreMemories.value = page.hasMore
                _extraMemories.value = (_extraMemories.value + page.items).distinctBy { it.id }
            }
            _isLoadingMore.value = false
        }
    }

    // --- Custom Prompts ---

    fun createCustomPrompt(title: String, promptText: String, category: String) {
        viewModelScope.launch {
            if (isGuestSession) localGuestStore.createCustomPrompt(currentUserId, title, promptText, category, true)
            else repository.createCustomPrompt(currentUserId, title, promptText, category, active = true)
        }
    }

    fun toggleCustomPromptActive(prompt: CustomPrompt) {
        val next = !prompt.active
        _optimisticPromptActive.value = _optimisticPromptActive.value + (prompt.id to next)
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.updateCustomPrompt(prompt.id, prompt.title, prompt.promptText, prompt.category, next)
                _optimisticPromptActive.value = _optimisticPromptActive.value - prompt.id
            } else {
                val res = repository.updateCustomPrompt(
                    currentUserId, prompt.id, prompt.title, prompt.promptText, prompt.category, next
                )
                if (res.isFailure) {
                    _optimisticPromptActive.value = _optimisticPromptActive.value - prompt.id
                    _notice.value = OptimisticNotice("Failed to toggle custom prompt", isError = true)
                } else {
                    _optimisticPromptActive.value = _optimisticPromptActive.value - prompt.id
                }
            }
        }
    }

    fun deleteCustomPrompt(promptId: String) {
        viewModelScope.launch {
            if (isGuestSession) localGuestStore.deleteCustomPrompt(promptId)
            else repository.deleteCustomPrompt(currentUserId, promptId)
        }
    }

    // --- Plugins & Providers ---

    fun testProviderConnection(provider: AiProviderType) {
        viewModelScope.launch {
            _notice.value = OptimisticNotice("Testing ${provider.displayName} connection...")
            val res = aiEngine.testConnection(provider, settings.value)
            res.onSuccess { msg ->
                _notice.value = OptimisticNotice(msg)
                recordActivity("AI_REQUEST", "${provider.displayName} test", msg, "SUCCESS")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Connection failed"
                _notice.value = OptimisticNotice(msg, isError = true)
                recordActivity("ERROR", "${provider.displayName} test failed", msg, "FAILED")
            }
        }
    }

    fun testAndConnectPlugin(plugin: PluginConnection, credential: String) {
        viewModelScope.launch {
            if (credential.isNotBlank()) preferences.savePluginCredential(plugin.pluginKey, credential)
            val res = pluginEngine.testAndVerifyPlugin(plugin.pluginKey, credential)
            res.onSuccess { msg ->
                if (isGuestSession) localGuestStore.updatePluginConnection(currentUserId, plugin.pluginKey, true, msg)
                else repository.updatePluginConnection(currentUserId, plugin.pluginKey, true, msg)
                recordActivity("PLUGIN", "${plugin.name} connected", msg, "SUCCESS")
                _notice.value = OptimisticNotice("${plugin.name}: $msg")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Verification failed"
                if (isGuestSession) localGuestStore.updatePluginConnection(currentUserId, plugin.pluginKey, false, msg)
                else repository.updatePluginConnection(currentUserId, plugin.pluginKey, false, msg)
                recordActivity("ERROR", "${plugin.name} connection failed", msg, "FAILED")
                _notice.value = OptimisticNotice(msg, isError = true)
            }
        }
    }

    fun disconnectPlugin(plugin: PluginConnection) {
        viewModelScope.launch {
            preferences.savePluginCredential(plugin.pluginKey, "")
            if (isGuestSession) localGuestStore.updatePluginConnection(currentUserId, plugin.pluginKey, false, "Disconnected by user")
            else repository.updatePluginConnection(currentUserId, plugin.pluginKey, false, "Disconnected by user")
            recordActivity("PLUGIN", "${plugin.name} disconnected", "Credentials cleared", "SUCCESS")
        }
    }

    // --- Background Jobs & Activity Logs ---

    fun enqueueBackgroundJob(title: String, jobType: String) {
        viewModelScope.launch {
            val jobId = if (isGuestSession) {
                localGuestStore.createBackgroundJob(currentUserId, title, jobType)
            } else {
                repository.createBackgroundJob(currentUserId, title, jobType).getOrNull() ?: return@launch
            }
            executeBackgroundJobInternal(jobId, title, jobType)
        }
    }

    fun retryBackgroundJob(job: BackgroundJob) {
        viewModelScope.launch { executeBackgroundJobInternal(job.id, job.title, job.jobType) }
    }

    private suspend fun updateJobRecord(jobId: String, status: String, progress: Long, summary: String, error: String? = null) {
        if (isGuestSession) localGuestStore.updateBackgroundJob(jobId, status, progress, summary, error)
        else repository.updateBackgroundJob(currentUserId, jobId, status, progress, summary, error)
    }

    private suspend fun executeBackgroundJobInternal(jobId: String, title: String, jobType: String) {
        try {
            updateJobRecord(jobId, "PROCESSING", 25L, "Running $jobType...")
            delay(350L)
            val summary = when (jobType) {
                "DIAGNOSTICS_SNAPSHOT" -> {
                    val d = androidController.getDeviceDiagnostics()
                    updateJobRecord(jobId, "PROCESSING", 70L, "Collecting device metrics...")
                    delay(200L)
                    "${d.manufacturer} ${d.deviceModel} • Android ${d.androidVersion} • ${d.networkType} • RAM ${d.availableRamMb}/${d.totalRamMb} MB"
                }
                "AI_HEALTH_CHECK" -> {
                    updateJobRecord(jobId, "PROCESSING", 65L, "Probing Gemini App Check...")
                    aiEngine.testConnection(settings.value.selectedProvider, settings.value).getOrElse { throw it }
                }
                else -> {
                    updateJobRecord(jobId, "PROCESSING", 75L, "Processing queued operation...")
                    delay(250L)
                    "Completed job '$title'"
                }
            }
            updateJobRecord(jobId, "COMPLETED", 100L, summary)
            recordActivity("AUTOMATION", "Job completed: $title", summary, "SUCCESS")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Background job failed"
            updateJobRecord(jobId, "FAILED", 0L, "Failed", err)
            recordActivity("ERROR", "Job failed: $title", err, "FAILED")
        }
    }

    fun loadMoreActivityLogs() {
        if (isGuestSession || _isLoadingMore.value || !_hasMoreLogs.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            repository.loadActivityLogsPage(currentUserId, settings.value.pageSize, logCursor).onSuccess { page ->
                logCursor = page.lastSnapshot
                _hasMoreLogs.value = page.hasMore
                _extraLogs.value = (_extraLogs.value + page.items).distinctBy { it.id }
            }
            _isLoadingMore.value = false
        }
    }

    // --- Account Deletion ---

    fun deleteAccountDataAndSignOut(onDeleteFirebaseUser: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            if (isGuestSession) {
                localGuestStore.clearAllGuestData()
                preferences.endGuestSession(clearGuestUid = true)
                _notice.value = OptimisticNotice("Local guest data cleared.")
            } else {
                val dataRes = repository.deleteAllUserData(currentUserId)
                if (dataRes.isFailure) {
                    _notice.value = OptimisticNotice(
                        dataRes.exceptionOrNull()?.localizedMessage ?: "Failed to erase cloud records.",
                        isError = true,
                    )
                    return@launch
                }
                val authRes = onDeleteFirebaseUser()
                if (authRes.isFailure) {
                    _notice.value = OptimisticNotice(
                        authRes.exceptionOrNull()?.localizedMessage
                            ?: "Cloud records removed, please sign in again briefly to confirm Firebase Auth deletion.",
                        isError = true,
                    )
                }
            }
        }
    }

    // --- Preferences Updates ---

    fun updateProvider(provider: AiProviderType) { viewModelScope.launch { preferences.updateProvider(provider) } }
    fun updateModels(gemini: String, openAi: String, openRouter: String) {
        viewModelScope.launch { preferences.updateModels(gemini, openAi, openRouter) }
    }
    fun updateProviderKeys(openAiKey: String, openRouterKey: String) {
        viewModelScope.launch { preferences.updateProviderKeys(openAiKey, openRouterKey) }
    }
    fun updateProviderOptions(fallback: Boolean, timeoutSeconds: Int) {
        viewModelScope.launch { preferences.updateProviderOptions(fallback, timeoutSeconds) }
    }
    fun updateVoiceSettings(
        language: VoiceLanguage,
        preferFemale: Boolean,
        rate: Float,
        pitch: Float,
        autoSpeak: Boolean,
        wakePhrase: String,
        wakeEnabled: Boolean,
    ) {
        viewModelScope.launch {
            preferences.updateVoiceSettings(language, preferFemale, rate, pitch, autoSpeak, wakePhrase, wakeEnabled)
        }
    }
    fun updateAppearanceAndPerformance(highDetail: Boolean, particles: Boolean, pageSize: Int) {
        viewModelScope.launch { preferences.updateAppearanceAndPerformance(highDetail, particles, pageSize) }
    }
    fun updatePrivacyAndNotifications(autoMemory: Boolean, redact: Boolean, announce: Boolean, apps: String) {
        viewModelScope.launch { preferences.updatePrivacyAndNotifications(autoMemory, redact, announce, apps) }
    }
    fun updateFeatureFlags(voice: Boolean, agents: Boolean, plugins: Boolean, automation: Boolean) {
        viewModelScope.launch { preferences.updateFeatureFlags(voice, agents, plugins, automation) }
    }
    fun updateEmotionalIntelligence(enabled: Boolean, transparency: Boolean, moodCheckIn: Boolean, lastMood: String) {
        viewModelScope.launch { preferences.updateEmotionalIntelligence(enabled, transparency, moodCheckIn, lastMood) }
    }
    fun updatePersonality(profile: PersonalityProfile, length: ResponseLength, humor: HumorPreference) {
        viewModelScope.launch { preferences.updatePersonality(profile, length, humor) }
    }
    fun updateThinkingAndMood(thinkingMode: ThinkingMode, autoMoodEnabled: Boolean, manualMood: RaphaelMood) {
        viewModelScope.launch {
            preferences.updateThinkingAndMood(thinkingMode, autoMoodEnabled, manualMood)
            if (!autoMoodEnabled) _currentMood.value = manualMood
        }
    }
    fun updatePersonalityStudio(
        preset: PersonalityPreset,
        toneStyle: ToneStyle,
        humorLevel: HumorLevel,
        formalityLevel: FormalityLevel,
        responseLength: ResponseLength,
        proactivityLevel: ProactivityLevel,
        empathyLevel: EmpathyLevel,
        addressingStyle: AddressingStyle,
        customAddressingTitle: String,
        languageMode: LanguageMode,
        customLanguageName: String,
        scriptPreference: ScriptPreference,
        customInstructions: String,
    ) {
        viewModelScope.launch {
            preferences.updatePersonalityStudio(
                preset = preset,
                toneStyle = toneStyle,
                humorLevel = humorLevel,
                formalityLevel = formalityLevel,
                responseLength = responseLength,
                proactivityLevel = proactivityLevel,
                empathyLevel = empathyLevel,
                addressingStyle = addressingStyle,
                customAddressingTitle = customAddressingTitle,
                languageMode = languageMode,
                customLanguageName = customLanguageName,
                scriptPreference = scriptPreference,
                customInstructions = customInstructions,
            )
            _notice.value = OptimisticNotice("Personality & Studio preferences saved.")
        }
    }
    fun updateSelectedVoice(voiceName: String) {
        viewModelScope.launch { preferences.saveVoiceSelection(voiceName) }
    }
    fun generateStudioPreview(draftSettings: RaphaelSettings, samplePrompt: String, mood: RaphaelMood): String {
        return personalityEngine.generatePreviewConversation(draftSettings, samplePrompt, mood)
    }
    fun saveProfileFromCurrent(name: String, makeDefault: Boolean = false) {
        val cleanName = name.trim().ifBlank { "Custom Profile" }
        val s = settings.value
        val newId = "prof_${UUID.randomUUID().toString().take(8)}"
        val created = SavedPersonalityProfile(
            id = newId,
            name = cleanName,
            isDefault = makeDefault,
            preset = s.personalityPreset,
            toneStyle = s.toneStyle,
            humorLevel = s.humorLevel,
            formalityLevel = s.formalityLevel,
            responseLength = s.responseLength,
            proactivityLevel = s.proactivityLevel,
            empathyLevel = s.empathyLevel,
            addressingStyle = s.addressingStyle,
            customAddressingTitle = s.customAddressingTitle,
            thinkingMode = s.thinkingMode,
            autoMoodEnabled = s.autoMoodEnabled,
            manualMood = s.manualMood,
            languageMode = s.languageMode,
            customLanguageName = s.customLanguageName,
            scriptPreference = s.scriptPreference,
            customInstructions = s.customInstructions,
        )
        val updatedList = s.savedProfiles.map {
            if (makeDefault) it.copy(isDefault = false) else it
        } + created
        val defaultId = if (makeDefault) newId else s.defaultProfileId
        viewModelScope.launch {
            preferences.savePersonalityProfiles(updatedList, newId, defaultId)
            _notice.value = OptimisticNotice("Saved personality profile '$cleanName'.")
        }
    }
    fun renameProfile(profileId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val s = settings.value
        val updated = s.savedProfiles.map { if (it.id == profileId) it.copy(name = clean) else it }
        viewModelScope.launch { preferences.savePersonalityProfiles(updated, s.activeProfileId, s.defaultProfileId) }
    }
    fun duplicateProfile(profile: SavedPersonalityProfile) {
        val s = settings.value
        val copyId = "prof_${UUID.randomUUID().toString().take(8)}"
        val duplicated = profile.copy(id = copyId, name = "${profile.name} (Copy)", isDefault = false)
        viewModelScope.launch {
            preferences.savePersonalityProfiles(s.savedProfiles + duplicated, s.activeProfileId, s.defaultProfileId)
            _notice.value = OptimisticNotice("Duplicated '${profile.name}'.")
        }
    }
    fun deleteProfile(profileId: String) {
        val s = settings.value
        val updated = s.savedProfiles.filterNot { it.id == profileId }
        val nextActive = if (s.activeProfileId == profileId) "" else s.activeProfileId
        val nextDefault = if (s.defaultProfileId == profileId) "" else s.defaultProfileId
        viewModelScope.launch {
            preferences.savePersonalityProfiles(updated, nextActive, nextDefault)
            _notice.value = OptimisticNotice("Deleted personality profile.")
        }
    }
    fun activateProfile(profile: SavedPersonalityProfile) {
        viewModelScope.launch {
            preferences.applySavedProfile(profile)
            if (!profile.autoMoodEnabled) _currentMood.value = profile.manualMood
            _notice.value = OptimisticNotice("Activated '${profile.name}'.")
        }
    }
    fun deactivateCustomProfile() {
        val s = settings.value
        viewModelScope.launch {
            preferences.savePersonalityProfiles(s.savedProfiles, "", s.defaultProfileId)
            _notice.value = OptimisticNotice("Custom profile deactivated.")
        }
    }
    fun setDefaultProfile(profileId: String) {
        val s = settings.value
        val updated = s.savedProfiles.map { it.copy(isDefault = it.id == profileId) }
        viewModelScope.launch {
            preferences.savePersonalityProfiles(updated, s.activeProfileId, profileId)
            _notice.value = OptimisticNotice("Default profile updated.")
        }
    }
    fun resetPersonalityToDefaults() {
        viewModelScope.launch {
            preferences.resetPersonalityToDefault()
            _currentMood.value = RaphaelMood.NEUTRAL
            _notice.value = OptimisticNotice("Personality & Mood Studio reset to defaults (Ji Boss).")
        }
    }
    fun updateOrchestratorControls(maxConcurrency: Int, continuousEnabled: Boolean) {
        viewModelScope.launch { preferences.updateOrchestratorControls(maxConcurrency, continuousEnabled) }
    }
    fun addRecentSearch(query: String) { viewModelScope.launch { preferences.addRecentSearch(query) } }

    override fun onCleared() {
        super.onCleared()
        activeStreamJob?.cancel()
        activeAgentJob?.cancel()
        activeOrchestrationJob?.cancel()
        activeContinuousJob?.cancel()
        orchestrator.parallelEngine.cancelAll()
        voiceController.release()
    }
}
