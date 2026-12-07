package com.example.data.intelligence

import com.example.data.model.ChatMessage
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmotionCategory

/**
 * Modular Emotional Intelligence (EI) analyzer.
 * Interprets conversational, lexical, and optional voice-activity cues while
 * maintaining strict non-diagnostic, non-manipulative, uncertainty-aware framing.
 */
class EmotionalIntelligenceEngine {

    private val happinessCues = listOf(
        "awesome", "great", "amazing", "happy", "glad", "love it", "worked",
        "thank you", "thanks", "shukriya", "dhanyawad", "mast", "khush", "chan", "bhaari",
    )
    private val sadnessCues = listOf(
        "sad", "down", "upset", "disappointed", "lonely", "heartbroken", "hurt",
        "dukhi", "udaas", "bura lag", "miss", "lost hope",
    )
    private val frustrationCues = listOf(
        "frustrated", "annoyed", "broken", "keeps failing", "why doesn't", "useless",
        "stuck", "still not working", "error again", "bakwas", "pareshan", "kashala",
    )
    private val confusionCues = listOf(
        "confused", "don't understand", "unclear", "what does that mean", "how does",
        "samajh nahi", "kalat nahi", "explain", "lost", "??",
    )
    private val excitementCues = listOf(
        "excited", "can't wait", "incredible", "let's go", "wow", "breakthrough",
        "finally!", "zabardast", "ekdum", "yay",
    )
    private val stressCues = listOf(
        "stressed", "overwhelmed", "deadline", "urgent", "panic", "too much",
        "anxious", "exhausted", "burnout", "tension", "ghabra", "thak",
    )
    private val curiosityCues = listOf(
        "curious", "wonder", "how does", "why does", "tell me more", "explore",
        "fascinating", "interesting", "what if", "kaise kaam karta", "kasa kaam karta",
    )

    fun analyzeMessage(
        message: String,
        recentHistory: List<ChatMessage> = emptyList(),
        voiceAmplitude: Float = 0f,
        explicitMoodCheckIn: String? = null,
    ): EmotionAnalysisResult {
        val text = message.trim().lowercase()
        if (text.isEmpty()) {
            return EmotionAnalysisResult(
                detectedCategory = EmotionCategory.NEUTRAL,
                confidence = 0.5f,
                confidenceLabel = "Uncertain",
                signalNotes = "Empty input baseline",
                uncertain = true,
            )
        }

        val scores = mutableMapOf<EmotionCategory, Float>().withDefault { 0f }

        fun addCueScore(category: EmotionCategory, cues: List<String>, weight: Float = 1.0f) {
            cues.forEach { cue ->
                if (text.contains(cue)) {
                    scores[category] = scores.getValue(category) + weight
                }
            }
        }

        addCueScore(EmotionCategory.FRUSTRATION, frustrationCues, 1.3f)
        addCueScore(EmotionCategory.STRESS, stressCues, 1.25f)
        addCueScore(EmotionCategory.CONFUSION, confusionCues, 1.15f)
        addCueScore(EmotionCategory.SADNESS, sadnessCues, 1.2f)
        addCueScore(EmotionCategory.EXCITEMENT, excitementCues, 1.15f)
        addCueScore(EmotionCategory.CURIOSITY, curiosityCues, 1.1f)
        addCueScore(EmotionCategory.HAPPINESS, happinessCues, 1.0f)

        // Punctuation & intensity cues
        val exclamations = message.count { it == '!' }
        val questionMarks = message.count { it == '?' }
        val uppercaseRatio = message.count { it.isUpperCase() }.toFloat() / message.length.coerceAtLeast(1)

        if (questionMarks >= 2) {
            scores[EmotionCategory.CONFUSION] = scores.getValue(EmotionCategory.CONFUSION) + 0.7f
        }
        if (exclamations >= 2 && scores.getValue(EmotionCategory.FRUSTRATION) > 0f) {
            scores[EmotionCategory.FRUSTRATION] = scores.getValue(EmotionCategory.FRUSTRATION) + 0.5f
        } else if (exclamations >= 2 && scores.getValue(EmotionCategory.SADNESS) == 0f) {
            scores[EmotionCategory.EXCITEMENT] = scores.getValue(EmotionCategory.EXCITEMENT) + 0.6f
        }
        if (uppercaseRatio > 0.55f && message.length > 8) {
            scores[EmotionCategory.FRUSTRATION] = scores.getValue(EmotionCategory.FRUSTRATION) + 0.6f
        }

        // Optional voice activity cue (high sustained energy hints excitement/stress, never certain)
        if (voiceAmplitude > 0.75f) {
            scores[EmotionCategory.EXCITEMENT] = scores.getValue(EmotionCategory.EXCITEMENT) + 0.3f
        }

        // Conversational context continuity from last 2 user turns
        val prevUserText = recentHistory
            .filter { it.role == "user" }
            .takeLast(2)
            .joinToString(" ") { it.content.lowercase() }
        if (prevUserText.isNotBlank() && scores.values.none { it > 0f }) {
            if (frustrationCues.any { prevUserText.contains(it) }) {
                scores[EmotionCategory.FRUSTRATION] = 0.55f
            } else if (stressCues.any { prevUserText.contains(it) }) {
                scores[EmotionCategory.STRESS] = 0.55f
            }
        }

        // Explicit user mood check-in signal (gentle nudge when text is ambiguous)
        if (!explicitMoodCheckIn.isNullOrBlank() && !explicitMoodCheckIn.equals("Neutral", ignoreCase = true)) {
            val checkInCat = EmotionCategory.entries.firstOrNull {
                it.label.equals(explicitMoodCheckIn, ignoreCase = true)
            }
            if (checkInCat != null && scores.values.maxOrNull().let { it == null || it < 1.0f }) {
                scores[checkInCat] = scores.getValue(checkInCat) + 0.8f
            }
        }

        val topEntry = scores.maxByOrNull { it.value }
        if (topEntry == null || topEntry.value < 0.5f) {
            return EmotionAnalysisResult(
                detectedCategory = EmotionCategory.NEUTRAL,
                confidence = 0.55f,
                confidenceLabel = "Baseline",
                signalNotes = "No strong affective cue detected; neutral tone applied",
                uncertain = true,
            )
        }

        val confidence = (0.42f + (topEntry.value * 0.16f)).coerceIn(0.45f, 0.85f)
        val confLabel = when {
            confidence >= 0.72f -> "Possible strong cue"
            confidence >= 0.58f -> "Moderate cue"
            else -> "Low / uncertain cue"
        }

        return EmotionAnalysisResult(
            detectedCategory = topEntry.key,
            confidence = confidence,
            confidenceLabel = confLabel,
            signalNotes = "Linguistic/context cue aligns with ${topEntry.key.label.lowercase()} (${confLabel.lowercase()})",
            uncertain = confidence < 0.8f,
        )
    }

    fun buildPromptDirective(
        enabled: Boolean,
        analysis: EmotionAnalysisResult,
    ): String {
        if (!enabled) return ""
        return buildString {
            append("\n\nEmotional Intelligence Guidance (Non-Diagnostic):")
            append("\n- Conversational signal suggests possible '${analysis.detectedCategory.label}' (${analysis.confidenceLabel}).")
            append("\n- Communication adaptation: ${analysis.detectedCategory.guidanceSummary}")
            append("\n- Guardrails: Never claim certainty about the user's internal feelings, never diagnose medical or psychological conditions, never pretend RAPHAEL experiences human emotions, and never encourage emotional dependence.")
        }
    }
}
