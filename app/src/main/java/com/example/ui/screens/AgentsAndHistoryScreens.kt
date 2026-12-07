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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.data.model.AgentRun
import com.example.data.model.AgentType
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.ui.components.MarkdownText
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
fun ChatHistoryScreen(
    conversationsState: UiState<List<Conversation>>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onSelectConversation: (String) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onToggleArchive: (Conversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onLoadMore: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Conversation?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            placeholder = { Text("Filter conversations...", color = TextSecondary) },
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
            listOf(false to "Active", true to "Archived").forEach { (arch, label) ->
                val selected = showArchived == arch
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) PrimaryGold else SurfaceGraphite)
                        .border(1.dp, if (selected) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { showArchived = arch }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) OnPrimaryGold else TextSecondary)
                }
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryGold)
                }
            }
            is UiState.Error -> {
                Text(conversationsState.message, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
            }
            is UiState.Success -> {
                val filtered = conversationsState.data.filter { conv ->
                    conv.archived == showArchived &&
                        (searchQuery.isBlank() ||
                            conv.title.contains(searchQuery, ignoreCase = true) ||
                            conv.lastMessagePreview.contains(searchQuery, ignoreCase = true))
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (showArchived) "No archived conversations" else "No active conversations yet",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceGraphite)
                                    .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                                    .clickable { onSelectConversation(conv.id) }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = conv.lastMessagePreview.ifBlank { "Empty session" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${conv.providerUsed} • ${conv.messageCount} messages",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryGold,
                                    )
                                }
                                IconButton(onClick = {
                                    renameTarget = conv
                                    renameValue = conv.title
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename conversation", tint = TextSecondary)
                                }
                                IconButton(onClick = { onToggleArchive(conv) }) {
                                    Icon(
                                        imageVector = if (conv.archived) Icons.Default.Unarchive else Icons.Default.Archive,
                                        contentDescription = if (conv.archived) "Unarchive" else "Archive",
                                        tint = TextSecondary,
                                    )
                                }
                                IconButton(onClick = { deleteTarget = conv }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete conversation", tint = ErrorRed)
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
                                    Text(if (isLoadingMore) "Loading..." else "Load More (26/page)", color = PrimaryGold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = SurfaceGraphite,
            title = { Text("Rename Conversation", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGold,
                        unfocusedBorderColor = BorderGraphite,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = renameTarget
                    if (target != null && renameValue.isNotBlank()) {
                        onRenameConversation(target.id, renameValue)
                    }
                    renameTarget = null
                }) { Text("Save", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceGraphite,
            title = { Text("Delete Conversation?", color = TextPrimary) },
            text = { Text("This permanently removes '${deleteTarget?.title}' and its messages.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget?.let { onDeleteConversation(it.id) }
                    deleteTarget = null
                }) { Text("Delete", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}

@Composable
fun AgentsScreen(
    agentRunsState: UiState<List<AgentRun>>,
    isExecuting: Boolean,
    onRunAgent: (AgentType, String) -> Unit,
    onCancelAgent: () -> Unit,
) {
    var selectedAgent by remember { mutableStateOf(AgentType.GENERAL) }
    var taskInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AgentType.entries.forEach { agent ->
                val selected = selectedAgent == agent
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) PrimaryGold else SurfaceGraphite)
                        .border(1.dp, if (selected) PrimaryGold else BorderGraphite, RoundedCornerShape(999.dp))
                        .clickable { selectedAgent = agent }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = agent.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) OnPrimaryGold else TextPrimary,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(selectedAgent.title, style = MaterialTheme.typography.titleMedium, color = PrimaryGold)
            Text(selectedAgent.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            OutlinedTextField(
                value = taskInput,
                onValueChange = { taskInput = it },
                placeholder = { Text("Describe the task for ${selectedAgent.title}...", color = TextSecondary) },
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGold,
                    unfocusedBorderColor = BorderGraphite,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val prompt = taskInput.trim()
                        if (prompt.isNotEmpty()) {
                            taskInput = ""
                            onRunAgent(selectedAgent, prompt)
                        }
                    },
                    enabled = !isExecuting && taskInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
                    modifier = Modifier.weight(1f).testTag("run_agent_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isExecuting) "Executing..." else "Execute Agent")
                }
                if (isExecuting) {
                    OutlinedButton(onClick = onCancelAgent) {
                        Icon(Icons.Default.Cancel, contentDescription = "Cancel", tint = ErrorRed)
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel", color = ErrorRed)
                    }
                }
            }
        }

        Text("Execution History", style = MaterialTheme.typography.labelMedium, color = TextSecondary)

        when (agentRunsState) {
            is UiState.Loading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryGold)
            }
            is UiState.Error -> Text(agentRunsState.message, color = ErrorRed)
            is UiState.Success -> {
                if (agentRunsState.data.isEmpty()) {
                    Text("No agent executions yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(agentRunsState.data, key = { it.id }) { run ->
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
                                    Text(run.agentType, style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
                                    Text(
                                        text = run.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (run.status) {
                                            "COMPLETED" -> SuccessGreen
                                            "FAILED" -> ErrorRed
                                            else -> AmberAccent
                                        },
                                    )
                                }
                                Text(run.taskInput, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (run.output.isNotBlank()) {
                                    MarkdownText(markdown = run.output)
                                } else if (!run.errorMessage.isNullOrBlank()) {
                                    Text(run.errorMessage, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
