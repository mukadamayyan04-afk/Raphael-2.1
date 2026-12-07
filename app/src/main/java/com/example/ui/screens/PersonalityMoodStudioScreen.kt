package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.intelligence.PersonalityEngine
import com.example.data.model.AddressingStyle
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmotionCategory
import com.example.data.model.EmpathyLevel
import com.example.data.model.FormalityLevel
import com.example.data.model.HumorLevel
import com.example.data.model.HumorPreference
import com.example.data.model.LanguageMode
import com.example.data.model.PersonalityPreset
import com.example.data.model.PersonalityProfile
import com.example.data.model.ProactivityLevel
import com.example.data.model.RaphaelMood
import com.example.data.model.ResponseLength
import com.example.data.model.SavedPersonalityProfile
import com.example.data.model.ScriptPreference
import com.example.data.model.ThinkingMode
import com.example.data.model.ToneStyle
import com.example.data.model.VoiceLanguage
import com.example.data.prefs.RaphaelSettings
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnPrimaryGold
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalityMoodStudioScreen(
    settings: RaphaelSettings,
    currentEmotion: EmotionAnalysisResult,
    currentMood: RaphaelMood = RaphaelMood.NEUTRAL,
    availableVoices: List<String> = emptyList(),
    onUpdateEi: (Boolean, Boolean, Boolean, String) -> Unit,
    onUpdatePersonality: (PersonalityProfile, ResponseLength, HumorPreference) -> Unit,
    onUpdateLanguage: (VoiceLanguage) -> Unit,
    onUpdateThinkingAndMood: (ThinkingMode, Boolean, RaphaelMood) -> Unit = { _, _, _ -> },
    onUpdatePersonalityStudio: (
        PersonalityPreset, ToneStyle, HumorLevel, FormalityLevel, ResponseLength,
        ProactivityLevel, EmpathyLevel, AddressingStyle, String,
        LanguageMode, String, ScriptPreference, String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onSelectVoice: (String) -> Unit = {},
    onUpdateSpeechRate: (Float) -> Unit = {},
    onPreviewVoice: (String) -> Unit = {},
    onSaveProfile: (String, Boolean) -> Unit = { _, _ -> },
    onRenameProfile: (String, String) -> Unit = { _, _ -> },
    onDuplicateProfile: (SavedPersonalityProfile) -> Unit = {},
    onDeleteProfile: (String) -> Unit = {},
    onActivateProfile: (SavedPersonalityProfile) -> Unit = {},
    onDeactivateCustomProfile: () -> Unit = {},
    onSetDefaultProfile: (String) -> Unit = {},
    onResetToDefault: () -> Unit = {},
) {
    // Draft customization state synchronized when saved settings change
    var draftPreset by remember(settings.personalityPreset) { mutableStateOf(settings.personalityPreset) }
    var draftTone by remember(settings.toneStyle) { mutableStateOf(settings.toneStyle) }
    var draftHumor by remember(settings.humorLevel) { mutableStateOf(settings.humorLevel) }
    var draftFormality by remember(settings.formalityLevel) { mutableStateOf(settings.formalityLevel) }
    var draftLength by remember(settings.responseLength) { mutableStateOf(settings.responseLength) }
    var draftProactivity by remember(settings.proactivityLevel) { mutableStateOf(settings.proactivityLevel) }
    var draftEmpathy by remember(settings.empathyLevel) { mutableStateOf(settings.empathyLevel) }
    var draftAddressing by remember(settings.addressingStyle) { mutableStateOf(settings.addressingStyle) }
    var draftCustomTitle by remember(settings.customAddressingTitle) { mutableStateOf(settings.customAddressingTitle) }
    var draftLanguageMode by remember(settings.languageMode) { mutableStateOf(settings.languageMode) }
    var draftCustomLang by remember(settings.customLanguageName) { mutableStateOf(settings.customLanguageName) }
    var draftScript by remember(settings.scriptPreference) { mutableStateOf(settings.scriptPreference) }
    var draftInstructions by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }

    var previewPrompt by remember { mutableStateOf("How should I optimize my Android app startup time?") }
    var previewOutput by remember { mutableStateOf<String?>(null) }
    var showCreateProfileDialog by remember { mutableStateOf(false) }
    var renamingProfile by remember { mutableStateOf<SavedPersonalityProfile?>(null) }
    val previewEngine = remember { PersonalityEngine() }

    val draftSettings = remember(
        settings, draftPreset, draftTone, draftHumor, draftFormality, draftLength,
        draftProactivity, draftEmpathy, draftAddressing, draftCustomTitle,
        draftLanguageMode, draftCustomLang, draftScript, draftInstructions
    ) {
        settings.copy(
            personalityPreset = draftPreset,
            personalityProfile = draftPreset.mappedLegacyProfile,
            toneStyle = draftTone,
            humorLevel = draftHumor,
            formalityLevel = draftFormality,
            responseLength = draftLength,
            proactivityLevel = draftProactivity,
            empathyLevel = draftEmpathy,
            addressingStyle = draftAddressing,
            customAddressingTitle = draftCustomTitle,
            languageMode = draftLanguageMode,
            customLanguageName = draftCustomLang,
            scriptPreference = draftScript,
            customInstructions = draftInstructions,
        )
    }

    fun commitStudioChanges() {
        onUpdatePersonalityStudio(
            draftPreset, draftTone, draftHumor, draftFormality, draftLength,
            draftProactivity, draftEmpathy, draftAddressing, draftCustomTitle,
            draftLanguageMode, draftCustomLang, draftScript, draftInstructions,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Status Card
        StudioCard {
            Text(
                text = "PERSONALITY & MOOD STUDIO",
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryGold,
                modifier = Modifier.testTag("studio_header"),
            )
            Text(
                text = "Active: ${draftPreset.label} • Mood: ${currentMood.label} (${if (settings.autoMoodEnabled) "Auto" else "Manual"}) • Thinking: ${settings.thinkingMode.label} • Addressing: ${draftAddressing.resolvePhrase(draftCustomTitle)}",
                style = MaterialTheme.typography.bodySmall,
                color = AmberAccent,
            )
            Text(
                text = "RAPHAEL adapts tone naturally while prioritizing honesty over flattery and treating mood states strictly as simulated conversational expressions.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }

        // 1. Advanced Thinking & Expressive Mood Engine
        StudioCard {
            Text("Thinking Mode & Expressive Mood", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text("Thinking Speed & Depth", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ThinkingMode.entries.forEach { mode ->
                    val sel = settings.thinkingMode == mode
                    StudioPill(
                        label = mode.label,
                        selected = sel,
                        onClick = { onUpdateThinkingAndMood(mode, settings.autoMoodEnabled, settings.manualMood) },
                        modifier = Modifier.weight(1f).testTag("thinking_${mode.name.lowercase()}"),
                    )
                }
            }
            Text(settings.thinkingMode.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatic Mood Transitions", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text(
                        text = if (settings.autoMoodEnabled) "Live mood: ${currentMood.label} — shifts smoothly with context" else "Manual mood locked: ${settings.manualMood.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Switch(
                    checked = settings.autoMoodEnabled,
                    onCheckedChange = { auto -> onUpdateThinkingAndMood(settings.thinkingMode, auto, settings.manualMood) },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                    modifier = Modifier.testTag("auto_mood_switch"),
                )
            }

            Text("13 Expressive Mood States (${if (settings.autoMoodEnabled) "Tap to lock manually" else "Manual Override"})", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RaphaelMood.entries.forEach { mood ->
                    val sel = (!settings.autoMoodEnabled && settings.manualMood == mood) ||
                        (settings.autoMoodEnabled && currentMood == mood)
                    StudioChip(
                        label = mood.label,
                        selected = sel,
                        onClick = { onUpdateThinkingAndMood(settings.thinkingMode, false, mood) },
                        modifier = Modifier.testTag("mood_${mood.name.lowercase()}"),
                    )
                }
            }
        }

        // 2. Boss Addressing System (Defaults to "Ji Boss")
        StudioCard {
            Text("Boss Addressing System", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text(
                text = "Default is \"Ji Boss\". RAPHAEL uses your chosen title naturally without repeating it in every sentence.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AddressingStyle.entries.forEach { style ->
                    StudioChip(
                        label = style.label,
                        selected = draftAddressing == style,
                        onClick = {
                            draftAddressing = style
                            if (style != AddressingStyle.CUSTOM) {
                                onUpdatePersonalityStudio(
                                    draftPreset, draftTone, draftHumor, draftFormality, draftLength,
                                    draftProactivity, draftEmpathy, style, draftCustomTitle,
                                    draftLanguageMode, draftCustomLang, draftScript, draftInstructions,
                                )
                            }
                        },
                        modifier = Modifier.testTag("address_${style.name.lowercase()}"),
                    )
                }
            }
            if (draftAddressing == AddressingStyle.CUSTOM) {
                OutlinedTextField(
                    value = draftCustomTitle,
                    onValueChange = { draftCustomTitle = it },
                    label = { Text("Custom Addressing Title (e.g. Captain, Bhai)") },
                    singleLine = true,
                    colors = studioTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("custom_address_input"),
                )
            }
        }

        // 3. 8 Personality Presets + Legacy Compatibility
        StudioCard {
            Text("Personality Presets (8 Built-in)", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PersonalityPreset.entries.forEach { preset ->
                    val sel = draftPreset == preset
                    Column(
                        modifier = Modifier
                            .width(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) PrimaryContainer else BackgroundBlack)
                            .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(12.dp))
                            .clickable {
                                draftPreset = preset
                                if (preset != PersonalityPreset.CUSTOM) {
                                    draftTone = preset.defaultTone
                                    draftHumor = preset.defaultHumor
                                    draftFormality = preset.defaultFormality
                                    draftLength = preset.defaultLength
                                    draftProactivity = preset.defaultProactivity
                                    draftEmpathy = preset.defaultEmpathy
                                }
                                onUpdatePersonality(
                                    preset.mappedLegacyProfile,
                                    draftLength,
                                    if (draftHumor == HumorLevel.OFF) HumorPreference.NONE else HumorPreference.SUBTLE,
                                )
                            }
                            .padding(12.dp)
                            .testTag("preset_${preset.name.lowercase()}"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(preset.label, style = MaterialTheme.typography.titleSmall, color = if (sel) PrimaryGold else TextPrimary)
                        Text(preset.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
                    }
                }
            }

            // Quick Classic Profile Chips (Analytical, Professional, Friendly, Concise, Supportive)
            Text("Core Style Mapping", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PersonalityProfile.entries.forEach { profile ->
                    val sel = settings.personalityProfile == profile
                    StudioChip(
                        label = profile.label,
                        selected = sel,
                        onClick = { onUpdatePersonality(profile, settings.responseLength, settings.humorPreference) },
                    )
                }
            }
        }

        // 4. Full Customization Controls
        StudioCard {
            Text("Personality Fine-Tuning & Custom Instructions", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)

            Text("Tone", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ToneStyle.entries.forEach { t ->
                    StudioChip(t.label, draftTone == t, { draftTone = t; draftPreset = PersonalityPreset.CUSTOM })
                }
            }

            Text("Humor Level", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                HumorLevel.entries.forEach { h ->
                    StudioPill(h.label, draftHumor == h, { draftHumor = h; draftPreset = PersonalityPreset.CUSTOM }, Modifier.weight(1f))
                }
            }

            Text("Formality", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FormalityLevel.entries.forEach { f ->
                    StudioPill(f.label, draftFormality == f, { draftFormality = f; draftPreset = PersonalityPreset.CUSTOM }, Modifier.weight(1f))
                }
            }

            Text("Response Length", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ResponseLength.entries.forEach { len ->
                    StudioPill(len.label, draftLength == len, {
                        draftLength = len
                        onUpdatePersonality(settings.personalityProfile, len, settings.humorPreference)
                    }, Modifier.weight(1f))
                }
            }

            Text("Proactivity", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ProactivityLevel.entries.forEach { p ->
                    StudioPill(p.label, draftProactivity == p, { draftProactivity = p; draftPreset = PersonalityPreset.CUSTOM }, Modifier.weight(1f))
                }
            }

            Text("Empathy Expression", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                EmpathyLevel.entries.forEach { e ->
                    StudioPill(e.label, draftEmpathy == e, { draftEmpathy = e; draftPreset = PersonalityPreset.CUSTOM }, Modifier.weight(1f))
                }
            }

            OutlinedTextField(
                value = draftInstructions,
                onValueChange = { draftInstructions = it },
                label = { Text("Custom Instructions (e.g. 'Give Kotlin examples first')") },
                minLines = 2,
                maxLines = 4,
                colors = studioTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("custom_instructions_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { commitStudioChanges() },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                    modifier = Modifier.weight(1f).testTag("save_studio_button"),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Changes")
                }
                OutlinedButton(
                    onClick = onResetToDefault,
                    modifier = Modifier.testTag("reset_studio_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = PrimaryGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = PrimaryGold)
                }
            }
        }

        // 5. Language, Script & Voice Personality
        StudioCard {
            Text("Language, Script & Voice", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text("Language Mode (Supports Auto & Mid-Conversation Switching)", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LanguageMode.entries.forEach { lm ->
                    StudioChip(
                        label = lm.label,
                        selected = draftLanguageMode == lm,
                        onClick = {
                            draftLanguageMode = lm
                            when (lm) {
                                LanguageMode.ENGLISH -> onUpdateLanguage(VoiceLanguage.ENGLISH)
                                LanguageMode.HINDI -> onUpdateLanguage(VoiceLanguage.HINDI)
                                LanguageMode.ROMAN_HINGLISH -> {
                                    draftScript = ScriptPreference.ROMAN_LATIN
                                    onUpdateLanguage(VoiceLanguage.ROMAN_HINGLISH)
                                }
                                LanguageMode.MARATHI -> onUpdateLanguage(VoiceLanguage.MARATHI)
                                else -> Unit
                            }
                        },
                        modifier = Modifier.testTag("lang_mode_${lm.name.lowercase()}"),
                    )
                }
            }

            if (draftLanguageMode == LanguageMode.CUSTOM) {
                OutlinedTextField(
                    value = draftCustomLang,
                    onValueChange = { draftCustomLang = it },
                    label = { Text("Custom Language Name (e.g. Gujarati, Tamil, Japanese)") },
                    singleLine = true,
                    colors = studioTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text("Quick Voice Locale", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VoiceLanguage.entries.forEach { lang ->
                    StudioChip(lang.label, settings.voiceLanguage == lang, { onUpdateLanguage(lang) })
                }
            }

            Text("Script Preference", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ScriptPreference.entries.forEach { sp ->
                    StudioPill(sp.label, draftScript == sp, { draftScript = sp }, Modifier.weight(1f))
                }
            }

            Text("Speaking Speed (${settings.ttsSpeechRate}x)", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(0.8f to "0.8x", 1.0f to "1.0x", 1.2f to "1.2x", 1.4f to "1.4x").forEach { (r, label) ->
                    StudioPill(label, kotlin.math.abs(settings.ttsSpeechRate - r) < 0.08f, { onUpdateSpeechRate(r) }, Modifier.weight(1f))
                }
            }

            if (availableVoices.isNotEmpty()) {
                Text("Installed TTS Voice", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioChip("Auto", settings.selectedVoiceName.isBlank(), { onSelectVoice("") })
                    availableVoices.take(8).forEach { v ->
                        StudioChip(v.take(24), settings.selectedVoiceName == v, { onSelectVoice(v) })
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val addr = draftAddressing.resolvePhrase(draftCustomTitle)
                    onPreviewVoice("$addr, RAPHAEL personality studio is active in ${draftTone.label} mode.")
                },
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = null, tint = PrimaryGold)
                Spacer(Modifier.width(6.dp))
                Text("Preview Voice & Addressing", color = PrimaryGold)
            }
        }

        // 6. Preview Personality Conversation Before Saving
        StudioCard {
            Text("Preview Conversation", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            OutlinedTextField(
                value = previewPrompt,
                onValueChange = { previewPrompt = it },
                label = { Text("Sample User Message") },
                singleLine = true,
                colors = studioTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val activeMood = if (settings.autoMoodEnabled) currentMood else settings.manualMood
                    previewOutput = previewEngine.generatePreviewConversation(draftSettings, previewPrompt, activeMood)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                modifier = Modifier.testTag("preview_personality_button"),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Preview Reply")
            }
            previewOutput?.let { sample ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundBlack)
                        .border(1.dp, PrimaryGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .testTag("preview_personality_output"),
                ) {
                    Text(sample, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                }
            }
        }

        // 7. Multi-Profile Manager
        StudioCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Saved Personality Profiles", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
                OutlinedButton(
                    onClick = { showCreateProfileDialog = true },
                    modifier = Modifier.testTag("create_profile_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Save as Profile", tint = PrimaryGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save New", color = PrimaryGold)
                }
            }

            if (settings.savedProfiles.isEmpty()) {
                Text(
                    text = "No saved custom profiles yet. Configure traits above and tap 'Save New' to create switchable profiles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            } else {
                settings.savedProfiles.forEach { profile ->
                    val isActive = settings.activeProfileId == profile.id
                    val isDefault = settings.defaultProfileId == profile.id || profile.isDefault
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isActive) PrimaryContainer else BackgroundBlack)
                            .border(1.dp, if (isActive) PrimaryGold else BorderGraphite, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name + (if (isActive) " • Active" else "") + (if (isDefault) " • Default" else ""),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isActive) PrimaryGold else TextPrimary,
                                )
                                Text(
                                    text = "${profile.preset.label} • ${profile.addressingStyle.resolvePhrase(profile.customAddressingTitle)} • ${profile.languageMode.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                            Row {
                                IconButton(onClick = { onSetDefaultProfile(profile.id) }) {
                                    Icon(Icons.Default.Star, contentDescription = "Set Default", tint = if (isDefault) PrimaryGold else TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { renamingProfile = profile }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename Profile", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDuplicateProfile(profile) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Profile", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteProfile(profile.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Profile", tint = ErrorRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isActive) {
                                OutlinedButton(onClick = onDeactivateCustomProfile) {
                                    Text("Deactivate", color = AmberAccent)
                                }
                            } else {
                                Button(
                                    onClick = { onActivateProfile(profile) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                                ) {
                                    Text("Activate")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Emotional Intelligence & Consent Controls
        StudioCard {
            Text("Emotional Intelligence & Privacy", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text(
                text = "Interprets conversational cues (including Curiosity) gently to adapt tone. Never diagnoses conditions, never claims certainty, and requires explicit consent before saving any cue.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enable Tone Adaptation", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.eiEnabled,
                    onCheckedChange = { onUpdateEi(it, settings.eiShowTransparency, settings.eiMoodCheckInEnabled, settings.lastMoodCheckIn) },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Show Mode & Mood Badge in Chat", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.eiShowTransparency,
                    onCheckedChange = { onUpdateEi(settings.eiEnabled, it, settings.eiMoodCheckInEnabled, settings.lastMoodCheckIn) },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Optional Mood Check-In", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.eiMoodCheckInEnabled,
                    onCheckedChange = { onUpdateEi(settings.eiEnabled, settings.eiShowTransparency, it, settings.lastMoodCheckIn) },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            if (settings.eiMoodCheckInEnabled) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmotionCategory.entries.forEach { cat ->
                        val sel = settings.lastMoodCheckIn.equals(cat.label, ignoreCase = true)
                        StudioChip(
                            label = cat.label,
                            selected = sel,
                            onClick = { onUpdateEi(settings.eiEnabled, settings.eiShowTransparency, true, cat.label) },
                        )
                    }
                }
            }
            Text(
                text = "Latest Cue: ${currentEmotion.detectedCategory.label} (${currentEmotion.confidenceLabel})",
                style = MaterialTheme.typography.labelSmall,
                color = SuccessGreen,
            )
        }
    }

    if (showCreateProfileDialog) {
        var profileName by remember { mutableStateOf("") }
        var makeDefault by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreateProfileDialog = false },
            containerColor = SurfaceGraphite,
            title = { Text("Save Personality Profile", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Profile Name (e.g. Coding Mentor)") },
                        singleLine = true,
                        colors = studioTextFieldColors(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Set as Default Profile", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Switch(checked = makeDefault, onCheckedChange = { makeDefault = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    commitStudioChanges()
                    onSaveProfile(profileName, makeDefault)
                    showCreateProfileDialog = false
                }) { Text("Save", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateProfileDialog = false }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    renamingProfile?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingProfile = null },
            containerColor = SurfaceGraphite,
            title = { Text("Rename Profile", color = PrimaryGold) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New Profile Name") },
                    singleLine = true,
                    colors = studioTextFieldColors(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onRenameProfile(target.id, newName)
                        renamingProfile = null
                    }
                }) { Text("Rename", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { renamingProfile = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}

@Composable
private fun StudioCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceGraphite)
            .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
    }
}

@Composable
private fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PrimaryGold else BackgroundBlack)
            .border(1.dp, if (selected) PrimaryGold else BorderGraphite, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) OnPrimaryGold else TextPrimary)
    }
}

@Composable
private fun StudioPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PrimaryGold else BackgroundBlack)
            .border(1.dp, if (selected) PrimaryGold else BorderGraphite, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) OnPrimaryGold else TextPrimary)
    }
}

@Composable
private fun studioTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = BackgroundBlack,
    unfocusedContainerColor = BackgroundBlack,
    focusedBorderColor = PrimaryGold,
    unfocusedBorderColor = BorderGraphite,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
)
