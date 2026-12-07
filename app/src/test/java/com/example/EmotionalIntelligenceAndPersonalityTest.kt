package com.example

import com.example.data.intelligence.EmotionalIntelligenceEngine
import com.example.data.intelligence.PersonalityEngine
import com.example.data.model.AddressingStyle
import com.example.data.model.ChatMessage
import com.example.data.model.EmotionCategory
import com.example.data.model.FormalityLevel
import com.example.data.model.HumorLevel
import com.example.data.model.HumorPreference
import com.example.data.model.LanguageMode
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalityPreset
import com.example.data.model.PersonalityProfile
import com.example.data.model.ProactivityLevel
import com.example.data.model.RaphaelMood
import com.example.data.model.ResponseLength
import com.example.data.model.ScriptPreference
import com.example.data.model.ToneStyle
import com.example.data.model.VoiceLanguage
import com.example.data.prefs.RaphaelSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmotionalIntelligenceAndPersonalityTest {

    private val eiEngine = EmotionalIntelligenceEngine()
    private val personalityEngine = PersonalityEngine(eiEngine)

    @Test
    fun detectsAllEightEmotionCategoriesIncludingCuriosityWithNonDiagnosticUncertainty() {
        val cases = listOf(
            "I am so happy and grateful, that worked amazingly well!" to EmotionCategory.HAPPINESS,
            "Feeling really sad and disappointed today." to EmotionCategory.SADNESS,
            "WHY DOES THIS KEEP FAILING?! I am stuck and frustrated!" to EmotionCategory.FRUSTRATION,
            "I don't understand how this works, super confused??" to EmotionCategory.CONFUSION,
            "Let's go!! Incredible breakthrough, can't wait!" to EmotionCategory.EXCITEMENT,
            "I am completely overwhelmed with this urgent deadline and stressed." to EmotionCategory.STRESS,
            "I am curious to explore why Kotlin inline classes work like that!" to EmotionCategory.CURIOSITY,
            "List the HTTP methods supported by REST." to EmotionCategory.NEUTRAL,
        )

        cases.forEach { (prompt, expected) ->
            val result = eiEngine.analyzeMessage(prompt)
            assertEquals("Expected $expected for '$prompt'", expected, result.detectedCategory)
            assertTrue("EI confidence must remain calibrated < 1.0", result.confidence < 1.0f)
        }
    }

    @Test
    fun buildsContextContinuityFromHistoryAndRespectsDisableSwitch() {
        val history = listOf(
            ChatMessage(id = "1", role = "user", content = "This keeps failing and throwing errors again!"),
        )
        val followUp = eiEngine.analyzeMessage("Try again.", recentHistory = history)
        assertEquals(EmotionCategory.FRUSTRATION, followUp.detectedCategory)

        assertEquals("", eiEngine.buildPromptDirective(enabled = false, analysis = followUp))

        val activeDirective = eiEngine.buildPromptDirective(enabled = true, analysis = followUp)
        assertTrue(activeDirective.contains("Never claim certainty"))
        assertTrue(activeDirective.contains("never diagnose medical or psychological conditions"))
        assertTrue(activeDirective.contains("never pretend RAPHAEL experiences human emotions"))
    }

    @Test
    fun personalityEngineSupportsAllPresetsAddressingStylesAndTruthfulnessRule() {
        PersonalityPreset.entries.forEach { preset ->
            val settings = RaphaelSettings(
                personalityPreset = preset,
                personalityProfile = preset.mappedLegacyProfile,
                toneStyle = preset.defaultTone,
                humorLevel = preset.defaultHumor,
                formalityLevel = preset.defaultFormality,
                responseLength = preset.defaultLength,
                proactivityLevel = preset.defaultProactivity,
                empathyLevel = preset.defaultEmpathy,
                addressingStyle = AddressingStyle.JI_BOSS,
                voiceLanguage = VoiceLanguage.ENGLISH,
                eiEnabled = true,
                autoMemoryEnabled = true,
                customInstructions = "Verify edge cases explicitly.",
            )
            val instruction = personalityEngine.buildSystemInstruction(
                settings = settings,
                pinnedMemories = listOf(MemoryItem(id = "m1", category = "PREFERENCE", content = "Use Kotlin")),
                activePrompts = emptyList(),
                emotionAnalysis = eiEngine.analyzeMessage("Show me Kotlin flow usage"),
                mood = RaphaelMood.FOCUSED,
            )
            assertTrue(instruction.contains("Epistemic honesty and accuracy strictly take priority"))
            assertTrue(instruction.contains("respectfully explain the flaw"))
            assertTrue(instruction.contains("Ji Boss"))
            assertTrue(instruction.contains(preset.label))
            assertTrue(instruction.contains("Verify edge cases explicitly."))
            assertTrue(instruction.contains("Use Kotlin"))
            assertTrue(instruction.contains("never claim genuine human consciousness"))
        }

        // Custom addressing title + Roman Hinglish strict no-Devanagari
        val customSettings = RaphaelSettings(
            addressingStyle = AddressingStyle.CUSTOM,
            customAddressingTitle = "Captain",
            languageMode = LanguageMode.ROMAN_HINGLISH,
            scriptPreference = ScriptPreference.ROMAN_LATIN,
            voiceLanguage = VoiceLanguage.ROMAN_HINGLISH,
            toneStyle = ToneStyle.WITTY,
            humorLevel = HumorLevel.HIGH,
            formalityLevel = FormalityLevel.CASUAL,
            proactivityLevel = ProactivityLevel.HIGH,
        )
        val customInstruction = personalityEngine.buildSystemInstruction(
            settings = customSettings,
            pinnedMemories = emptyList(),
            activePrompts = emptyList(),
            emotionAnalysis = null,
            mood = RaphaelMood.PLAYFUL,
        )
        assertTrue(customInstruction.contains("\"Captain\""))
        assertTrue(customInstruction.contains("never Devanagari script"))
        assertFalse(customInstruction.contains("Emotional Intelligence Guidance"))

        // Studio preview check (Roman Hinglish must contain no Devanagari unicode chars)
        val preview = personalityEngine.generatePreviewConversation(
            settings = customSettings,
            samplePrompt = "App optimize kaise karein?",
            mood = RaphaelMood.PLAYFUL,
        )
        assertTrue(preview.contains("Captain"))
        assertFalse(Regex("[\\u0900-\\u097F]").containsMatchIn(preview))
    }

    @Test
    fun legacyProfileEnumCompatibilityRemainsIntact() {
        VoiceLanguage.entries.forEach { lang ->
            PersonalityProfile.entries.forEach { profile ->
                val settings = RaphaelSettings(
                    personalityProfile = profile,
                    responseLength = ResponseLength.BRIEF,
                    humorPreference = HumorPreference.SUBTLE,
                    voiceLanguage = lang,
                )
                val instruction = personalityEngine.buildSystemInstruction(
                    settings = settings,
                    pinnedMemories = emptyList(),
                    activePrompts = emptyList(),
                    emotionAnalysis = null,
                )
                assertTrue(instruction.contains(profile.label))
                assertTrue(instruction.contains(lang.label))
            }
        }
    }
}
