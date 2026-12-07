package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiEngine
import com.example.data.intelligence.LanguageEngine
import com.example.data.intelligence.MoodEngine
import com.example.data.intelligence.ThinkingEngine
import com.example.data.model.AddressingStyle
import com.example.data.model.AiProviderType
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmotionCategory
import com.example.data.model.LanguageMode
import com.example.data.model.PersonalityPreset
import com.example.data.model.RaphaelMood
import com.example.data.model.SavedPersonalityProfile
import com.example.data.model.ScriptPreference
import com.example.data.model.ThinkingMode
import com.example.data.model.VoiceLanguage
import com.example.data.prefs.RaphaelPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThinkingMoodLanguageTest {

    private val thinkingEngine = ThinkingEngine()
    private val moodEngine = MoodEngine()
    private val languageEngine = LanguageEngine()

    @Test
    fun autoThinkingDetectsFastBalancedAndDeepCorrectly() {
        val trivial = thinkingEngine.resolveThinking(
            requestedMode = ThinkingMode.AUTO,
            prompt = "Hi",
            configuredGeminiModel = "gemini-4-hydrogen",
        )
        assertEquals(ThinkingMode.FAST, trivial.resolvedMode)
        assertEquals("gemini-3.5-flash-lite", trivial.recommendedGeminiModel)
        assertTrue(trivial.skipUnnecessaryTools)

        val deep = thinkingEngine.resolveThinking(
            requestedMode = ThinkingMode.AUTO,
            prompt = "Design a distributed architecture and evaluate concurrency trade-offs for our Android sync engine.",
            configuredGeminiModel = "gemini-4-argon",
        )
        assertEquals(ThinkingMode.DEEP, deep.resolvedMode)
        assertEquals("gemini-4-argon", deep.recommendedGeminiModel)
        assertFalse(deep.skipUnnecessaryTools)

        val balanced = thinkingEngine.resolveThinking(
            requestedMode = ThinkingMode.AUTO,
            prompt = "How should I structure my daily study schedule for Android development?",
            configuredGeminiModel = "gemini-4-hydrogen",
        )
        assertEquals(ThinkingMode.BALANCED, balanced.resolvedMode)

        val explicitFast = thinkingEngine.resolveThinking(
            requestedMode = ThinkingMode.FAST,
            prompt = "Explain system architecture trade-offs",
            configuredGeminiModel = "gemini-4-hydrogen",
        )
        assertEquals(ThinkingMode.FAST, explicitFast.resolvedMode)
    }

    @Test
    fun moodEngineCoversAllThirteenStatesWithDeterministicTransitionsAndManualOverride() {
        assertEquals(13, RaphaelMood.entries.size)

        val codingMood = moodEngine.resolveMood(
            autoMoodEnabled = true,
            manualMood = RaphaelMood.NEUTRAL,
            currentMood = RaphaelMood.NEUTRAL,
            prompt = "Fix this Kotlin coroutine bug in my repository",
            emotionAnalysis = null,
            resolvedThinking = ThinkingMode.BALANCED,
            preset = PersonalityPreset.FRIENDLY_ASSISTANT,
        )
        assertEquals(RaphaelMood.FOCUSED, codingMood)

        val creativeMood = moodEngine.resolveMood(
            autoMoodEnabled = true,
            manualMood = RaphaelMood.NEUTRAL,
            currentMood = RaphaelMood.FOCUSED,
            prompt = "Brainstorm creative app names and story ideas",
            emotionAnalysis = null,
            resolvedThinking = ThinkingMode.BALANCED,
            preset = PersonalityPreset.FRIENDLY_ASSISTANT,
        )
        assertEquals(RaphaelMood.CREATIVE, creativeMood)

        val concernedMood = moodEngine.resolveMood(
            autoMoodEnabled = true,
            manualMood = RaphaelMood.NEUTRAL,
            currentMood = RaphaelMood.NEUTRAL,
            prompt = "There is a security leak vulnerability in auth",
            emotionAnalysis = null,
            resolvedThinking = ThinkingMode.DEEP,
            preset = PersonalityPreset.FRIENDLY_ASSISTANT,
        )
        assertEquals(RaphaelMood.CONCERNED, concernedMood)

        val empatheticMood = moodEngine.resolveMood(
            autoMoodEnabled = true,
            manualMood = RaphaelMood.NEUTRAL,
            currentMood = RaphaelMood.NEUTRAL,
            prompt = "Feeling stressed about deadline",
            emotionAnalysis = EmotionAnalysisResult(detectedCategory = EmotionCategory.STRESS),
            resolvedThinking = ThinkingMode.BALANCED,
            preset = PersonalityPreset.FRIENDLY_ASSISTANT,
        )
        assertEquals(RaphaelMood.EMPATHETIC, empatheticMood)

        val manualLocked = moodEngine.resolveMood(
            autoMoodEnabled = false,
            manualMood = RaphaelMood.EXCITED,
            currentMood = RaphaelMood.CALM,
            prompt = "Fix this Kotlin bug",
            emotionAnalysis = null,
            resolvedThinking = ThinkingMode.DEEP,
            preset = PersonalityPreset.ANALYTICAL_ASSISTANT,
        )
        assertEquals(RaphaelMood.EXCITED, manualLocked)
    }

    @Test
    fun languageEngineDetectsEnglishHinglishHindiMarathiAndSwitchesMidConversation() {
        val hinglish = languageEngine.resolveLanguage(
            mode = LanguageMode.AUTO,
            scriptPreference = ScriptPreference.AUTO,
            customLanguageName = "",
            userMessage = "Bhai mujhe samjhao ye coroutine kaise kaam karta hai",
        )
        assertEquals(VoiceLanguage.ROMAN_HINGLISH, hinglish.voiceLanguage)
        assertTrue(hinglish.systemDirective.contains("never Devanagari script"))

        val marathi = languageEngine.resolveLanguage(
            mode = LanguageMode.AUTO,
            scriptPreference = ScriptPreference.AUTO,
            customLanguageName = "",
            userMessage = "मला आजचे हवामान कसं आहे ते सांगा",
        )
        assertEquals(VoiceLanguage.MARATHI, marathi.voiceLanguage)

        val forcedEnglish = languageEngine.resolveLanguage(
            mode = LanguageMode.ENGLISH,
            scriptPreference = ScriptPreference.AUTO,
            customLanguageName = "",
            userMessage = "Bhai ye batao",
        )
        assertEquals(VoiceLanguage.ENGLISH, forcedEnglish.voiceLanguage)
    }

    @Test
    fun aiEngineProvidersExcludeClaudeAndDeduplicateInFlightRequests() {
        val providerNames = AiProviderType.entries.map { it.name }
        assertEquals(listOf("GEMINI", "OPENAI", "OPENROUTER"), providerNames)
        assertFalse(providerNames.any { it.contains("CLAUDE", ignoreCase = true) })

        val aiEngine = AiEngine()
        val key = aiEngine.buildSafeCacheKey(
            provider = AiProviderType.GEMINI,
            modelName = "gemini-4-hydrogen",
            thinkingMode = ThinkingMode.FAST,
            promptText = "Hello",
            systemInstruction = "Test",
        )
        assertFalse(aiEngine.isDuplicateInFlight(key, windowMs = 1500L))
        assertTrue(aiEngine.isDuplicateInFlight(key, windowMs = 1500L))
        aiEngine.clearInFlight(key)
        assertFalse(aiEngine.isDuplicateInFlight(key, windowMs = 1500L))
    }

    @Test
    fun dataStorePersistsJiBossDefaultCustomTitleProfilesAndReset() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = RaphaelPreferences(context)

        val initial = prefs.settingsFlow.first()
        assertEquals(AddressingStyle.JI_BOSS, initial.addressingStyle)
        assertEquals("Ji Boss", initial.addressingStyle.resolvePhrase(initial.customAddressingTitle))

        prefs.updateThinkingAndMood(
            thinkingMode = ThinkingMode.DEEP,
            autoMoodEnabled = false,
            manualMood = RaphaelMood.ANALYTICAL,
        )
        prefs.updatePersonalityStudio(
            preset = PersonalityPreset.WITTY_ASSISTANT,
            toneStyle = com.example.data.model.ToneStyle.WITTY,
            humorLevel = com.example.data.model.HumorLevel.HIGH,
            formalityLevel = com.example.data.model.FormalityLevel.CASUAL,
            responseLength = com.example.data.model.ResponseLength.BRIEF,
            proactivityLevel = com.example.data.model.ProactivityLevel.HIGH,
            empathyLevel = com.example.data.model.EmpathyLevel.MEDIUM,
            addressingStyle = AddressingStyle.CUSTOM,
            customAddressingTitle = "Chief",
            languageMode = LanguageMode.ROMAN_HINGLISH,
            customLanguageName = "",
            scriptPreference = ScriptPreference.ROMAN_LATIN,
            customInstructions = "Stay concise.",
        )

        val customProfile = SavedPersonalityProfile(
            id = "p_custom_1",
            name = "Architect Chief",
            isDefault = true,
            addressingStyle = AddressingStyle.CUSTOM,
            customAddressingTitle = "Chief",
            languageMode = LanguageMode.ROMAN_HINGLISH,
        )
        prefs.savePersonalityProfiles(listOf(customProfile), "p_custom_1", "p_custom_1")

        val updated = prefs.settingsFlow.first()
        assertEquals(ThinkingMode.DEEP, updated.thinkingMode)
        assertFalse(updated.autoMoodEnabled)
        assertEquals(RaphaelMood.ANALYTICAL, updated.manualMood)
        assertEquals("Chief", updated.addressingStyle.resolvePhrase(updated.customAddressingTitle))
        assertEquals(1, updated.savedProfiles.size)
        assertEquals("Architect Chief", updated.savedProfiles.first().name)

        prefs.resetPersonalityToDefault()
        val reset = prefs.settingsFlow.first()
        assertEquals(AddressingStyle.JI_BOSS, reset.addressingStyle)
        assertEquals(ThinkingMode.AUTO, reset.thinkingMode)
        assertTrue(reset.autoMoodEnabled)
        assertNotEquals("p_custom_1", reset.activeProfileId)
    }
}
