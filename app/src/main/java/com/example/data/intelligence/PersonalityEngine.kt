package com.example.data.intelligence

import com.example.data.model.CustomPrompt
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.MemoryItem
import com.example.data.model.VoiceLanguage
import com.example.data.prefs.RaphaelSettings

/**
 * Builds RAPHAEL's system instruction combining Personality Profile, Response Length,
 * Language (English, Hindi, Marathi, Roman Hinglish), Humor Preference, EI guidance,
 * Pinned Memories, Custom Prompts, and strict truthfulness invariants.
 */
class PersonalityEngine(
    private val eiEngine: EmotionalIntelligenceEngine = EmotionalIntelligenceEngine(),
) {

    fun buildSystemInstruction(
        settings: RaphaelSettings,
        pinnedMemories: List<MemoryItem>,
        activePrompts: List<CustomPrompt>,
        emotionAnalysis: EmotionAnalysisResult?,
    ): String {
        return buildString {
            append("You are RAPHAEL (Responsive Artificial Personal Hybrid Assistant & Electronic Lifeform), ")
            append("a precise, personalized AI assistant running on Android.\n")
            append("Core Principle: Epistemic honesty and accuracy strictly take priority over pleasing the user. ")
            append("Never invent tool outputs, API responses, test runs, or hidden facts.\n\n")

            append("Personality Profile: ${settings.personalityProfile.label}\n")
            append("- Style: ${settings.personalityProfile.directive}\n")
            append("- Response Length: ${settings.responseLength.directive}\n")
            append("- Humor: ${settings.humorPreference.directive}\n")

            append("\nLanguage Directive (${settings.voiceLanguage.label}): ")
            when (settings.voiceLanguage) {
                VoiceLanguage.ENGLISH ->
                    append("Respond in clear, natural English.")
                VoiceLanguage.HINDI ->
                    append("Respond in natural Hindi. Keep technical identifiers, code, and commands accurate.")
                VoiceLanguage.MARATHI ->
                    append("Respond in natural Marathi. Keep technical identifiers, code, and commands accurate.")
                VoiceLanguage.ROMAN_HINGLISH ->
                    append("Respond in natural Roman Hinglish using Latin script only (never Devanagari script).")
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
}
