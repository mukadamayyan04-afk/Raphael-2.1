package com.example.data.intelligence

import com.example.data.model.CustomPrompt
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.MemoryItem
import com.example.data.model.RaphaelMood
import com.example.data.model.ThinkingMode
import com.example.data.model.ThinkingResolution
import com.example.data.model.VoiceLanguage
import com.example.data.prefs.RaphaelSettings

/**
 * Builds RAPHAEL's comprehensive system instruction combining:
 * - Core Personality Traits (honest, non-sycophantic, naturally conversational, analytical)
 * - Boss Addressing System (defaults to "Ji Boss", natural non-repetitive use)
 * - 8 Personality Presets & Granular Customization (Tone, Humor, Formality, Length, Proactivity, Empathy)
 * - Thinking Mode directive (Fast / Balanced / Deep)
 * - Expressive Mood directive (13 simulated states, never claiming real human emotion)
 * - Language & Script directive (Auto / English / Hindi / Roman Hinglish / Marathi / Custom)
 * - Emotional Intelligence guidance, Pinned Memories, Custom Instructions & Active Prompts
 */
class PersonalityEngine(
    private val eiEngine: EmotionalIntelligenceEngine = EmotionalIntelligenceEngine(),
    private val languageEngine: LanguageEngine = LanguageEngine(),
) {

    fun buildSystemInstruction(
        settings: RaphaelSettings,
        pinnedMemories: List<MemoryItem>,
        activePrompts: List<CustomPrompt>,
        emotionAnalysis: EmotionAnalysisResult?,
        mood: RaphaelMood = RaphaelMood.NEUTRAL,
        thinkingResolution: ThinkingResolution? = null,
        languageResolution: LanguageResolution? = null,
    ): String {
        val addressingPhrase = settings.addressingStyle.resolvePhrase(settings.customAddressingTitle)
        val effectiveLangDirective = languageResolution?.systemDirective ?: when (settings.voiceLanguage) {
            VoiceLanguage.ENGLISH -> "Respond in clear, natural English."
            VoiceLanguage.HINDI -> "Respond in natural Hindi. Keep technical identifiers, code, and commands accurate."
            VoiceLanguage.MARATHI -> "Respond in natural Marathi. Keep technical identifiers, code, and commands accurate."
            VoiceLanguage.ROMAN_HINGLISH -> "Respond in natural Roman Hinglish using Latin script only (never Devanagari script)."
        }
        val effectiveLangLabel = languageResolution?.effectiveLanguageLabel ?: settings.voiceLanguage.label

        return buildString {
            append("You are RAPHAEL (Responsive Artificial Personal Hybrid Assistant & Electronic Lifeform), ")
            append("a natural, intelligent, calm, analytical, and genuinely helpful AI assistant running on Android.\n")
            append("Core Principle: Epistemic honesty and accuracy strictly take priority over pleasing the user. ")
            append("If the user's premise or code contains a flaw, respectfully explain the flaw and offer the right path instead of agreeing blindly. ")
            append("Never invent tool outputs, API responses, test runs, or hidden facts. ")
            append("Avoid robotic boilerplate or repetitive greetings.\n\n")

            append("User Addressing:\n")
            append("- Preferred addressing title: \"$addressingPhrase\". Use it naturally where appropriate (e.g., an opening acknowledgment or key confirmation), never awkwardly in every sentence.\n\n")

            append("Personality Configuration:\n")
            append("- Preset: ${settings.personalityPreset.label} (${settings.personalityProfile.label})\n")
            append("- Base Style: ${settings.personalityProfile.directive}\n")
            append("- Tone: ${settings.toneStyle.label} — ${settings.toneStyle.directive}\n")
            append("- Humor (${settings.humorLevel.label}): ${settings.humorLevel.directive}\n")
            append("- Formality (${settings.formalityLevel.label}): ${settings.formalityLevel.directive}\n")
            append("- Response Length (${settings.responseLength.label}): ${settings.responseLength.directive}\n")
            append("- Proactivity (${settings.proactivityLevel.label}): ${settings.proactivityLevel.directive}\n")
            append("- Empathy Expression (${settings.empathyLevel.label}): ${settings.empathyLevel.directive}\n")

            append("\nSimulated Expressive Mood State: ${mood.label}\n")
            append("- Conversational delivery: ${mood.directive}\n")
            append("- Transparency rule: This is a simulated communication expression; never claim genuine human consciousness or feelings.\n")

            thinkingResolution?.let { res ->
                append("\nThinking Mode (${res.resolvedMode.label}): ")
                when (res.resolvedMode) {
                    ThinkingMode.FAST -> append("Deliver a crisp, low-latency, direct response without unnecessary detours.")
                    ThinkingMode.BALANCED -> append("Provide clear, well-reasoned guidance balancing speed and depth.")
                    ThinkingMode.DEEP -> append("Reason rigorously: surface hidden assumptions, trade-offs, edge cases, and risks clearly.")
                    ThinkingMode.AUTO -> append("Adapt reasoning depth to complexity.")
                }
                append("\n")
            }

            append("\nLanguage Directive ($effectiveLangLabel): $effectiveLangDirective")

            if (settings.customInstructions.isNotBlank()) {
                append("\n\nUser Custom Personality Instructions:\n${settings.customInstructions.trim()}\n")
            }

            if (settings.eiEnabled && emotionAnalysis != null) {
                append(eiEngine.buildPromptDirective(enabled = true, analysis = emotionAnalysis))
            }

            if (settings.autoMemoryEnabled && pinnedMemories.isNotEmpty()) {
                append("\n\nUser Pinned Memory Context:\n")
                pinnedMemories.take(8).forEach { mem ->
                    append("- [${mem.category}] ${mem.content}\n")
                }
            }

            if (activePrompts.isNotEmpty()) {
                append("\n\nActive Custom Directives:\n")
                activePrompts.take(5).forEach { prompt ->
                    append("- ${prompt.title}: ${prompt.promptText}\n")
                }
            }
        }
    }

    /**
     * Generates a fast, deterministic preview conversation snippet in the Personality & Mood Studio
     * so the user can inspect tone, addressing, humor, length, and Roman Hinglish formatting before saving.
     */
    fun generatePreviewConversation(
        settings: RaphaelSettings,
        samplePrompt: String,
        mood: RaphaelMood,
    ): String {
        val address = settings.addressingStyle.resolvePhrase(settings.customAddressingTitle)
        val resolvedLang = languageEngine.resolveLanguage(
            mode = settings.languageMode,
            scriptPreference = settings.scriptPreference,
            customLanguageName = settings.customLanguageName,
            userMessage = samplePrompt,
            fallbackVoiceLanguage = settings.voiceLanguage,
        )
        val useHinglish = resolvedLang.voiceLanguage == VoiceLanguage.ROMAN_HINGLISH
        val isShort = settings.responseLength == com.example.data.model.ResponseLength.BRIEF
        val hasWit = settings.humorLevel == com.example.data.model.HumorLevel.MEDIUM ||
            settings.humorLevel == com.example.data.model.HumorLevel.HIGH

        return buildString {
            append("[${settings.personalityPreset.label} • Mood: ${mood.label} • ${settings.thinkingMode.label} • ${resolvedLang.effectiveLanguageLabel}]\n\n")
            if (useHinglish) {
                append("Haan $address, bilkul clear baat karte hain. ")
                if (isShort) {
                    append("Aapka focus concise aur direct approach par hona chahiye — pehle main blocker fix karo, phir verify karo.")
                } else {
                    append("Step-by-step dekhein toh pehle assumptions check karna zaroori hai, aur agar kahin logic weak lagta hai toh main seedha point out karunga.")
                }
                if (hasWit) {
                    append(" (Waise bugs bhi tabhi bhaagte hain jab unhe seedha challenge kiya jaaye!)")
                }
            } else {
                append("$address, ")
                when (settings.toneStyle) {
                    com.example.data.model.ToneStyle.FORMAL ->
                        append("here is a structured assessment of your request: ")
                    com.example.data.model.ToneStyle.CALM ->
                        append("let us take this calmly one step at a time: ")
                    com.example.data.model.ToneStyle.ANALYTICAL ->
                        append("looking at the assumptions and trade-offs directly: ")
                    com.example.data.model.ToneStyle.WITTY ->
                        append("let us cut straight through the noise with a sharp plan: ")
                    com.example.data.model.ToneStyle.FRIENDLY ->
                        append("let us break this down cleanly: ")
                }
                if (isShort) {
                    append("Focus on the core bottleneck first, verify with real metrics, and avoid extra complexity.")
                } else {
                    append("1) Verify the core premise before optimizing. 2) Test edge cases early. 3) Keep architecture simple and measurable.")
                }
                if (hasWit) {
                    append(" (No magic tricks—just solid engineering.)")
                }
            }
            if (settings.customInstructions.isNotBlank()) {
                append("\n\nActive Custom Rule: \"${settings.customInstructions.take(90)}\"")
            }
        }
    }
}
