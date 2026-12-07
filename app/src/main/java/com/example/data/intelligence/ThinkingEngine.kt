package com.example.data.intelligence

import com.example.data.model.ThinkingMode
import com.example.data.model.ThinkingResolution

/**
 * Evaluates prompt complexity and selects the optimal reasoning depth (FAST, BALANCED, DEEP)
 * when AUTO mode is active, or enforces the user's explicit mode selection.
 */
class ThinkingEngine {

    private val trivialGreetings = setOf(
        "hi", "hello", "hey", "hii", "yo", "namaste", "good morning", "good evening",
        "good night", "thanks", "thank you", "shukriya", "ok", "okay", "bye", "how are you",
        "kaisa hai", "kya haal", "ji boss",
    )

    private val deepTriggers = listOf(
        "architecture", "system design", "refactor", "security audit", "trade-off", "tradeoff",
        "compare ", "analyze ", "deep dive", "debug", "stacktrace", "algorithm", "complexity",
        "concurrency", "coroutine", "kubernetes", "distributed", "schema", "database design",
        "research", "strategy", "risk", "evaluate assumptions", "step by step proof", "optimize",
    )

    private val fastTriggers = listOf(
        "quick ", "short ", "tldr", "one line", "one-line", "define ", "meaning of",
        "what time", "convert ", "translate ", "capital of", "who is", "when was",
    )

    fun resolveThinking(
        requestedMode: ThinkingMode,
        prompt: String,
        configuredGeminiModel: String,
        hasAttachment: Boolean = false,
        isMultiCommand: Boolean = false,
    ): ThinkingResolution {
        val clean = prompt.trim()
        val lower = clean.lowercase()

        if (requestedMode != ThinkingMode.AUTO) {
            return buildResolution(
                requested = requestedMode,
                resolved = requestedMode,
                reason = "Explicitly selected ${requestedMode.label} mode",
                configuredGeminiModel = configuredGeminiModel,
                isMultiCommand = isMultiCommand,
            )
        }

        // AUTO complexity classification
        val wordCount = clean.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val hasCodeFence = "```" in clean || "fun " in lower || "class " in lower || "select " in lower
        val isTrivial = lower.trimEnd('!', '.', '?') in trivialGreetings ||
            (wordCount <= 6 && fastTriggers.any { it in lower } && !hasAttachment && !isMultiCommand)

        val needsDeep = hasAttachment ||
            isMultiCommand ||
            hasCodeFence ||
            wordCount >= 45 ||
            deepTriggers.any { it in lower }

        val resolved = when {
            isTrivial -> ThinkingMode.FAST
            needsDeep -> ThinkingMode.DEEP
            wordCount <= 12 && !clean.contains("why", ignoreCase = true) && !clean.contains("how", ignoreCase = true) ->
                ThinkingMode.FAST
            else -> ThinkingMode.BALANCED
        }

        val reason = when (resolved) {
            ThinkingMode.FAST -> "Auto: trivial or concise factual prompt ($wordCount words)"
            ThinkingMode.DEEP -> "Auto: complex reasoning, code, attachment, or multi-step analysis"
            ThinkingMode.BALANCED -> "Auto: standard conversational/planning complexity"
            ThinkingMode.AUTO -> "Auto"
        }

        return buildResolution(
            requested = ThinkingMode.AUTO,
            resolved = resolved,
            reason = reason,
            configuredGeminiModel = configuredGeminiModel,
            isMultiCommand = isMultiCommand,
        )
    }

    private fun buildResolution(
        requested: ThinkingMode,
        resolved: ThinkingMode,
        reason: String,
        configuredGeminiModel: String,
        isMultiCommand: Boolean,
    ): ThinkingResolution {
        val model = when (resolved) {
            ThinkingMode.FAST -> "gemini-3.5-flash-lite"
            ThinkingMode.BALANCED -> configuredGeminiModel.ifBlank { "gemini-4-hydrogen" }
            ThinkingMode.DEEP -> when (configuredGeminiModel) {
                "gemini-4-argon" -> "gemini-4-argon"
                else -> "gemini-4-hydrogen"
            }
            ThinkingMode.AUTO -> configuredGeminiModel.ifBlank { "gemini-4-hydrogen" }
        }
        return ThinkingResolution(
            requestedMode = requested,
            resolvedMode = resolved,
            reason = reason,
            recommendedGeminiModel = model,
            skipUnnecessaryTools = (resolved == ThinkingMode.FAST && !isMultiCommand),
            allowCache = resolved != ThinkingMode.DEEP,
        )
    }
}
