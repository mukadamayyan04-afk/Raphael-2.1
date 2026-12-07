package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AiProviderType
import com.example.data.model.PluginConnection
import com.example.data.model.ProviderTelemetry
import com.example.data.model.UiState
import com.example.data.prefs.RaphaelSettings
import com.example.data.repository.RaphaelRepository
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
fun ProvidersScreen(
    settings: RaphaelSettings,
    telemetry: Map<AiProviderType, ProviderTelemetry>,
    onSelectProvider: (AiProviderType) -> Unit,
    onSaveModels: (String, String, String) -> Unit,
    onSaveKeys: (String, String) -> Unit,
    onSaveOptions: (Boolean, Int) -> Unit,
    onTestConnection: (AiProviderType) -> Unit,
) {
    var geminiModel by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var openAiModel by remember(settings.openAiModel) { mutableStateOf(settings.openAiModel) }
    var openRouterModel by remember(settings.openRouterModel) { mutableStateOf(settings.openRouterModel) }
    var openAiKey by remember(settings.openAiApiKey) { mutableStateOf(settings.openAiApiKey) }
    var openRouterKey by remember(settings.openRouterApiKey) { mutableStateOf(settings.openRouterApiKey) }
    var timeoutSec by remember(settings.timeoutSeconds) { mutableFloatStateOf(settings.timeoutSeconds.toFloat()) }

    val geminiModels = listOf(
        "gemini-4-hydrogen",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-4-argon",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Provider Priority: 1. Google Gemini (Firebase AI Logic) • 2. OpenAI • 3. OpenRouter",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        AiProviderType.entries.forEachIndexed { idx, provider ->
            val selected = settings.selectedProvider == provider
            val stats = telemetry[provider]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) PrimaryContainer else SurfaceGraphite)
                    .border(1.dp, if (selected) PrimaryGold else BorderGraphite, RoundedCornerShape(16.dp))
                    .clickable { onSelectProvider(provider) }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${idx + 1}. ${provider.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) PrimaryGold else TextPrimary,
                    )
                    if (selected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Active Provider", tint = PrimaryGold)
                    }
                }
                Text(
                    text = "Status: ${stats?.status ?: "Ready"} • Requests: ${stats?.requestCount ?: 0} • Latency: ${stats?.lastLatencyMs ?: 0}ms • Errors: ${stats?.errorCount ?: 0}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                if (!stats?.lastError.isNullOrBlank()) {
                    Text("Last error: ${stats?.lastError}", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                }

                if (provider == AiProviderType.GEMINI) {
                    Text("Gemini Model (App Check Verified — No API Key Needed)", style = MaterialTheme.typography.labelSmall, color = PrimaryGold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        geminiModels.forEach { m ->
                            val mSel = geminiModel == m
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (mSel) PrimaryGold else BackgroundBlack)
                                    .border(1.dp, BorderGraphite, RoundedCornerShape(999.dp))
                                    .clickable {
                                        geminiModel = m
                                        onSaveModels(m, openAiModel, openRouterModel)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(m, style = MaterialTheme.typography.labelSmall, color = if (mSel) OnPrimaryGold else TextPrimary)
                            }
                        }
                    }
                } else if (provider == AiProviderType.OPENAI) {
                    OutlinedTextField(
                        value = openAiKey,
                        onValueChange = { openAiKey = it },
                        label = { Text("Optional OpenAI API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = openAiModel,
                        onValueChange = { openAiModel = it },
                        label = { Text("OpenAI Model ID") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = openRouterKey,
                        onValueChange = { openRouterKey = it },
                        label = { Text("Optional OpenRouter API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = openRouterModel,
                        onValueChange = { openRouterModel = it },
                        label = { Text("OpenRouter Model ID") },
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSaveKeys(openAiKey, openRouterKey)
                            onSaveModels(geminiModel, openAiModel, openRouterModel)
                            onTestConnection(provider)
                        },
                        modifier = Modifier.testTag("test_provider_${provider.name}"),
                    ) {
                        Text("Test Connection", color = PrimaryGold)
                    }
                    if (provider != AiProviderType.GEMINI) {
                        Button(
                            onClick = {
                                onSaveKeys(openAiKey, openRouterKey)
                                onSaveModels(geminiModel, openAiModel, openRouterModel)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Failover & Timeout Policy", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatic Provider Fallback", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Fail over to Gemini if secondary provider fails", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = settings.providerFallbackEnabled,
                    onCheckedChange = { onSaveOptions(it, timeoutSec.toInt()) },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            Text("Primary Timeout: ${timeoutSec.toInt()}s", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Slider(
                value = timeoutSec,
                onValueChange = { timeoutSec = it },
                onValueChangeFinished = { onSaveOptions(settings.providerFallbackEnabled, timeoutSec.toInt()) },
                valueRange = 10f..45f,
                colors = SliderDefaults.colors(thumbColor = PrimaryGold, activeTrackColor = PrimaryGold),
            )
        }
    }
}

@Composable
fun PluginsScreen(
    pluginsState: UiState<List<PluginConnection>>,
    onTestAndConnect: (PluginConnection, String) -> Unit,
    onDisconnect: (PluginConnection) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("All") }
    var selectedCategory by remember { mutableStateOf("All") }
    var inspectingPlugin by remember { mutableStateOf<PluginConnection?>(null) }

    val categories = remember {
        listOf("All") + RaphaelRepository.DEFAULT_PLUGINS.map { it.category }.distinct()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            placeholder = { Text("Search plugins & connectors...", color = TextSecondary) },
            shape = RoundedCornerShape(999.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceGraphite,
                unfocusedContainerColor = SurfaceGraphite,
                focusedBorderColor = PrimaryGold,
                unfocusedBorderColor = BorderGraphite,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Connected", "Available").forEach { tab ->
                val sel = filterTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) PrimaryGold else SurfaceGraphite)
                        .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { filterTab = tab }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(tab, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextSecondary)
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                val sel = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) SurfaceGraphite else BackgroundBlack)
                        .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(cat, style = MaterialTheme.typography.labelSmall, color = if (sel) PrimaryGold else TextSecondary)
                }
            }
        }

        when (pluginsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryGold)
            }
            is UiState.Error -> Text(pluginsState.message, color = ErrorRed)
            is UiState.Success -> {
                val filtered = pluginsState.data.filter { p ->
                    val tabOk = when (filterTab) {
                        "Connected" -> p.connected
                        "Available" -> !p.connected
                        else -> true
                    }
                    val catOk = selectedCategory == "All" || p.category == selectedCategory
                    val qOk = search.isBlank() ||
                        p.name.contains(search, ignoreCase = true) ||
                        p.category.contains(search, ignoreCase = true)
                    tabOk && catOk && qOk
                }

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.pluginKey }) { plugin ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceGraphite)
                                .border(1.dp, if (plugin.connected) SuccessGreen.copy(alpha = 0.5f) else BorderGraphite, RoundedCornerShape(14.dp))
                                .clickable { inspectingPlugin = plugin }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(plugin.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (plugin.connected) "CONNECTED" else "AVAILABLE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (plugin.connected) SuccessGreen else AmberAccent,
                                )
                            }
                            Text(plugin.category, style = MaterialTheme.typography.labelSmall, color = PrimaryGold)
                            Text(plugin.statusMessage, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }

    inspectingPlugin?.let { plugin ->
        val descriptor = RaphaelRepository.DEFAULT_PLUGINS.firstOrNull { it.key == plugin.pluginKey }
        var credential by remember(plugin.pluginKey) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { inspectingPlugin = null },
            containerColor = SurfaceGraphite,
            title = { Text("${plugin.name} Connector", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(descriptor?.description ?: plugin.permissionsSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Text("Auth: ${descriptor?.authMode ?: "Token"}", style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                    Text("Permissions: ${plugin.permissionsSummary}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Status: ${plugin.statusMessage}", style = MaterialTheme.typography.bodySmall, color = if (plugin.connected) SuccessGreen else TextSecondary)
                    OutlinedTextField(
                        value = credential,
                        onValueChange = { credential = it },
                        label = {
                            Text(
                                when (plugin.pluginKey) {
                                    "web_search" -> "No token needed (leave blank)"
                                    "discord" -> "Discord Webhook URL"
                                    "database_connector" -> "HTTPS REST Endpoint URL"
                                    else -> "API Token / Credential"
                                }
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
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
                    onTestAndConnect(plugin, credential)
                    inspectingPlugin = null
                }) { Text(if (plugin.connected) "Re-Test" else "Test & Connect", color = PrimaryGold) }
            },
            dismissButton = {
                Row {
                    if (plugin.connected) {
                        TextButton(onClick = {
                            onDisconnect(plugin)
                            inspectingPlugin = null
                        }) { Text("Disconnect", color = ErrorRed) }
                    }
                    TextButton(onClick = { inspectingPlugin = null }) { Text("Close", color = TextSecondary) }
                }
            },
        )
    }
}
