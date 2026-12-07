package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.horizontalScroll
import com.example.data.model.HologramState
import com.example.data.model.RaphaelMood
import com.example.data.model.VoiceLanguage
import com.example.data.prefs.RaphaelSettings
import com.example.ui.components.RaphaelHologram
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.OnPrimaryGold
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VoiceAssistantScreen(
    hologramState: HologramState,
    voiceAmplitude: Float,
    isListening: Boolean,
    isSpeaking: Boolean,
    partialTranscript: String,
    femaleVoices: List<String>,
    allVoices: List<String> = emptyList(),
    currentMood: RaphaelMood = RaphaelMood.NEUTRAL,
    settings: RaphaelSettings,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onSpeakSample: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onSelectVoice: (String) -> Unit = {},
    onUpdateVoiceSettings: (VoiceLanguage, Boolean, Float, Float, Boolean, String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var wakePhraseInput by remember(settings.wakePhrase) { mutableStateOf(settings.wakePhrase) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                permissionMessage = null
                onStartListening()
            } else {
                permissionMessage = "Microphone permission is required for Android speech recognition."
            }
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RaphaelHologram(
            state = hologramState,
            voiceAmplitude = voiceAmplitude,
            highDetail = settings.hologramHighDetail,
            showParticles = settings.hologramShowParticles,
            size = 220.dp,
            mood = currentMood,
        )

        // Live Voice Waveform
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val bars = 16
            for (i in 0 until bars) {
                val factor = 1f - (kotlin.math.abs(i - bars / 2f) / (bars / 2f))
                val barHeight = (8f + (voiceAmplitude * 32f * (0.4f + factor))).coerceIn(6f, 40f)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(4.dp)
                        .height(barHeight.dp)
                        .clip(CircleShape)
                        .background(if (isListening || isSpeaking) PrimaryGold else BorderGraphite)
                )
            }
        }

        Text(
            text = when {
                isListening -> partialTranscript.ifBlank { "Listening (${settings.voiceLanguage.label})..." }
                isSpeaking -> "Speaking response..."
                partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                else -> "Tap the microphone to talk to RAPHAEL"
            },
            style = MaterialTheme.typography.bodyLarge,
            color = if (isListening || isSpeaking) PrimaryGold else TextSecondary,
            textAlign = TextAlign.Center,
        )

        if (!permissionMessage.isNullOrBlank()) {
            Text(
                text = permissionMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = AmberAccent,
                textAlign = TextAlign.Center,
            )
        }

        // Primary Voice Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    if (isListening) {
                        onStopListening()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartListening() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) AmberAccent else PrimaryGold,
                    contentColor = OnPrimaryGold,
                ),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("voice_listen_button"),
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = "Toggle Listening",
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isListening) "Stop Listening" else "Talk to RAPHAEL")
            }

            OutlinedButton(
                onClick = {
                    if (isSpeaking) onStopSpeaking()
                    else {
                        val address = settings.addressingStyle.resolvePhrase(settings.customAddressingTitle)
                        onSpeakSample(
                            when (settings.voiceLanguage) {
                                VoiceLanguage.ENGLISH -> "$address, RAPHAEL voice systems are online and ready."
                                VoiceLanguage.HINDI -> "$address, RAPHAEL voice systems online aur taiyaar hain."
                                VoiceLanguage.MARATHI -> "$address, RAPHAEL voice systems online aahet. Mi tumchi kay madat karu shakte?"
                                VoiceLanguage.ROMAN_HINGLISH -> "$address, RAPHAEL online hai. Boliye, main aapki kya madad kar sakta hoon?"
                            }
                        )
                    }
                },
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.height(50.dp),
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                    contentDescription = "Test TTS Voice",
                    tint = PrimaryGold,
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isSpeaking) "Mute" else "Test Voice", color = TextPrimary)
            }
        }

        // Language & Natural Female Voice Settings Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Voice Language", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VoiceLanguage.entries.forEach { lang ->
                    val selected = settings.voiceLanguage == lang
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) PrimaryGold else BackgroundBlack)
                            .border(1.dp, if (selected) PrimaryGold else BorderGraphite, RoundedCornerShape(12.dp))
                            .clickable {
                                onUpdateVoiceSettings(
                                    lang,
                                    settings.preferFemaleVoice,
                                    settings.ttsSpeechRate,
                                    settings.ttsPitch,
                                    settings.autoSpeakResponses,
                                    wakePhraseInput,
                                    settings.wakePhraseDetectionEnabled,
                                )
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) OnPrimaryGold else TextPrimary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Prefer Natural Female Voice", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text(
                        text = if (femaleVoices.isNotEmpty()) "Detected ${femaleVoices.size} device voices" else "Uses Android TTS default female profile if installed",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Switch(
                    checked = settings.preferFemaleVoice,
                    onCheckedChange = { checked ->
                        onUpdateVoiceSettings(
                            settings.voiceLanguage,
                            checked,
                            settings.ttsSpeechRate,
                            settings.ttsPitch,
                            settings.autoSpeakResponses,
                            wakePhraseInput,
                            settings.wakePhraseDetectionEnabled,
                        )
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Speak AI Replies", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Speak responses automatically after streaming completes", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = settings.autoSpeakResponses,
                    onCheckedChange = { checked ->
                        onUpdateVoiceSettings(
                            settings.voiceLanguage,
                            settings.preferFemaleVoice,
                            settings.ttsSpeechRate,
                            settings.ttsPitch,
                            checked,
                            wakePhraseInput,
                            settings.wakePhraseDetectionEnabled,
                        )
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }

            Text("Speaking Speed (${settings.ttsSpeechRate}x)", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.8f to "Slow", 1.0f to "Normal", 1.2f to "Brisk", 1.4f to "Fast").forEach { (rateVal, label) ->
                    val sel = kotlin.math.abs(settings.ttsSpeechRate - rateVal) < 0.08f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) PrimaryGold else BackgroundBlack)
                            .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(10.dp))
                            .clickable {
                                onUpdateVoiceSettings(
                                    settings.voiceLanguage,
                                    settings.preferFemaleVoice,
                                    rateVal,
                                    settings.ttsPitch,
                                    settings.autoSpeakResponses,
                                    wakePhraseInput,
                                    settings.wakePhraseDetectionEnabled,
                                )
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextPrimary)
                    }
                }
            }

            val voiceChoices = (allVoices.ifEmpty { femaleVoices })
            if (voiceChoices.isNotEmpty()) {
                Text("TTS Voice Option", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (settings.selectedVoiceName.isBlank()) PrimaryGold else BackgroundBlack)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(10.dp))
                            .clickable { onSelectVoice("") }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("Auto", style = MaterialTheme.typography.labelSmall, color = if (settings.selectedVoiceName.isBlank()) OnPrimaryGold else TextPrimary)
                    }
                    voiceChoices.take(10).forEach { vName ->
                        val sel = settings.selectedVoiceName == vName
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) PrimaryGold else BackgroundBlack)
                                .border(1.dp, BorderGraphite, RoundedCornerShape(10.dp))
                                .clickable { onSelectVoice(vName) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(vName.take(26), style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextPrimary)
                        }
                    }
                }
            }
        }

        // Wake Phrase Card (Honest OS Capability Note)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = PrimaryGold)
                Text("Wake Phrase Configuration", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            Text(
                text = "Configure in-app wake phrase ('Hey Raphael' or 'Raphael, wake up'). Background screen-off hotword wake is not enabled without privileged Android system DSP permissions.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hey Raphael", "Raphael, wake up").forEach { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (wakePhraseInput == preset) PrimaryGold else BackgroundBlack)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(999.dp))
                            .clickable {
                                wakePhraseInput = preset
                                onUpdateVoiceSettings(
                                    settings.voiceLanguage,
                                    settings.preferFemaleVoice,
                                    settings.ttsSpeechRate,
                                    settings.ttsPitch,
                                    settings.autoSpeakResponses,
                                    preset,
                                    settings.wakePhraseDetectionEnabled,
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wakePhraseInput == preset) OnPrimaryGold else TextPrimary,
                        )
                    }
                }
            }
            OutlinedTextField(
                value = wakePhraseInput,
                onValueChange = { wakePhraseInput = it },
                label = { Text("Active Wake Phrase") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGold,
                    unfocusedBorderColor = BorderGraphite,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
