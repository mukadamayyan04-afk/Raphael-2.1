package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationRule
import com.example.data.model.MemoryItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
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
fun TasksScreen(
    tasksState: UiState<List<TaskItem>>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onCreateTask: (String, String, String, Long, Boolean) -> Unit,
    onToggleComplete: (TaskItem) -> Unit,
    onEditTask: (TaskItem, String, String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddToCalendar: (TaskItem) -> Unit,
    onLoadMore: () -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }

    Scaffold(
        containerColor = BackgroundBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = PrimaryGold,
                contentColor = OnPrimaryGold,
                modifier = Modifier.testTag("add_task_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Task")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            when (tasksState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryGold)
                }
                is UiState.Error -> Text(tasksState.message, color = ErrorRed)
                is UiState.Success -> {
                    if (tasksState.data.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No tasks yet. Tap + to create one.", color = TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(tasksState.data, key = { it.id }) { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceGraphite)
                                        .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = task.completed,
                                        onCheckedChange = { onToggleComplete(task) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = PrimaryGold,
                                            checkmarkColor = OnPrimaryGold,
                                            uncheckedColor = TextSecondary,
                                        ),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else null
                                            ),
                                            color = if (task.completed) TextSecondary else TextPrimary,
                                        )
                                        if (task.notes.isNotBlank()) {
                                            Text(task.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                        Text(
                                            text = "${task.priority}${if (task.reminderEnabled) " • Reminder ON" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (task.priority == "CRITICAL" || task.priority == "HIGH") AmberAccent else PrimaryGold,
                                        )
                                    }
                                    IconButton(onClick = { onAddToCalendar(task) }) {
                                        Icon(Icons.Default.Event, contentDescription = "Add to Android Calendar", tint = TextSecondary)
                                    }
                                    IconButton(onClick = { editingTask = task }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit task", tint = TextSecondary)
                                    }
                                    IconButton(onClick = { onDeleteTask(task.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = ErrorRed)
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
                                        Text(if (isLoadingMore) "Loading..." else "Load More Tasks", color = PrimaryGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        TaskEditorDialog(
            initialTitle = "",
            initialNotes = "",
            initialPriority = "MEDIUM",
            titleLabel = "Create Task",
            onDismiss = { showCreateDialog = false },
            onSave = { t, n, p, rem ->
                onCreateTask(t, n, p, if (rem) System.currentTimeMillis() + 3_600_000L else 0L, rem)
                showCreateDialog = false
            },
        )
    }

    editingTask?.let { target ->
        TaskEditorDialog(
            initialTitle = target.title,
            initialNotes = target.notes,
            initialPriority = target.priority,
            titleLabel = "Edit Task",
            onDismiss = { editingTask = null },
            onSave = { t, n, p, _ ->
                onEditTask(target, t, n, p)
                editingTask = null
            },
        )
    }
}

@Composable
private fun TaskEditorDialog(
    initialTitle: String,
    initialNotes: String,
    initialPriority: String,
    titleLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var notes by remember { mutableStateOf(initialNotes) }
    var priority by remember { mutableStateOf(initialPriority) }
    var reminder by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceGraphite,
        title = { Text(titleLabel, color = PrimaryGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGold,
                        unfocusedBorderColor = BorderGraphite,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGold,
                        unfocusedBorderColor = BorderGraphite,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        val selected = priority == p.name
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) PrimaryGold else BackgroundBlack)
                                .clickable { priority = p.name }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(p.label, style = MaterialTheme.typography.labelSmall, color = if (selected) OnPrimaryGold else TextSecondary)
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Enable Reminder Flag", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onSave(title, notes, priority, reminder) },
            ) { Text("Save", color = PrimaryGold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}

@Composable
fun AutomationScreen(
    automationsState: UiState<List<AutomationRule>>,
    onCreateAutomation: (String, String, String, String, String, Boolean) -> Unit,
    onToggleEnabled: (AutomationRule) -> Unit,
    onExecuteAutomation: (AutomationRule) -> Unit,
    onDeleteAutomation: (String) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    var confirmExecutionTarget by remember { mutableStateOf<AutomationRule?>(null) }

    Scaffold(
        containerColor = BackgroundBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                containerColor = PrimaryGold,
                contentColor = OnPrimaryGold,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Automation")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            when (automationsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryGold)
                }
                is UiState.Error -> Text(automationsState.message, color = ErrorRed)
                is UiState.Success -> {
                    if (automationsState.data.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No automations configured. Tap + to add a workflow.", color = TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(automationsState.data, key = { it.id }) { rule ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceGraphite)
                                        .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rule.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(
                                                text = "Trigger: ${rule.triggerType} (${rule.triggerValue}) -> ${rule.actionType}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                            )
                                        }
                                        Switch(
                                            checked = rule.enabled,
                                            onCheckedChange = { onToggleEnabled(rule) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Last status: ${rule.lastRunStatus}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (rule.lastRunStatus) {
                                                "SUCCESS" -> SuccessGreen
                                                "FAILED" -> ErrorRed
                                                else -> TextSecondary
                                            },
                                        )
                                        Row {
                                            OutlinedButton(
                                                onClick = {
                                                    if (rule.requiresConfirmation) confirmExecutionTarget = rule
                                                    else onExecuteAutomation(rule)
                                                },
                                                enabled = rule.enabled,
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = "Run", tint = PrimaryGold)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Run", color = PrimaryGold)
                                            }
                                            IconButton(onClick = { onDeleteAutomation(rule.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete automation", tint = ErrorRed)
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
    }

    if (showDialog) {
        var name by remember { mutableStateOf("") }
        var triggerType by remember { mutableStateOf("MANUAL") }
        var triggerValue by remember { mutableStateOf("On Demand") }
        var actionType by remember { mutableStateOf("AI_BRIEFING") }
        var payload by remember { mutableStateOf("") }
        var confirmReq by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = SurfaceGraphite,
            title = { Text("New Automation Rule", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Rule Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Text("Action Type", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("AI_BRIEFING", "CREATE_TASK", "OPEN_APP", "ANNOUNCE_TTS").forEach { act ->
                            val sel = actionType == act
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) PrimaryGold else BackgroundBlack)
                                    .clickable { actionType = act }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(act, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextSecondary)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = payload,
                        onValueChange = { payload = it },
                        label = { Text("Action Payload (prompt, task, or package)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Require Confirmation", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Switch(checked = confirmReq, onCheckedChange = { confirmReq = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onCreateAutomation(name, triggerType, triggerValue, actionType, payload, confirmReq)
                        showDialog = false
                    }
                }) { Text("Create", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    confirmExecutionTarget?.let { rule ->
        AlertDialog(
            onDismissRequest = { confirmExecutionTarget = null },
            containerColor = SurfaceGraphite,
            title = { Text("Confirm Automation Action", color = PrimaryGold) },
            text = {
                Text(
                    "Execute '${rule.name}' (${rule.actionType}) with payload '${rule.actionPayload}'?",
                    color = TextPrimary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onExecuteAutomation(rule)
                    confirmExecutionTarget = null
                }) { Text("Confirm & Run", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExecutionTarget = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}

@Composable
fun MemoryScreen(
    memoriesState: UiState<List<MemoryItem>>,
    settings: RaphaelSettings,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onCreateMemory: (String, String, Boolean) -> Unit,
    onEditMemory: (MemoryItem, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onTogglePinned: (MemoryItem) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAll: () -> Unit,
    onToggleAutoMemory: (Boolean) -> Unit,
    onExportMemories: (Uri) -> Unit,
    onLoadMore: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> if (uri != null) onExportMemories(uri) },
    )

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
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceGraphite)
                .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Memory Context Injection", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Pinned memories guide RAPHAEL responses. Emotional tone cues are never auto-saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            Switch(
                checked = settings.autoMemoryEnabled,
                onCheckedChange = onToggleAutoMemory,
                colors = SwitchDefaults.colors(checkedThumbColor = OnPrimaryGold, checkedTrackColor = PrimaryGold),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                placeholder = { Text("Search memories...", color = TextSecondary) },
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceGraphite,
                    unfocusedContainerColor = SurfaceGraphite,
                    focusedBorderColor = PrimaryGold,
                    unfocusedBorderColor = BorderGraphite,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { showAdd = true },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold, contentColor = OnPrimaryGold),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Memory")
            }
        }

        when (memoriesState) {
            is UiState.Loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryGold)
            }
            is UiState.Error -> Text(memoriesState.message, color = ErrorRed)
            is UiState.Success -> {
                val filtered = memoriesState.data.filter {
                    search.isBlank() || it.content.contains(search, ignoreCase = true) || it.category.contains(search, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { mem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceGraphite)
                                .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${mem.category} • ${mem.source}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryGold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                            IconButton(onClick = { editingMemory = mem }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit memory",
                                    tint = TextSecondary,
                                )
                            }
                            IconButton(onClick = { onTogglePinned(mem) }) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pin memory",
                                    tint = if (mem.pinned) PrimaryGold else TextSecondary,
                                )
                            }
                            IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = ErrorRed)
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
                                Text(if (isLoadingMore) "Loading..." else "Load More Memories", color = PrimaryGold)
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { exportLauncher.launch("raphael-memories.json") },
                modifier = Modifier.weight(1f).testTag("export_memories_button"),
            ) {
                Text("Export JSON", color = PrimaryGold)
            }
            OutlinedButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier.weight(1f),
            ) {
                Text("Clear All", color = ErrorRed)
            }
        }
    }

    if (showAdd) {
        var cat by remember { mutableStateOf("PREFERENCE") }
        var content by remember { mutableStateOf("") }
        var pinned by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = SurfaceGraphite,
            title = { Text("Add Memory", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PREFERENCE", "CONTEXT", "FACT", "WORKFLOW").forEach { c ->
                            val sel = cat == c
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) PrimaryGold else BackgroundBlack)
                                    .clickable { cat = c }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(c, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextSecondary)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Memory statement") },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Pin to System Context", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Switch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (content.isNotBlank()) {
                        onCreateMemory(cat, content, pinned)
                        showAdd = false
                    }
                }) { Text("Save", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    editingMemory?.let { target ->
        var cat by remember(target.id) { mutableStateOf(target.category) }
        var content by remember(target.id) { mutableStateOf(target.content) }
        var pinned by remember(target.id) { mutableStateOf(target.pinned) }

        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = SurfaceGraphite,
            title = { Text("Edit Memory", color = PrimaryGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PREFERENCE", "CONTEXT", "FACT", "WORKFLOW").forEach { c ->
                            val sel = cat == c
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) PrimaryGold else BackgroundBlack)
                                    .clickable { cat = c }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(c, style = MaterialTheme.typography.labelSmall, color = if (sel) OnPrimaryGold else TextSecondary)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Memory statement") },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGold,
                            unfocusedBorderColor = BorderGraphite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Pin to System Context", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Switch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (content.isNotBlank()) {
                        onEditMemory(target, cat, content, pinned)
                        editingMemory = null
                    }
                }) { Text("Save", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = SurfaceGraphite,
            title = { Text("Delete All Memories?", color = ErrorRed) },
            text = { Text("This permanently deletes all saved RAPHAEL memory items from your account.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onClearAll()
                    showClearConfirm = false
                }) { Text("Delete All", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}
