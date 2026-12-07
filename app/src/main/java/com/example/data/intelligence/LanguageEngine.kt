package com.example.data.intelligence

import com.example.data.model.LanguageMode
import com.example.data.model.ScriptPreference
import com.example.data.model.VoiceLanguage

data class LanguageResolution(
    val effectiveLanguageLabel: String,
    val voiceLanguage: VoiceLanguage,
    val scriptPreference: ScriptPreference,
    val systemDirective: String,
    val detectedAutomatically: Boolean,
)

/**
 * Handles automatic language detection, explicit language overrides (English, Hindi,
 * Roman Hinglish, Marathi, or Custom), mid-conversation switching, and Latin vs Native
 * script enforcement (strictly preventing Devanagari when Roman Hinglish is active).
 */
class LanguageEngine {

    private val devanagariRegex = Regex("[\\u0900-\\u097F]")
    private val marathiMarkers = listOf(
        "आहे", "आहेत", "नाही", "माझं", "माझे", "तुम्ही", "करा", "कसं", "काय", "मला", "आणि",
        "aahe", "aahet", "kay", "mala", "kasa", "kashi", "tumhi", "mazha", "krpaya", "aani", "naahi",
    )
    private val hinglishMarkers = listOf(
        "hai", "hain", "kya", "kaise", "kaisa", "karo", "karna", "mujhe", "aap", "mera", "meri",
        "bhai", "boss", "samjhao", "batao", "theek", "acha", "accha", "nahi", "haan", "shukriya",
        "kyunki", "lekin", "matlab", "yaar", "zaroor",
    )

    fun resolveLanguage(
        mode: LanguageMode,
        scriptPreference: ScriptPreference,
        customLanguageName: String,
        userMessage: String,
        fallbackVoiceLanguage: VoiceLanguage = VoiceLanguage.ENGLISH,
    ): LanguageResolution {
        val text = userMessage.trim()
        val lower = text.lowercase()
        val hasDevanagari = devanagariRegex.containsMatchIn(text)

        return when (mode) {
            LanguageMode.AUTO -> {
                val words = lower.split(Regex("[^a-z]+")).filter { it.isNotBlank() }.toSet()
                when {
                    hasDevanagari && marathiMarkers.any { it in text || it in words } -> LanguageResolution(
                        effectiveLanguageLabel = "Marathi (Auto)",
                        voiceLanguage = VoiceLanguage.MARATHI,
                        scriptPreference = scriptPreference,
                        systemDirective = buildDirective("Marathi", VoiceLanguage.MARATHI, scriptPreference),
                        detectedAutomatically = true,
                    )
                    hasDevanagari -> LanguageResolution(
                        effectiveLanguageLabel = "Hindi (Auto)",
                        voiceLanguage = VoiceLanguage.HINDI,
                        scriptPreference = scriptPreference,
                        systemDirective = buildDirective("Hindi", VoiceLanguage.HINDI, scriptPreference),
                        detectedAutomatically = true,
                    )
                    marathiMarkers.count { it in words } >= 2 -> LanguageResolution(
                        effectiveLanguageLabel = "Marathi (Roman / Auto)",
                        voiceLanguage = VoiceLanguage.MARATHI,
                        scriptPreference = ScriptPreference.ROMAN_LATIN,
                        systemDirective = buildDirective("Marathi", VoiceLanguage.MARATHI, ScriptPreference.ROMAN_LATIN),
                        detectedAutomatically = true,
                    )
                    hinglishMarkers.count { it in words } >= 2 ||
                        (hinglishMarkers.any { it in words } && words.size <= 8) -> LanguageResolution(
                        effectiveLanguageLabel = "Roman Hinglish (Auto)",
                        voiceLanguage = VoiceLanguage.ROMAN_HINGLISH,
                        scriptPreference = ScriptPreference.ROMAN_LATIN,
                        systemDirective = buildDirective("Roman Hinglish", VoiceLanguage.ROMAN_HINGLISH, ScriptPreference.ROMAN_LATIN),
                        detectedAutomatically = true,
                    )
                    else -> LanguageResolution(
                        effectiveLanguageLabel = if (fallbackVoiceLanguage == VoiceLanguage.ROMAN_HINGLISH) {
                            "Roman Hinglish"
                        } else "English (Auto)",
                        voiceLanguage = fallbackVoiceLanguage,
                        scriptPreference = scriptPreference,
                        systemDirective = buildDirective(
                            if (fallbackVoiceLanguage == VoiceLanguage.ROMAN_HINGLISH) "Roman Hinglish" else "English",
                            fallbackVoiceLanguage,
                            scriptPreference,
                        ),
                        detectedAutomatically = true,
                    )
                }
            }
            LanguageMode.ENGLISH -> LanguageResolution(
                effectiveLanguageLabel = "English",
                voiceLanguage = VoiceLanguage.ENGLISH,
                scriptPreference = scriptPreference,
                systemDirective = buildDirective("English", VoiceLanguage.ENGLISH, scriptPreference),
                detectedAutomatically = false,
            )
            LanguageMode.HINDI -> LanguageResolution(
                effectiveLanguageLabel = "Hindi",
                voiceLanguage = VoiceLanguage.HINDI,
                scriptPreference = scriptPreference,
                systemDirective = buildDirective("Hindi", VoiceLanguage.HINDI, scriptPreference),
                detectedAutomatically = false,
            )
            LanguageMode.ROMAN_HINGLISH -> LanguageResolution(
                effectiveLanguageLabel = "Roman Hinglish",
                voiceLanguage = VoiceLanguage.ROMAN_HINGLISH,
                scriptPreference = ScriptPreference.ROMAN_LATIN,
                systemDirective = buildDirective("Roman Hinglish", VoiceLanguage.ROMAN_HINGLISH, ScriptPreference.ROMAN_LATIN),
                detectedAutomatically = false,
            )
            LanguageMode.MARATHI -> LanguageResolution(
                effectiveLanguageLabel = "Marathi",
                voiceLanguage = VoiceLanguage.MARATHI,
                scriptPreference = scriptPreference,
                systemDirective = buildDirective("Marathi", VoiceLanguage.MARATHI, scriptPreference),
                detectedAutomatically = false,
            )
            LanguageMode.CUSTOM -> {
                val label = customLanguageName.trim().ifBlank { "English" }
                LanguageResolution(
                    effectiveLanguageLabel = label,
                    voiceLanguage = VoiceLanguage.ENGLISH,
                    scriptPreference = scriptPreference,
                    systemDirective = buildDirective(label, VoiceLanguage.ENGLISH, scriptPreference),
                    detectedAutomatically = false,
                )
            }
        }
    }

    private fun buildDirective(
        languageLabel: String,
        voiceLang: VoiceLanguage,
        script: ScriptPreference,
    ): String {
        val strictRoman = voiceLang == VoiceLanguage.ROMAN_HINGLISH || script == ScriptPreference.ROMAN_LATIN
        return when {
            strictRoman ->
                "Respond in natural $languageLabel using Latin (Roman) script only — never Devanagari script. Keep technical terms, code, and commands accurate."
            voiceLang == VoiceLanguage.HINDI ->
                "Respond in natural Hindi. ${script.directive} Keep technical identifiers, code, and commands accurate."
            voiceLang == VoiceLanguage.MARATHI ->
                "Respond in natural Marathi. ${script.directive} Keep technical identifiers, code, and commands accurate."
            else ->
                "Respond in natural, clear $languageLabel. ${script.directive}"
        }
    }
}
