package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OrchestratedTaskStatus
import com.example.data.orchestrator.OrchestratedTask
import com.example.data.orchestrator.OrchestrationPlan
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LiveTaskExecutionPanel(
    plan: OrchestrationPlan,
    onApproveTask: (String) -> Unit,
    onRejectTask: (String) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancelTask: (String) -> Unit,
    onRetryFailed: () -> Unit,
    onDismissPlan: () -> Unit,
) {
    var expanded by remember(plan.planId) { mutableStateOf(true) }
    var inspectingTask by remember { mutableStateOf<OrchestratedTask?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceGraphite)
            .border(1.dp, PrimaryGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("live_task_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Orchestrator • ${plan.completedCount}/${plan.totalCount} Done" +
                        if (plan.runningCount > 0) " • ${plan.runningCount} Running" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryGold,
                )
                Text(
                    text = "Pending: ${plan.pendingCount} • Failed: ${plan.failedCount} • Concurrency ≤ ${plan.maxConcurrency}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!plan.isFinished) {
                    IconButton(
                        onClick = if (plan.isPaused) onResume else onPause,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (plan.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (plan.isPaused) "Resume parallel tasks" else "Pause parallel tasks",
                            tint = PrimaryGold,
                        )
                    }
                }
                if (plan.failedCount > 0) {
                    IconButton(onClick = onRetryFailed, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Retry failed tasks", tint = AmberAccent)
                    }
                }
                if (plan.isFinished) {
                    IconButton(onClick = onDismissPlan, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss task panel", tint = TextSecondary)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle task details",
                    tint = TextSecondary,
                )
            }
        }

        LinearProgressIndicator(
            progress = { plan.progressFraction.coerceIn(0f, 1f) },
            color = if (plan.failedCount > 0) AmberAccent else PrimaryGold,
            trackColor = BorderGraphite,
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
        )

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.tasks.forEach { task ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(10.dp))
                            .clickable { inspectingTask = task }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${task.assignedAgent.title}${if (task.targetApiId != null) " • ${task.targetApiId}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryGold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(task.status.label)
                                    if (task.durationMs > 0L) append(" (${task.durationMs}ms)")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (task.status) {
                                    OrchestratedTaskStatus.COMPLETED -> SuccessGreen
                                    OrchestratedTaskStatus.FAILED, OrchestratedTaskStatus.CANCELLED -> ErrorRed
                                    OrchestratedTaskStatus.AWAITING_APPROVAL -> AmberAccent
                                    else -> PrimaryGold
                                },
                            )
                        }
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (task.status == OrchestratedTaskStatus.AWAITING_APPROVAL) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                                Text(task.safetyLevel.label, style = MaterialTheme.typography.labelSmall, color = AmberAccent, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onApproveTask(task.taskId) }) {
                                    Icon(Icons.Default.Check, contentDescription = "Approve", tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Approve", color = SuccessGreen)
                                }
                                TextButton(onClick = { onRejectTask(task.taskId) }) {
                                    Text("Decline", color = ErrorRed)
                                }
                            }
                        } else if (task.status == OrchestratedTaskStatus.RUNNING || task.status == OrchestratedTaskStatus.PENDING) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                OutlinedButton(onClick = { onCancelTask(task.taskId) }) {
                                    Icon(Icons.Default.Cancel, contentDescription = "Cancel task", tint = ErrorRed, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                                }
                            }
                        }
                        if (!task.errorMessage.isNullOrBlank()) {
                            Text(task.errorMessage, style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                        }
                    }
                }
            }
        }
    }

    inspectingTask?.let { task ->
        AlertDialog(
            onDismissRequest = { inspectingTask = null },
            containerColor = SurfaceGraphite,
            title = { Text("${task.assignedAgent.title} (${task.taskId})", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Command: ${task.description}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Safety: ${task.safetyLevel.label}", style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                    Text("Tools: ${task.requiredTools.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    if (task.dependencies.isNotEmpty()) {
                        Text("Depends on: ${task.dependencies.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    if (!task.result.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(BackgroundBlack)
                                .padding(10.dp),
                        ) {
                            Text(task.result.take(1200), style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    } else if (!task.errorMessage.isNullOrBlank()) {
                        Text("Error: ${task.errorMessage}", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingTask = null }) { Text("Close", color = PrimaryGold) }
            },
        )
    }
}
