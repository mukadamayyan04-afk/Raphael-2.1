package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.EmotionCategory
import com.example.data.model.HumorPreference
import com.example.data.model.PersonalityProfile
import com.example.data.model.ResponseLength
import com.example.data.model.VoiceLanguage
import com.example.data.orchestrator.ContinuousObjectiveState
import com.example.data.orchestrator.ContinuousPhaseStatus
import com.example.data.prefs.RaphaelSettings
import com.example.ui.components.MarkdownText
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

@Composable
fun EmotionalPersonalityScreen(
    settings: RaphaelSettings,
    currentEmotion: EmotionAnalysisResult,
    onUpdateEi: (Boolean, Boolean, Boolean, String) -> Unit,
    onUpdatePersonality: (PersonalityProfile, ResponseLength, HumorPreference) -> Unit,
    onUpdateLanguage: (VoiceLanguage) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Emotional Intelligence Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Emotional Intelligence Engine", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text(
                text = "Analyzes conversational tone cues to adapt communication gently. Never diagnoses conditions, never claims certainty about inner feelings, and never stores emotional inferences into memory automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Enable Tone Adaptation", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.eiEnabled,
                    onCheckedChange = {
                        onUpdateEi(it, settings.eiShowTransparency, settings.eiMoodCheckInEnabled, settings.lastMoodCheckIn)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Show Tone Transparency Badge", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.eiShowTransparency,
                    onCheckedChange = {
                        onUpdateEi(settings.eiEnabled, it, settings.eiMoodCheckInEnabled, settings.lastMoodCheckIn)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Optional Mood Check-In", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.eiMoodCheckInEnabled,
                    onCheckedChange = {
                        onUpdateEi(settings.eiEnabled, settings.eiShowTransparency, it, settings.lastMoodCheckIn)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }

            if (settings.eiMoodCheckInEnabled) {
                Text("Current Check-In Signal:", style = MaterialTheme.typography.labelSmall, color = PrimaryGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EmotionCategory.entries.forEach { cat ->
                        val sel = settings.lastMoodCheckIn.equals(cat.label, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) PrimaryGold else BackgroundBlack)
                                .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                                .clickable {
                                    onUpdateEi(settings.eiEnabled, settings.eiShowTransparency, true, cat.label)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(cat.label, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextPrimary)
                        }
                    }
                }
            }

            Text(
                text = "Latest Cue: ${currentEmotion.detectedCategory.label} (${currentEmotion.confidenceLabel})",
                style = MaterialTheme.typography.labelSmall,
                color = AmberAccent,
            )
        }

        // Personality Engine Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("RAPHAEL Personality Profile", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text(
                text = "Epistemic honesty always overrides flattery across all 5 personality profiles.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            PersonalityProfile.entries.forEach { profile ->
                val sel = settings.personalityProfile == profile
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) PrimaryContainer else BackgroundBlack)
                        .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(12.dp))
                        .clickable { onUpdatePersonality(profile, settings.responseLength, settings.humorPreference) }
                        .padding(12.dp),
                ) {
                    Text(profile.label, style = MaterialTheme.typography.titleSmall, color = if (sel) PrimaryGold else TextPrimary)
                    Text(profile.directive, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }

            Text("Response Length", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ResponseLength.entries.forEach { len ->
                    val sel = settings.responseLength == len
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) PrimaryGold else BackgroundBlack)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(10.dp))
                            .clickable { onUpdatePersonality(settings.personalityProfile, len, settings.humorPreference) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(len.label, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextPrimary)
                    }
                }
            }

            Text("Humor Preference", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                HumorPreference.entries.forEach { hum ->
                    val sel = settings.humorPreference == hum
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) PrimaryGold else BackgroundBlack)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(10.dp))
                            .clickable { onUpdatePersonality(settings.personalityProfile, settings.responseLength, hum) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(hum.label, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextPrimary)
                    }
                }
            }

            Text("Assistant Language", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceLanguage.entries.forEach { lang ->
                    val sel = settings.voiceLanguage == lang
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) PrimaryGold else BackgroundBlack)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(10.dp))
                            .clickable { onUpdateLanguage(lang) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(lang.label, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun ContinuousTaskScreen(
    continuousState: ContinuousObjectiveState?,
    onStartObjective: (String) -> Unit,
    onApproveGate: () -> Unit,
    onCancelObjective: () -> Unit,
) {
    var objectiveInput by remember { mutableStateOf("Complete a technical security, API health, and performance audit of my app.") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Continuous Task Mode executes bounded multi-phase workflows with safety approval gates and full user cancellation.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        OutlinedTextField(
            value = objectiveInput,
            onValueChange = { objectiveInput = it },
            label = { Text("High-Level Objective") },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceGraphite,
                unfocusedContainerColor = SurfaceGraphite,
                focusedBorderColor = PrimaryGold,
                unfocusedBorderColor = BorderGraphite,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth().testTag("continuous_objective_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onStartObjective(objectiveInput) },
                enabled = objectiveInput.isNotBlank() && continuousState?.isRunning != true,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                modifier = Modifier.weight(1f).testTag("start_continuous_button"),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text(if (continuousState?.isRunning == true) "Running Phases..." else "Launch Bounded Workflow")
            }
            if (continuousState?.isRunning == true || continuousState?.phases?.any { it.status == ContinuousPhaseStatus.AWAITING_APPROVAL } == true) {
                OutlinedButton(onClick = onCancelObjective) {
                    Icon(Icons.Default.Cancel, contentDescription = "Cancel workflow", tint = ErrorRed)
                    Text("Stop", color = ErrorRed)
                }
            }
        }

        continuousState?.let { state ->
            state.phases.forEach { phase ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceGraphite)
                        .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(phase.title, style = MaterialTheme.typography.titleMedium, color = PrimaryGold, modifier = Modifier.weight(1f))
                        Text(
                            text = phase.status.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (phase.status) {
                                ContinuousPhaseStatus.COMPLETED -> SuccessGreen
                                ContinuousPhaseStatus.FAILED, ContinuousPhaseStatus.CANCELLED -> ErrorRed
                                ContinuousPhaseStatus.AWAITING_APPROVAL -> AmberAccent
                                else -> PrimaryGold
                            },
                        )
                    }
                    Text(phase.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (phase.status == ContinuousPhaseStatus.AWAITING_APPROVAL) {
                        Button(
                            onClick = onApproveGate,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                        ) {
                            Text("Approve Final Report Phase")
                        }
                    }
                    if (phase.output.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        MarkdownText(markdown = phase.output)
                    }
                    if (!phase.errorMessage.isNullOrBlank()) {
                        Text(phase.errorMessage, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                    }
                }
            }
        }
    }
}
