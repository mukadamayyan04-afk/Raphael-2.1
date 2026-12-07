package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.android.CapturedNotification
import com.example.android.PermissionStatusSnapshot
import com.example.data.model.ActivityLog
import com.example.data.model.BackgroundJob
import com.example.data.model.DeviceDiagnostics
import com.example.data.model.UiState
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
fun PermissionsScreen(
    snapshot: PermissionStatusSnapshot,
    diagnostics: DeviceDiagnostics,
    settings: RaphaelSettings,
    capturedNotifications: List<CapturedNotification>,
    onRefresh: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onStartTimer: (Int, String) -> Unit,
    onUpdateNotificationPrivacy: (Boolean, Boolean, String) -> Unit,
) {
    LaunchedEffect(Unit) { onRefresh() }

    var pendingPermissionRationale by remember { mutableStateOf<Pair<String, String>?>(null) }
    var allowedAppsText by remember(settings.allowedNotificationApps) { mutableStateOf(settings.allowedNotificationApps) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onRefresh() },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Real Device Diagnostics Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Android Device Diagnostics", style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
                TextButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = PrimaryGold)
                }
            }
            Text("Device: ${diagnostics.manufacturer} ${diagnostics.deviceModel}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text("OS: Android ${diagnostics.androidVersion} (API ${diagnostics.sdkInt})", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                text = "Network: ${diagnostics.networkType} (${if (diagnostics.networkConnected) "Online" else "Offline"}) • Battery: ${if (diagnostics.batteryPercent >= 0) "${diagnostics.batteryPercent}%" else "N/A"}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Text("Memory: ${diagnostics.availableRamMb} MB free / ${diagnostics.totalRamMb} MB total", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        // Permission Rows
        PermissionRowCard(
            title = "Microphone (Voice & Dictation)",
            description = "Needed only when tapping Microphone or Voice Assistant.",
            granted = snapshot.microphoneGranted,
            onRequest = {
                pendingPermissionRationale = Manifest.permission.RECORD_AUDIO to
                    "RAPHAEL uses your microphone solely during active voice input."
            },
        )
        PermissionRowCard(
            title = "Camera (Optional Visual Capture)",
            description = "Photo Picker requires zero permissions; Camera is needed only for direct capture.",
            granted = snapshot.cameraGranted,
            onRequest = {
                pendingPermissionRationale = Manifest.permission.CAMERA to
                    "Grant Camera permission only if you want direct camera capture."
            },
        )
        PermissionRowCard(
            title = "Contacts (Read-Only Assistant Lookup)",
            description = "Used only when explicitly looking up contact details.",
            granted = snapshot.contactsGranted,
            onRequest = {
                pendingPermissionRationale = Manifest.permission.READ_CONTACTS to
                    "Contacts permission is used only when you ask RAPHAEL to look up a contact."
            },
        )
        PermissionRowCard(
            title = "Calendar (Schedule Context)",
            description = "Read schedule context; creating events uses Android's zero-permission Calendar Intent.",
            granted = snapshot.calendarGranted,
            onRequest = {
                pendingPermissionRationale = Manifest.permission.READ_CALENDAR to
                    "Calendar permission lets RAPHAEL read upcoming events upon your request."
            },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionRowCard(
                title = "Post Notifications",
                description = "Allows RAPHAEL to post local task & reminder alerts.",
                granted = snapshot.notificationsGranted,
                onRequest = {
                    pendingPermissionRationale = Manifest.permission.POST_NOTIFICATIONS to
                        "Needed to show task reminders on Android 13+."
                },
            )
        }

        // Notification Listener Access Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notification Listener Access", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = if (snapshot.notificationListenerGranted) "GRANTED" else "NOT GRANTED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snapshot.notificationListenerGranted) SuccessGreen else AmberAccent,
                )
            }
            Text(
                text = "Explain before enabling: Android Notification Access lets RAPHAEL read incoming notifications from only your selected apps. Private/lockscreen notifications can be redacted automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Enable Announcements", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.notificationAnnounceEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPrivacy(
                            settings.privacyRedactSensitiveNotifications,
                            it,
                            allowedAppsText,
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
                Text("Redact Sensitive Notifications", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = settings.privacyRedactSensitiveNotifications,
                    onCheckedChange = {
                        onUpdateNotificationPrivacy(it, settings.notificationAnnounceEnabled, allowedAppsText)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                )
            }
            OutlinedTextField(
                value = allowedAppsText,
                onValueChange = { allowedAppsText = it },
                label = { Text("Allowed App Packages (comma-separated)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGold,
                    unfocusedBorderColor = BorderGraphite,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenNotificationListenerSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                ) {
                    Text(if (snapshot.notificationListenerGranted) "Manage Access" else "Grant Access")
                }
                OutlinedButton(
                    onClick = {
                        onUpdateNotificationPrivacy(
                            settings.privacyRedactSensitiveNotifications,
                            settings.notificationAnnounceEnabled,
                            allowedAppsText,
                        )
                    },
                ) {
                    Text("Save Apps", color = PrimaryGold)
                }
            }
            if (snapshot.notificationListenerGranted && capturedNotifications.isNotEmpty()) {
                Text("Recent Captured (${capturedNotifications.size})", style = MaterialTheme.typography.labelSmall, color = PrimaryGold)
                capturedNotifications.take(3).forEach { notif ->
                    Text("• ${notif.title}: ${notif.text}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        // Quick Supported Android Action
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
            Column(modifier = Modifier.weight(1f)) {
                Text("Supported Android Actions", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Test Clock Timer (5 min) or manage system permissions", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onStartTimer(300, "RAPHAEL Focus Timer") }) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = PrimaryGold)
                    Spacer(Modifier.width(4.dp))
                    Text("5m", color = PrimaryGold)
                }
                OutlinedButton(onClick = onOpenAppSettings) {
                    Text("System", color = TextPrimary)
                }
            }
        }
    }

    pendingPermissionRationale?.let { (perm, rationale) ->
        AlertDialog(
            onDismissRequest = { pendingPermissionRationale = null },
            containerColor = SurfaceGraphite,
            title = { Text("Permission Rationale", color = PrimaryGold) },
            text = { Text(rationale, color = TextPrimary) },
            confirmButton = {
                TextButton(onClick = {
                    pendingPermissionRationale = null
                    permLauncher.launch(perm)
                }) { Text("Continue", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermissionRationale = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceGraphite)
            .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (granted) {
            Text("GRANTED", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
        } else {
            OutlinedButton(onClick = onRequest) {
                Text("Grant", color = PrimaryGold)
            }
        }
    }
}

@Composable
fun ActivityLogsScreen(
    logsState: UiState<List<ActivityLog>>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    var categoryFilter by remember { mutableStateOf("ALL") }
    val categories = listOf("ALL", "AI_REQUEST", "AGENT", "PLUGIN", "AUTOMATION", "ANDROID_ACTION", "ERROR")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                val sel = categoryFilter == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) PrimaryGold else SurfaceGraphite)
                        .border(1.dp, if (sel) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { categoryFilter = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(cat, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextSecondary)
                }
            }
        }

        when (logsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryGold)
            }
            is UiState.Error -> Text(logsState.message, color = ErrorRed)
            is UiState.Success -> {
                val filtered = logsState.data.filter { categoryFilter == "ALL" || it.category == categoryFilter }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No activity logs recorded.", color = TextSecondary)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { log ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceGraphite)
                                    .border(1.dp, BorderGraphite, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(log.category, style = MaterialTheme.typography.labelSmall, color = PrimaryGold)
                                    Text(
                                        text = log.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.status == "FAILED") ErrorRed else SuccessGreen,
                                    )
                                }
                                Text(log.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (log.detail.isNotBlank()) {
                                    Text(log.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                        if (hasMore) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !isLoadingMore,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (isLoadingMore) "Loading..." else "Load More Logs (26/page)", color = PrimaryGold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackgroundJobsScreen(
    jobsState: UiState<List<BackgroundJob>>,
    onEnqueueJob: (String, String) -> Unit,
    onRetryJob: (BackgroundJob) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onEnqueueJob("Device Diagnostics Snapshot", "DIAGNOSTICS_SNAPSHOT") },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Diagnostics Job")
            }
            OutlinedButton(
                onClick = { onEnqueueJob("AI Provider Health Check", "AI_HEALTH_CHECK") },
            ) {
                Text("AI Health Job", color = PrimaryGold)
            }
        }

        when (jobsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryGold)
            }
            is UiState.Error -> Text(jobsState.message, color = ErrorRed)
            is UiState.Success -> {
                if (jobsState.data.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No background jobs queued.", color = TextSecondary)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(jobsState.data, key = { it.id }) { job ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceGraphite)
                                    .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(job.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = job.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (job.status) {
                                            "COMPLETED" -> SuccessGreen
                                            "FAILED" -> ErrorRed
                                            else -> PrimaryGold
                                        },
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (job.progress / 100f).coerceIn(0f, 1f) },
                                    color = if (job.status == "FAILED") ErrorRed else PrimaryGold,
                                    trackColor = BorderGraphite,
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                )
                                Text(job.resultSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                if (!job.errorMessage.isNullOrBlank()) {
                                    Text(job.errorMessage, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                }
                                if (job.status == "FAILED") {
                                    OutlinedButton(onClick = { onRetryJob(job) }) {
                                        Text("Retry Job", color = PrimaryGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
