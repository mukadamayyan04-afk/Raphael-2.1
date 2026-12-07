package com.example

import com.example.data.intelligence.EmotionalIntelligenceEngine
import com.example.data.intelligence.PersonalityEngine
import com.example.data.model.ChatMessage
import com.example.data.model.EmotionCategory
import com.example.data.model.HumorPreference
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalityProfile
import com.example.data.model.ResponseLength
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
    fun detectsAllSevenEmotionCategoriesWithNonDiagnosticUncertainty() {
        val cases = listOf(
            "I am so happy and grateful, that worked amazingly well!" to EmotionCategory.HAPPINESS,
            "Feeling really sad and disappointed today." to EmotionCategory.SADNESS,
            "WHY DOES THIS KEEP FAILING?! I am stuck and frustrated!" to EmotionCategory.FRUSTRATION,
            "I don't understand how this works, super confused??" to EmotionCategory.CONFUSION,
            "Let's go!! Incredible breakthrough, can't wait!" to EmotionCategory.EXCITEMENT,
            "I am completely overwhelmed with this urgent deadline and stressed." to EmotionCategory.STRESS,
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
    fun personalityEngineSupportsAllProfilesLanguagesAndTruthfulnessRule() {
        VoiceLanguage.entries.forEach { lang ->
            PersonalityProfile.entries.forEach { profile ->
                val settings = RaphaelSettings(
                    personalityProfile = profile,
                    responseLength = ResponseLength.BRIEF,
                    humorPreference = HumorPreference.SUBTLE,
                    voiceLanguage = lang,
                    eiEnabled = true,
                    autoMemoryEnabled = true,
                )
                val instruction = personalityEngine.buildSystemInstruction(
                    settings = settings,
                    pinnedMemories = listOf(MemoryItem(id = "m1", category = "PREFERENCE", content = "Use Kotlin")),
                    activePrompts = emptyList(),
                    emotionAnalysis = eiEngine.analyzeMessage("Show me Kotlin flow usage"),
                )
                assertTrue(instruction.contains("Epistemic honesty and accuracy strictly take priority"))
                assertTrue(instruction.contains(profile.label))
                assertTrue(instruction.contains(lang.label))
                assertTrue(instruction.contains("Use Kotlin"))
            }
        }

        val hinglish = personalityEngine.buildSystemInstruction(
            settings = RaphaelSettings(voiceLanguage = VoiceLanguage.ROMAN_HINGLISH),
            pinnedMemories = emptyList(),
            activePrompts = emptyList(),
            emotionAnalysis = null,
        )
        assertTrue(hinglish.contains("never Devanagari script"))
        assertFalse(hinglish.contains("Emotional Intelligence Guidance"))
    }
}
