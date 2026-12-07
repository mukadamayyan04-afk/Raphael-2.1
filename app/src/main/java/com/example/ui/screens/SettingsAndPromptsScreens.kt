package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomPrompt
import com.example.data.model.UiState
import com.example.data.prefs.RaphaelSettings
import com.example.ui.components.RaphaelRoute
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnPrimaryGold
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CustomPromptsScreen(
    promptsState: UiState<List<CustomPrompt>>,
    onCreatePrompt: (String, String, String) -> Unit,
    onToggleActive: (CustomPrompt) -> Unit,
    onDeletePrompt: (String) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BackgroundBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = PrimaryGold,
                contentColor = OnPrimaryGold,
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Custom Prompt")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            when (promptsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryGold)
                }
                is UiState.Error -> Text(promptsState.message, color = ErrorRed)
                is UiState.Success -> {
                    if (promptsState.data.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No custom prompts yet. Active prompts shape RAPHAEL's behavior.", color = TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(promptsState.data, key = { it.id }) { prompt ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceGraphite)
                                        .border(1.dp, if (prompt.active) PrimaryGold.copy(alpha = 0.6f) else BorderGraphite, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prompt.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(prompt.category, style = MaterialTheme.typography.labelSmall, color = PrimaryGold)
                                        }
                                        Switch(
                                            checked = prompt.active,
                                            onCheckedChange = { onToggleActive(prompt) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                                        )
                                        IconButton(onClick = { onDeletePrompt(prompt.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete prompt", tint = ErrorRed)
                                        }
                                    }
                                    Text(prompt.promptText, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Engineering") }
        var promptText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = SurfaceGraphite,
            title = { Text("New Custom Prompt", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Prompt Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        label = { Text("System Instruction") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank() && promptText.isNotBlank()) {
                        onCreatePrompt(title, promptText, category)
                        showAdd = false
                    }
                }) { Text("Save", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}

@Composable
fun FeaturesScreen(
    settings: RaphaelSettings,
    onUpdateFeatureFlags: (Boolean, Boolean, Boolean, Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FeatureToggleCard(
            title = "Voice Assistant Module",
            subtitle = "Speech-to-text, natural female TTS, and waveform HUD",
            checked = settings.featureVoiceEnabled,
            onToggle = {
                onUpdateFeatureFlags(it, settings.featureAgentsEnabled, settings.featurePluginsEnabled, settings.featureAutomationEnabled)
            },
        )
        FeatureToggleCard(
            title = "Specialized AI Agents",
            subtitle = "General, Research, Coding, File, Task, Android, Automation agents",
            checked = settings.featureAgentsEnabled,
            onToggle = {
                onUpdateFeatureFlags(settings.featureVoiceEnabled, it, settings.featurePluginsEnabled, settings.featureAutomationEnabled)
            },
        )
        FeatureToggleCard(
            title = "Plugins & Connectors",
            subtitle = "External API connectors (GitHub, Web Search, Slack, Notion, etc.)",
            checked = settings.featurePluginsEnabled,
            onToggle = {
                onUpdateFeatureFlags(settings.featureVoiceEnabled, settings.featureAgentsEnabled, it, settings.featureAutomationEnabled)
            },
        )
        FeatureToggleCard(
            title = "Tasks & Automation Engine",
            subtitle = "Trigger-action rules with confirmation safeguards",
            checked = settings.featureAutomationEnabled,
            onToggle = {
                onUpdateFeatureFlags(settings.featureVoiceEnabled, settings.featureAgentsEnabled, settings.featurePluginsEnabled, it)
            },
        )
    }
}

@Composable
private fun FeatureToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceGraphite)
            .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
        )
    }
}

@Composable
fun SettingsScreen(
    settings: RaphaelSettings,
    userName: String,
    userEmail: String,
    isGuestSession: Boolean,
    onUpdateAppearanceAndPerformance: (Boolean, Boolean, Int) -> Unit,
    onUpdateOrchestratorControls: (Int, Boolean) -> Unit,
    onNavigateRoute: (RaphaelRoute) -> Unit,
    onUpgradeToGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    var pageSizeFloat by remember(settings.pageSize) { mutableFloatStateOf(settings.pageSize.toFloat()) }
    var concurrencyFloat by remember(settings.maxConcurrentTasks) {
        mutableFloatStateOf(settings.maxConcurrentTasks.toFloat())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Account & Security Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Account & Security", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text(
                text = if (isGuestSession) "Guest Operator (Local Persistent Storage)" else userName.ifBlank { "RAPHAEL Operator" },
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            if (!isGuestSession && userEmail.isNotBlank()) {
                Text(userEmail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(
                text = if (isGuestSession) {
                    "Local Vault Active • Upgrade to Google anytime to preserve and sync your chats, tasks & memories"
                } else {
                    "Authenticated via Google Sign-In • App Check Active"
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            if (isGuestSession) {
                OutlinedButton(
                    onClick = onUpgradeToGoogle,
                    modifier = Modifier.fillMaxWidth().testTag("settings_upgrade_google"),
                ) {
                    Text("Upgrade Guest Account with Google", color = PrimaryGold)
                }
            }
        }

        // Appearance & Hologram Performance
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Hologram & Performance", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("High-Detail 3D Hologram", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Disable on battery saver for lighter GPU load", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = settings.hologramHighDetail,
                    onCheckedChange = {
                        onUpdateAppearanceAndPerformance(it, settings.hologramShowParticles, pageSizeFloat.toInt())
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Orbital Energy Particles", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.hologramShowParticles,
                    onCheckedChange = {
                        onUpdateAppearanceAndPerformance(settings.hologramHighDetail, it, pageSizeFloat.toInt())
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            Text("List Page Size: ${pageSizeFloat.toInt()} items (default 26)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Slider(
                value = pageSizeFloat,
                onValueChange = { pageSizeFloat = it },
                onValueChangeFinished = {
                    onUpdateAppearanceAndPerformance(settings.hologramHighDetail, settings.hologramShowParticles, pageSizeFloat.toInt())
                },
                valueRange = 10f..60f,
                colors = SliderDefaults.colors(thumbColor = PrimaryGold, activeTrackColor = PrimaryGold),
            )
            Text(
                "Parallel Orchestrator Concurrency: ${concurrencyFloat.toInt()} tasks (default 5, max 10)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Slider(
                value = concurrencyFloat,
                onValueChange = { concurrencyFloat = it },
                onValueChangeFinished = {
                    onUpdateOrchestratorControls(concurrencyFloat.toInt(), settings.continuousModeEnabled)
                },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(thumbColor = PrimaryGold, activeTrackColor = PrimaryGold),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Continuous Task Mode", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.continuousModeEnabled,
                    onCheckedChange = {
                        onUpdateOrchestratorControls(concurrencyFloat.toInt(), it)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
        }

        // Settings Subsections Navigation
        val shortcuts = listOf(
            RaphaelRoute.INTELLIGENCE to "Emotional Intelligence & Personality Engine",
            RaphaelRoute.API_HUB to "Universal API Hub & Credentials Vault",
            RaphaelRoute.CONTINUOUS_MODE to "Continuous Task Mode",
            RaphaelRoute.PROVIDERS to "Provider Settings (Gemini / OpenAI / OpenRouter)",
            RaphaelRoute.PLUGINS to "Plugin Settings & Connectors",
            RaphaelRoute.VOICE to "Language & Voice Settings",
            RaphaelRoute.PERMISSIONS to "Notifications, Privacy & Permissions",
            RaphaelRoute.FEATURES to "Feature Configuration",
            RaphaelRoute.PROMPTS to "Custom Prompt Center",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp)),
        ) {
            shortcuts.forEach { (route, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateRoute(route) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Icon(route.icon, contentDescription = label, tint = PrimaryGold)
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign out", tint = PrimaryGold)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text(if (isGuestSession) "Exit Guest Session" else "Sign Out of RAPHAEL", color = PrimaryGold)
        }
        OutlinedButton(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.fillMaxWidth().testTag("delete_account_button"),
        ) {
            Icon(Icons.Default.Delete, contentDescription = "Delete account", tint = ErrorRed)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text(if (isGuestSession) "Erase All Guest Data" else "Delete Account & Erase Data", color = ErrorRed)
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SurfaceGraphite,
            title = {
                Text(
                    text = if (isGuestSession) "Erase All Guest Data?" else "Delete Account & Data?",
                    color = ErrorRed,
                )
            },
            text = {
                Text(
                    text = if (isGuestSession) {
                        "This permanently deletes all local guest conversations, tasks, memories, and automations from this device."
                    } else {
                        "This permanently deletes your cloud conversations, tasks, memories, automations, and Firebase Auth account."
                    },
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteAccount()
                }) { Text("Erase Permanently", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}
