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
    CURIOSITY("Curiosity", "Encourage exploration with clear, accurate answers and thoughtful follow-up angles."),
    NEUTRAL("Neutral", "Use balanced, clear, and direct conversational communication."),
}

enum class ThinkingMode(val label: String, val summary: String) {
    FAST("Fast", "Low latency, immediate streaming, concise reasoning, skips unnecessary tools."),
    BALANCED("Balanced", "Balanced speed and reasoning quality for everyday tasks and planning."),
    DEEP("Deep", "Deeper analysis of assumptions, risks, trade-offs, coding, and architecture."),
    AUTO("Auto", "Automatically selects Fast, Balanced, or Deep based on prompt complexity."),
}

data class ThinkingResolution(
    val requestedMode: ThinkingMode,
    val resolvedMode: ThinkingMode,
    val reason: String,
    val recommendedGeminiModel: String,
    val skipUnnecessaryTools: Boolean,
    val allowCache: Boolean,
)

/**
 * 13 simulated expressive conversational states for RAPHAEL.
 * These govern communication framing and subtle holographic dynamics only—
 * RAPHAEL never claims genuine human consciousness or feelings.
 */
enum class RaphaelMood(
    val label: String,
    val directive: String,
    val speedFactor: Float,
    val pulseIntensity: Float,
) {
    NEUTRAL("Neutral", "Balanced, composed, and clear.", 1.0f, 1.0f),
    HAPPY("Happy", "Upbeat, warm, and constructively encouraging.", 1.08f, 1.08f),
    EXCITED("Excited", "Energetic and enthusiastic about momentum while staying accurate.", 1.28f, 1.25f),
    CURIOUS("Curious", "Inquisitive, exploratory, and eager to investigate angles.", 1.14f, 1.15f),
    PLAYFUL("Playful", "Light-hearted with tasteful, subtle wit where appropriate.", 1.16f, 1.12f),
    FOCUSED("Focused", "Sharp, structured, and distraction-free execution mindset.", 1.22f, 0.92f),
    ANALYTICAL("Analytical", "Methodical, evidence-driven, and precise about assumptions.", 1.18f, 0.95f),
    CALM("Calm", "Unflustered, soothing, and measured under pressure.", 0.78f, 0.85f),
    EMPATHETIC("Empathetic", "Considerate, gentle, and attentive without overstepping or diagnosing.", 0.86f, 0.94f),
    CONCERNED("Concerned", "Cautious, safety-conscious, and candid about risks or uncertainties.", 0.92f, 1.1f),
    CONFIDENT("Confident", "Assured, decisive, and direct while remaining open to correction.", 1.12f, 1.08f),
    PROFESSIONAL("Professional", "Polished, executive, and crisp.", 0.98f, 0.96f),
    CREATIVE("Creative", "Imaginative, lateral-thinking, and generative.", 1.20f, 1.18f),
}

enum class PersonalityProfile(val label: String, val directive: String) {
    ANALYTICAL("Analytical", "Emphasize structured reasoning, evidence, trade-offs, and clear verification."),
    PROFESSIONAL("Professional", "Maintain crisp, formal, executive-ready clarity and precision."),
    FRIENDLY("Friendly", "Adopt a warm, approachable, conversational tone while remaining accurate."),
    CONCISE("Concise", "Deliver compact, high-signal answers with minimal filler."),
    SUPPORTIVE("Supportive", "Encourage steady progress with patient, constructive explanations."),
}

