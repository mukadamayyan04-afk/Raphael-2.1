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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.apihub.ApiAuthType
import com.example.data.apihub.ApiCallLog
import com.example.data.apihub.ApiCatalogEntry
import com.example.data.apihub.ApiCategory
import com.example.data.apihub.ApiHealthMetrics
import com.example.data.apihub.ApiHealthState
import com.example.data.apihub.ApiRegistry
import com.example.data.apihub.ApiTestSuiteReport
import com.example.data.prefs.RaphaelSettings
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnPrimaryGold
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ApiHubScreen(
    settings: RaphaelSettings,
    healthMetrics: Map<String, ApiHealthMetrics>,
    apiLogs: List<ApiCallLog>,
    apiTestReport: ApiTestSuiteReport? = null,
    isTestingAll: Boolean = false,
    onTestAllApis: () -> Unit = {},
    onTestConnection: (ApiCatalogEntry, String, String) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onSaveCredential: (String, String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf("Directory") } // Directory, Working, Failed, Unconfigured, Logs
    var selectedCategory by remember { mutableStateOf<ApiCategory?>(null) }
    var inspectingApi by remember { mutableStateOf<ApiCatalogEntry?>(null) }

    val catalog = ApiRegistry.catalog
    val workingCount = catalog.count { e ->
        e.id !in settings.disabledApiIds && healthMetrics[e.id]?.healthState == ApiHealthState.HEALTHY
    }
    val failedCount = catalog.count { e ->
        val s = healthMetrics[e.id]?.healthState
        e.id !in settings.disabledApiIds && (s == ApiHealthState.ERROR || s == ApiHealthState.RATE_LIMITED)
    }
    val unconfiguredCount = catalog.count { e ->
        e.id !in settings.disabledApiIds && e.requiresAuth && settings.apiCredentials[e.id].isNullOrBlank()
    }
    val disabledCount = catalog.count { it.id in settings.disabledApiIds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "public-apis Hub • ${catalog.size} APIs • 16 Categories",
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryGold,
                )
                Text(
                    text = "Working: $workingCount • Failed: $failedCount • Unconfigured: $unconfiguredCount • Disabled: $disabledCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onTestAllApis,
                enabled = !isTestingAll,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("test_all_apis_button"),
            ) {
                if (isTestingAll) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = OnPrimaryGold)
                    Spacer(Modifier.width(6.dp))
                    Text("Testing...", style = MaterialTheme.typography.labelSmall)
                } else {
                    Text("Test All", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (apiTestReport != null) {
            Text(
                text = "Last Batch Run: ${apiTestReport.working.size} Working, ${apiTestReport.failed.size} Failed, ${apiTestReport.unconfigured.size} Unconfigured, ${apiTestReport.disabled.size} Disabled",
                style = MaterialTheme.typography.labelSmall,
                color = AmberAccent,
                modifier = Modifier.testTag("api_batch_report_banner"),
            )
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            placeholder = { Text("Search weather, crypto, space, books, news...", color = TextSecondary) },
            shape = RoundedCornerShape(999.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceGraphite,
                unfocusedContainerColor = SurfaceGraphite,
                focusedBorderColor = PrimaryGold,
                unfocusedBorderColor = BorderGraphite,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth().testTag("api_hub_search"),
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "Directory" to "Directory (${catalog.size})",
                "Working" to "Working ($workingCount)",
                "Failed" to "Failed ($failedCount)",
                "Unconfigured" to "Unconfigured ($unconfiguredCount)",
                "Logs" to "Logs (${apiLogs.size})",
            ).forEach { (tabId, label) ->
                val sel = activeTab == tabId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) PrimaryGold else SurfaceGraphite)
                        .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { activeTab = tabId }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextSecondary)
                }
            }
        }

        if (activeTab != "Logs") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selectedCategory == null) SurfaceGraphite else BackgroundBlack)
                        .border(1.dp, if (selectedCategory == null) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { selectedCategory = null }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text("All (${catalog.size})", style = MaterialTheme.typography.labelSmall, color = if (selectedCategory == null) PrimaryGold else TextSecondary)
                }
                ApiCategory.entries.forEach { cat ->
                    val sel = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) SurfaceGraphite else BackgroundBlack)
                            .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(cat.displayName, style = MaterialTheme.typography.labelSmall, color = if (sel) PrimaryGold else TextSecondary)
                    }
                }
            }
        }

        when (activeTab) {
            "Logs" -> {
                if (apiLogs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No API calls recorded yet. Tap Test All or an API to test live.", color = TextSecondary)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(apiLogs, key = { it.id }) { log ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceGraphite)
                                    .border(1.dp, BorderGraphite, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.apiName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = when {
                                            log.fromCache -> "CACHED"
                                            log.httpStatus == 0 -> "BLOCKED/ERR"
                                            else -> "HTTP ${log.httpStatus}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.success) SuccessGreen else ErrorRed,
                                    )
                                }
                                Text(
                                    text = "Query: ${log.requestSummary} • ${log.latencyMs}ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                                if (!log.errorMessage.isNullOrBlank()) {
                                    Text(log.errorMessage, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val filtered = ApiRegistry.searchCatalog(search, selectedCategory).filter { entry ->
                    val enabled = entry.id !in settings.disabledApiIds
                    val state = healthMetrics[entry.id]?.healthState ?: ApiHealthState.UNKNOWN
                    val isUnconfigured = entry.requiresAuth && settings.apiCredentials[entry.id].isNullOrBlank()
                    when (activeTab) {
                        "Working" -> enabled && state == ApiHealthState.HEALTHY
                        "Failed" -> enabled && (state == ApiHealthState.ERROR || state == ApiHealthState.RATE_LIMITED)
                        "Unconfigured" -> enabled && (isUnconfigured || state == ApiHealthState.UNCONFIGURED)
                        else -> true
                    }
                }

                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = when (activeTab) {
                                "Working" -> "No APIs verified working yet. Tap 'Test All' to verify live endpoints."
                                "Failed" -> "No failed APIs in the current session."
                                "Unconfigured" -> "All enabled APIs are configured."
                                else -> "No APIs match your search."
                            },
                            color = TextSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filtered, key = { it.id }) { entry ->
                            val enabled = entry.id !in settings.disabledApiIds
                            val isConfigured = !entry.requiresAuth || !settings.apiCredentials[entry.id].isNullOrBlank()
                            val rawState = healthMetrics[entry.id]?.healthState ?: ApiHealthState.UNKNOWN
                            val effectiveState = when {
                                !isConfigured -> ApiHealthState.UNCONFIGURED
                                else -> rawState
                            }
                            val metrics = healthMetrics[entry.id] ?: ApiHealthMetrics(entry.id)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceGraphite)
                                    .border(
                                        1.dp,
                                        when {
                                            !enabled -> BorderGraphite
                                            effectiveState == ApiHealthState.HEALTHY -> SuccessGreen.copy(alpha = 0.55f)
                                            effectiveState == ApiHealthState.ERROR || effectiveState == ApiHealthState.RATE_LIMITED -> ErrorRed.copy(alpha = 0.55f)
                                            else -> BorderGraphite
                                        },
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { inspectingApi = entry }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (enabled) TextPrimary else TextSecondary,
                                        )
                                        Text(
                                            text = if (!enabled) "DISABLED" else effectiveState.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                !enabled -> TextSecondary
                                                effectiveState == ApiHealthState.HEALTHY -> SuccessGreen
                                                effectiveState == ApiHealthState.ERROR || effectiveState == ApiHealthState.RATE_LIMITED -> ErrorRed
                                                else -> AmberAccent
                                            },
                                        )
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { onToggleEnabled(entry.id, it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                                    )
                                }
                                val authBadge = when {
                                    entry.requiresAuth && isConfigured -> "${entry.authType.label} (Configured)"
                                    entry.requiresAuth -> "${entry.authType.label} Required"
                                    entry.authType != ApiAuthType.NONE -> "${entry.authType.label} Optional"
                                    else -> "No Auth"
                                }
                                Text(
                                    text = "${entry.category.displayName} • $authBadge • HTTPS=${if (entry.httpsSupported) "Yes" else "No"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryGold,
                                )
                                Text(
                                    text = entry.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (metrics.totalRequests > 0) {
                                    Text(
                                        text = "HTTP ${metrics.lastHttpStatus} • Requests: ${metrics.totalRequests} • Errors: ${metrics.errorCount} • Latency: ${metrics.lastLatencyMs}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryGold,
                                    )
                                }
                                if (!metrics.lastError.isNullOrBlank()) {
                                    Text(
                                        text = metrics.lastError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ErrorRed,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingApi?.let { entry ->
        val enabled = entry.id !in settings.disabledApiIds
        var testQuery by remember(entry.id) { mutableStateOf(entry.sampleQuery) }
        val savedKey = settings.apiCredentials[entry.id].orEmpty()
        var credInput by remember(entry.id) { mutableStateOf(savedKey) }
        val metrics = healthMetrics[entry.id] ?: ApiHealthMetrics(entry.id)

        AlertDialog(
            onDismissRequest = { inspectingApi = null },
            containerColor = SurfaceGraphite,
            title = { Text(entry.name, color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(entry.description, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Text("Docs: ${entry.docsUrl}", style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                    Text("Rate Limit: ${entry.rateLimitNotes}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Pricing/Free Tier: ${entry.pricingAndFreeTier}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Privacy: ${entry.privacyNotes} • Format: ${entry.responseFormat} • CORS: ${entry.corsInfo}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Enable in Tool Router", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Switch(
                            checked = enabled,
                            onCheckedChange = { onToggleEnabled(entry.id, it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                        )
                    }
                    if (entry.authType != ApiAuthType.NONE) {
                        val reqPrefix = if (entry.requiresAuth) "Required" else "Optional"
                        OutlinedTextField(
                            value = credInput,
                            onValueChange = { credInput = it },
                            label = { Text("$reqPrefix ${entry.authType.label}") },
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
                    OutlinedTextField(
                        value = testQuery,
                        onValueChange = { testQuery = it },
                        label = { Text("Test Query") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    if (!metrics.lastError.isNullOrBlank()) {
                        Text("Last status: ${metrics.lastError}", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (credInput.isNotBlank() && credInput != savedKey) onSaveCredential(entry.id, credInput)
                    onTestConnection(entry, testQuery, credInput)
                    inspectingApi = null
                }) { Text("Test Live", color = PrimaryGold) }
            },
            dismissButton = {
                Row {
                    if (entry.authType != ApiAuthType.NONE && savedKey.isNotBlank()) {
                        TextButton(onClick = {
                            credInput = ""
                            onSaveCredential(entry.id, "")
                        }) {
                            Text("Clear Key", color = ErrorRed)
                        }
                    }
                    if (entry.authType != ApiAuthType.NONE && credInput.isNotBlank()) {
                        TextButton(onClick = { onSaveCredential(entry.id, credInput) }) {
                            Text("Save Key", color = TextPrimary)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = { inspectingApi = null }) { Text("Close", color = TextSecondary) }
                }
            },
        )
    }
}
