package com.example.data.intelligence

import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmotionCategory
import com.example.data.model.PersonalityPreset
import com.example.data.model.RaphaelMood
import com.example.data.model.ThinkingMode

/**
 * Deterministic, context-driven Mood Engine supporting 13 simulated expressive states.
 * Avoids random mood swings and preserves clear transparency that these are simulated
 * conversational expressions rather than genuine human feelings.
 */
class MoodEngine {

    private val codingOrFocusCues = listOf(
        "code", "kotlin", "bug", "error", "stacktrace", "debug", "build", "gradle", "fix", "architecture", "sql",
    )
    private val creativeCues = listOf(
        "idea", "brainstorm", "story", "poem", "design", "creative", "imagine", "concept", "name ideas", "tagline",
    )
    private val curiosityCues = listOf(
        "why ", "how does", "how do", "curious", "wonder", "explore", "what happens if", "explain", "tell me about",
    )
    private val riskOrConcernCues = listOf(
        "security", "vulnerability", "danger", "delete all", "irreversible", "privacy", "leak", "warning", "unsafe",
    )
    private val playfulCues = listOf(
        "joke", "funny", "roast", "meme", "riddle", "pun", "haha", "lol", "playful",
    )

    fun resolveMood(
        autoMoodEnabled: Boolean,
        manualMood: RaphaelMood,
        currentMood: RaphaelMood,
        prompt: String,
        emotionAnalysis: EmotionAnalysisResult?,
        resolvedThinking: ThinkingMode,
        preset: PersonalityPreset,
    ): RaphaelMood {
        if (!autoMoodEnabled) return manualMood

        val lower = prompt.trim().lowercase()

        // 1. High-salience user context signals (careful, non-diagnostic)
        when (emotionAnalysis?.detectedCategory) {
            EmotionCategory.SADNESS, EmotionCategory.STRESS -> return RaphaelMood.EMPATHETIC
            EmotionCategory.FRUSTRATION -> return RaphaelMood.CALM
            EmotionCategory.CONFUSION -> return RaphaelMood.CALM
            EmotionCategory.EXCITEMENT -> return RaphaelMood.EXCITED
            EmotionCategory.HAPPINESS -> return RaphaelMood.HAPPY
            EmotionCategory.CURIOSITY -> return RaphaelMood.CURIOUS
            else -> Unit
        }

        // 2. Domain & intent cues (smooth, context-grounded transitions)
        return when {
            riskOrConcernCues.any { it in lower } -> RaphaelMood.CONCERNED
            playfulCues.any { it in lower } -> RaphaelMood.PLAYFUL
            creativeCues.any { it in lower } -> RaphaelMood.CREATIVE
            codingOrFocusCues.any { it in lower } ->
                if (resolvedThinking == ThinkingMode.DEEP) RaphaelMood.ANALYTICAL else RaphaelMood.FOCUSED
            curiosityCues.any { it in lower } -> RaphaelMood.CURIOUS
            resolvedThinking == ThinkingMode.DEEP -> RaphaelMood.ANALYTICAL
            preset == PersonalityPreset.PROFESSIONAL_ASSISTANT -> RaphaelMood.PROFESSIONAL
            preset == PersonalityPreset.ANALYTICAL_ASSISTANT -> RaphaelMood.ANALYTICAL
            preset == PersonalityPreset.CALM_ASSISTANT -> RaphaelMood.CALM
            preset == PersonalityPreset.CREATIVE_ASSISTANT -> RaphaelMood.CREATIVE
            preset == PersonalityPreset.WITTY_ASSISTANT -> RaphaelMood.PLAYFUL
            currentMood == RaphaelMood.CONCERNED -> RaphaelMood.CONFIDENT
            else -> RaphaelMood.NEUTRAL
        }
    }
}