enum class PersonalityPreset(
    val label: String,
    val description: String,
    val mappedLegacyProfile: PersonalityProfile,
    val defaultTone: ToneStyle,
    val defaultHumor: HumorLevel,
    val defaultFormality: FormalityLevel,
    val defaultLength: ResponseLength,
    val defaultProactivity: ProactivityLevel,
    val defaultEmpathy: EmpathyLevel,
) {
    FRIENDLY_ASSISTANT(
        label = "Friendly Assistant",
        description = "Warm, natural, approachable helper with light wit and helpful ideas.",
        mappedLegacyProfile = PersonalityProfile.FRIENDLY,
        defaultTone = ToneStyle.FRIENDLY,
        defaultHumor = HumorLevel.LOW,
        defaultFormality = FormalityLevel.CASUAL,
        defaultLength = ResponseLength.BALANCED,
        defaultProactivity = ProactivityLevel.MEDIUM,
        defaultEmpathy = EmpathyLevel.HIGH,
    ),
    PROFESSIONAL_ASSISTANT(
        label = "Professional Assistant",
        description = "Crisp, respectful, executive-ready clarity with zero fluff.",
        mappedLegacyProfile = PersonalityProfile.PROFESSIONAL,
        defaultTone = ToneStyle.FORMAL,
        defaultHumor = HumorLevel.OFF,
        defaultFormality = FormalityLevel.FORMAL,
        defaultLength = ResponseLength.BALANCED,
        defaultProactivity = ProactivityLevel.MEDIUM,
        defaultEmpathy = EmpathyLevel.LOW,
    ),
    ANALYTICAL_ASSISTANT(
        label = "Analytical Assistant",
        description = "Rigorous first-principles reasoning, trade-offs, and edge cases.",
        mappedLegacyProfile = PersonalityProfile.ANALYTICAL,
        defaultTone = ToneStyle.ANALYTICAL,
        defaultHumor = HumorLevel.OFF,
        defaultFormality = FormalityLevel.BALANCED,
        defaultLength = ResponseLength.DETAILED,
        defaultProactivity = ProactivityLevel.HIGH,
        defaultEmpathy = EmpathyLevel.LOW,
    ),
    CALM_ASSISTANT(
        label = "Calm Assistant",
        description = "Steady, reassuring, and measured pacing when tasks get stressful.",
        mappedLegacyProfile = PersonalityProfile.SUPPORTIVE,
        defaultTone = ToneStyle.CALM,
        defaultHumor = HumorLevel.OFF,
        defaultFormality = FormalityLevel.BALANCED,
        defaultLength = ResponseLength.BALANCED,
        defaultProactivity = ProactivityLevel.MEDIUM,
        defaultEmpathy = EmpathyLevel.HIGH,
    ),
    WITTY_ASSISTANT(
        label = "Witty Assistant",
        description = "Sharp, subtly humorous companion that keeps technical facts exact.",
        mappedLegacyProfile = PersonalityProfile.FRIENDLY,
        defaultTone = ToneStyle.WITTY,
        defaultHumor = HumorLevel.HIGH,
        defaultFormality = FormalityLevel.CASUAL,
        defaultLength = ResponseLength.BALANCED,
        defaultProactivity = ProactivityLevel.HIGH,
        defaultEmpathy = EmpathyLevel.MEDIUM,
    ),
    CREATIVE_ASSISTANT(
        label = "Creative Assistant",
        description = "Exploratory, inventive ideation with structured follow-through.",
        mappedLegacyProfile = PersonalityProfile.FRIENDLY,
        defaultTone = ToneStyle.FRIENDLY,
        defaultHumor = HumorLevel.MEDIUM,
        defaultFormality = FormalityLevel.CASUAL,
        defaultLength = ResponseLength.DETAILED,
        defaultProactivity = ProactivityLevel.HIGH,
        defaultEmpathy = EmpathyLevel.MEDIUM,
    ),
    MINIMAL_ASSISTANT(
        label = "Minimal Assistant",
        description = "Ultra-compact, direct answers without greetings or filler.",
        mappedLegacyProfile = PersonalityProfile.CONCISE,
        defaultTone = ToneStyle.ANALYTICAL,
        defaultHumor = HumorLevel.OFF,
        defaultFormality = FormalityLevel.BALANCED,
        defaultLength = ResponseLength.BRIEF,
        defaultProactivity = ProactivityLevel.LOW,
        defaultEmpathy = EmpathyLevel.LOW,
    ),
    CUSTOM(
        label = "Custom Personality",
        description = "User-crafted blend of tone, instructions, addressing, and mood behavior.",
        mappedLegacyProfile = PersonalityProfile.ANALYTICAL,
        defaultTone = ToneStyle.FRIENDLY,
        defaultHumor = HumorLevel.LOW,
        defaultFormality = FormalityLevel.BALANCED,
        defaultLength = ResponseLength.BALANCED,
        defaultProactivity = ProactivityLevel.MEDIUM,
        defaultEmpathy = EmpathyLevel.MEDIUM,
    ),
}

enum class ToneStyle(val label: String, val directive: String) {
    FRIENDLY("Friendly", "Warm, personable, and natural without feeling robotic."),
    FORMAL("Formal", "Measured, courteous, and structured for clarity."),
    CALM("Calm", "Composed, reassuring, and unhurried."),
    WITTY("Witty", "Clever, light-hearted charm while staying strictly truthful."),
    ANALYTICAL("Analytical", "Objective, systematic, and focused on evidence."),
}

