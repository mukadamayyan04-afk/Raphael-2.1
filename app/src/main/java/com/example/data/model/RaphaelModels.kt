package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class HologramState(val label: String) {
    IDLE("IDLE"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING"),
    EXECUTING("EXECUTING"),
    ERROR("WARNING"),
}

enum class AiProviderType(val displayName: String, val defaultModel: String) {
    GEMINI("Google Gemini", "gemini-4-hydrogen"),
    OPENAI("OpenAI", "gpt-4o-mini"),
    OPENROUTER("OpenRouter", "google/gemini-2.0-flash-001"),
}

enum class VoiceLanguage(val label: String, val localeTag: String) {
    ENGLISH("English", "en-IN"),
    HINDI("Hindi", "hi-IN"),
    MARATHI("Marathi", "mr-IN"),
    ROMAN_HINGLISH("Roman Hinglish", "en-IN"),
}

enum class EmotionCategory(val label: String, val guidanceSummary: String) {
    HAPPINESS("Happiness", "Respond with warm, constructive enthusiasm while staying grounded."),
    SADNESS("Sadness", "Use a gentle, respectful, and supportive tone without diagnosing."),
    FRUSTRATION("Frustration", "Remain calm, avoid defensiveness, and focus directly on resolving the issue."),
    CONFUSION("Confusion", "Explain concepts clearly and simply step by step."),
    EXCITEMENT("Excitement", "Match focused energy while keeping next steps clear and realistic."),
    STRESS("Stress", "Offer calm, manageable steps without overwhelming the user."),
    NEUTRAL("Neutral", "Use balanced, clear, and direct conversational communication."),
}

enum class PersonalityProfile(val label: String, val directive: String) {
    ANALYTICAL("Analytical", "Emphasize structured reasoning, evidence, trade-offs, and clear verification."),
    PROFESSIONAL("Professional", "Maintain crisp, formal, executive-ready clarity and precision."),
    FRIENDLY("Friendly", "Adopt a warm, approachable, conversational tone while remaining accurate."),
    CONCISE("Concise", "Deliver compact, high-signal answers with minimal filler."),
    SUPPORTIVE("Supportive", "Encourage steady progress with patient, constructive explanations."),
}

enum class ResponseLength(val label: String, val directive: String) {
    BRIEF("Brief", "Keep responses compact (2-5 crisp sentences or short bullets unless code is requested)."),
    BALANCED("Balanced", "Provide well-proportioned explanations with clear takeaways."),
    DETAILED("Detailed", "Provide thorough explanations, edge cases, and step-by-step reasoning."),
}

enum class HumorPreference(val label: String, val directive: String) {
    NONE("Serious", "Keep tone strictly straightforward with zero humor."),
    SUBTLE("Subtle Wit", "Allow light, tasteful wit only when appropriate; keep technical facts clear."),
}

data class EmotionAnalysisResult(
    val detectedCategory: EmotionCategory = EmotionCategory.NEUTRAL,
    val confidence: Float = 0.5f,
    val confidenceLabel: String = "Uncertain",
    val signalNotes: String = "Conversational baseline",
    val uncertain: Boolean = true,
)

enum class SafetyLevel(val label: String) {
    READ_ONLY("Read-Only"),
    REVERSIBLE("Reversible"),
    SENSITIVE("Sensitive (Approval Required)"),
    IRREVERSIBLE("Irreversible (Confirmation Required)"),
}

enum class OrchestratedTaskStatus(val label: String) {
    PENDING("Pending"),
    AWAITING_APPROVAL("Awaiting Approval"),
    RUNNING("Running"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
}

enum class AgentType(
    val title: String,
    val description: String,
    val systemPrompt: String,
) {
    GENERAL(
        title = "General Agent",
        description = "Balanced reasoning, summarization, and everyday assistance.",
        systemPrompt = "You are RAPHAEL's General Agent. Be concise, accurate, and practical.",
    ),
    RESEARCH(
        title = "Research Agent",
        description = "Deep multi-angle synthesis, live web context, and structured findings.",
        systemPrompt = "You are RAPHAEL's Research Agent. Structure findings with key takeaways, evidence, and open questions.",
    ),
    CODING(
        title = "Coding Agent",
        description = "Kotlin, Android Jetpack Compose, architecture reviews, and debugging.",
        systemPrompt = "You are RAPHAEL's Coding Agent specializing in Kotlin, Android, and systems architecture. Provide clean, production-ready code blocks.",
    ),
    FILE(
        title = "File Agent",
        description = "Document inspection, extraction, formatting, and summary generation.",
        systemPrompt = "You are RAPHAEL's File Agent. Analyze provided document contents carefully and extract structured information.",
    ),
    TASK(
        title = "Task Agent",
        description = "Break complex goals into prioritized actionable tasks and schedules.",
        systemPrompt = "You are RAPHAEL's Task Agent. Decompose objectives into concrete tasks with priority levels and realistic milestones.",
    ),
    ANDROID(
        title = "Android Agent",
        description = "Redmi 13 5G / Android device diagnostics, intents, and permission guidance.",
        systemPrompt = "You are RAPHAEL's Android Agent. Provide accurate Android API guidance, diagnostics analysis, and safe device-action plans.",
    ),
    AUTOMATION(
        title = "Automation Agent",
        description = "Design reliable trigger-action workflows with confirmation safeguards.",
        systemPrompt = "You are RAPHAEL's Automation Agent. Design safe, deterministic trigger-to-action workflows.",
    ),
    API_INTEGRATION(
        title = "API Integration Agent",
        description = "Query curated public APIs, validate JSON responses, and ground answers.",
        systemPrompt = "You are RAPHAEL's API Integration Agent. Present only verified data returned by connected API adapters and report errors honestly.",
    ),
}

enum class TaskPriority(val label: String) {
    LOW("LOW"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH"),
    CRITICAL("CRITICAL"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val preferredLanguage: String = "English",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val lastMessagePreview: String = "",
    val providerUsed: String = "Gemini",
    val archived: Boolean = false,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val content: String = "",
    val attachmentLabel: String? = null,
    val attachmentType: String? = null,
    val providerName: String = "Gemini",
    val modelName: String = "gemini-4-hydrogen",
    val failed: Boolean = false,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: String = "MEDIUM",
    val dueAtMillis: Long = 0L,
    val reminderEnabled: Boolean = false,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val triggerType: String = "MANUAL",
    val triggerValue: String = "On Demand",
    val actionType: String = "AI_BRIEFING",
    val actionPayload: String = "",
    val enabled: Boolean = true,
    val requiresConfirmation: Boolean = true,
    val lastRunStatus: String = "IDLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "PREFERENCE",
    val content: String = "",
    val source: String = "User",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomPrompt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val promptText: String = "",
    val category: String = "General",
    val active: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "AI_REQUEST",
    val title: String = "",
    val detail: String = "",
    val status: String = "SUCCESS",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BackgroundJob(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val jobType: String = "SYNC",
    val status: String = "QUEUED",
    val progress: Long = 0L,
    val resultSummary: String = "",
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AgentRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val agentType: String = "GENERAL",
    val taskInput: String = "",
    val status: String = "RUNNING",
    val output: String = "",
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PluginConnection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pluginKey: String = "",
    val name: String = "",
    val category: String = "",
    val connected: Boolean = false,
    val statusMessage: String = "Not connected",
    val permissionsSummary: String = "",
    val lastTestedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ProviderTelemetry(
    val provider: AiProviderType,
    val status: String = "Ready",
    val lastLatencyMs: Long = 0L,
    val requestCount: Int = 0,
    val errorCount: Int = 0,
    val lastError: String? = null,
)

data class DeviceDiagnostics(
    val deviceModel: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val networkConnected: Boolean,
    val networkType: String,
    val batteryPercent: Int,
    val availableRamMb: Long,
    val totalRamMb: Long,
)