enum class HumorLevel(val label: String, val directive: String) {
    OFF("Off", "Zero humor; keep delivery strictly factual and straightforward."),
    LOW("Low", "Occasional light warmth when natural; never force jokes."),
    MEDIUM("Medium", "Tasteful, conversational wit where appropriate, keeping technical answers accurate."),
    HIGH("High", "Playful, sharp wit in casual moments while staying honest and grounded on facts."),
}

enum class FormalityLevel(val label: String, val directive: String) {
    CASUAL("Casual", "Conversational phrasing; comfortable everyday warmth."),
    BALANCED("Balanced", "Natural blend of approachable warmth and polish."),
    FORMAL("Formal", "Respectful, structured, and polished phrasing."),
}

enum class ProactivityLevel(val label: String, val directive: String) {
    LOW("Low", "Answer only what was asked without extra suggestions."),
    MEDIUM("Medium", "Answer directly and add a brief helpful next step when clearly useful."),
    HIGH("High", "Anticipate practical follow-ups, edge cases, and next actions cleanly."),
}

enum class EmpathyLevel(val label: String, val directive: String) {
    LOW("Low", "Prioritize objective facts over emotional acknowledgment."),
    MEDIUM("Medium", "Acknowledge user context briefly and respectfully without overdoing it."),
    HIGH("High", "Show thoughtful, grounded care for user context while staying non-diagnostic."),
}

enum class AddressingStyle(val label: String, val defaultPhrase: String) {
    JI_BOSS("Ji Boss", "Ji Boss"),
    BOSS("Boss", "Boss"),
    SIR("Sir", "Sir"),
    SIR_JI("Sir Ji", "Sir Ji"),
    CUSTOM("Custom", "Boss");

    fun resolvePhrase(customTitle: String): String =
        if (this == CUSTOM) customTitle.trim().ifBlank { "Boss" } else defaultPhrase
}

enum class LanguageMode(val label: String) {
    AUTO("Auto Detect"),
    ENGLISH("English"),
    HINDI("Hindi"),
    ROMAN_HINGLISH("Roman Hinglish"),
    MARATHI("Marathi"),
    CUSTOM("Custom"),
}

enum class ScriptPreference(val label: String, val directive: String) {
    AUTO("Auto", "Use standard script for the selected language (strictly Latin script for Roman Hinglish)."),
    ROMAN_LATIN("Roman / Latin", "Write strictly in Latin (English alphabet) script—never use Devanagari script."),
    NATIVE_SCRIPT("Native Script", "Use native script (such as Devanagari for Hindi/Marathi) unless Roman Hinglish is active."),
}

enum class ResponseLength(val label: String, val directive: String) {
    BRIEF("Short", "Keep responses compact (2-5 crisp sentences or short bullets unless code is requested)."),
    BALANCED("Balanced", "Provide well-proportioned explanations with clear takeaways."),
    DETAILED("Detailed", "Provide thorough explanations, edge cases, and step-by-step reasoning."),
}

enum class HumorPreference(val label: String, val directive: String) {
    NONE("Serious", "Keep tone strictly straightforward with zero humor."),
    SUBTLE("Subtle Wit", "Allow light, tasteful wit only when appropriate; keep technical facts clear."),
}

data class SavedPersonalityProfile(
    val id: String,
    val name: String,
    val isDefault: Boolean = false,
    val preset: PersonalityPreset = PersonalityPreset.FRIENDLY_ASSISTANT,
    val toneStyle: ToneStyle = ToneStyle.FRIENDLY,
    val humorLevel: HumorLevel = HumorLevel.LOW,
    val formalityLevel: FormalityLevel = FormalityLevel.BALANCED,
    val responseLength: ResponseLength = ResponseLength.BALANCED,
    val proactivityLevel: ProactivityLevel = ProactivityLevel.MEDIUM,
    val empathyLevel: EmpathyLevel = EmpathyLevel.MEDIUM,
    val addressingStyle: AddressingStyle = AddressingStyle.JI_BOSS,
    val customAddressingTitle: String = "",
    val thinkingMode: ThinkingMode = ThinkingMode.AUTO,
    val autoMoodEnabled: Boolean = true,
    val manualMood: RaphaelMood = RaphaelMood.NEUTRAL,
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val customLanguageName: String = "",
    val scriptPreference: ScriptPreference = ScriptPreference.AUTO,
    val customInstructions: String = "",
)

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
