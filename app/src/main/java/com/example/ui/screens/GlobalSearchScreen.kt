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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentType
import com.example.data.model.Conversation
import com.example.data.model.MemoryItem
import com.example.data.model.PluginConnection
import com.example.data.model.TaskItem
import com.example.ui.components.RaphaelRoute
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.OnPrimaryGold
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class GlobalSearchEntry(
    val scope: String,
    val title: String,
    val subtitle: String,
    val subtitleColor: Color,
    val icon: ImageVector,
    val iconTint: Color,
    val onOpen: () -> Unit,
)

private val SEARCH_SCOPES = listOf(
    "All",
    "Conversations",
    "Tasks",
    "Memories",
    "Plugins",
    "Agents",
    "Files",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    conversations: List<Conversation>,
    tasks: List<TaskItem>,
    memories: List<MemoryItem>,
    plugins: List<PluginConnection>,
    recentFiles: List<String>,
    recentSearches: List<String>,
    onBack: () -> Unit,
    onSaveRecentSearch: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onNavigateRoute: (RaphaelRoute) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var activeScope by remember { mutableStateOf("All") }

    val allEntries = remember(conversations, tasks, memories, plugins, recentFiles) {
        buildList {
            conversations.forEach { conv ->
                add(
                    GlobalSearchEntry(
                        scope = "Conversations",
                        title = conv.title,
                        subtitle = "Conversation • ${conv.providerUsed} • ${conv.messageCount} msgs",
                        subtitleColor = TextSecondary,
                        icon = Icons.Default.ChatBubble,
                        iconTint = PrimaryGold,
                        onOpen = { onOpenConversation(conv.id) },
                    )
                )
            }
            tasks.forEach { task ->
                add(
                    GlobalSearchEntry(
                        scope = "Tasks",
                        title = task.title,
                        subtitle = "Task • ${task.priority}${if (task.completed) " • Completed" else ""}",
                        subtitleColor = if (task.completed) SuccessGreen else TextSecondary,
                        icon = Icons.Default.CheckCircle,
                        iconTint = AmberAccent,
                        onOpen = { onNavigateRoute(RaphaelRoute.TASKS) },
                    )
                )
            }
            memories.forEach { mem ->
                add(
                    GlobalSearchEntry(
                        scope = "Memories",
                        title = mem.content,
                        subtitle = "Memory • ${mem.category}",
                        subtitleColor = TextSecondary,
                        icon = Icons.Default.Psychology,
                        iconTint = PrimaryGold,
                        onOpen = { onNavigateRoute(RaphaelRoute.MEMORY) },
                    )
                )
            }
            plugins.forEach { plugin ->
                add(
                    GlobalSearchEntry(
                        scope = "Plugins",
                        title = "${plugin.name} Connector",
                        subtitle = "Plugin • ${if (plugin.connected) "Connected" else "Available"}",
                        subtitleColor = if (plugin.connected) SuccessGreen else TextSecondary,
                        icon = Icons.Default.Extension,
                        iconTint = PrimaryGold,
                        onOpen = { onNavigateRoute(RaphaelRoute.PLUGINS) },
                    )
                )
            }
            AgentType.entries.forEach { agent ->
                add(
                    GlobalSearchEntry(
                        scope = "Agents",
                        title = agent.title,
                        subtitle = "Agent • ${agent.description}",
                        subtitleColor = TextSecondary,
                        icon = Icons.Default.SmartToy,
                        iconTint = AmberAccent,
                        onOpen = { onNavigateRoute(RaphaelRoute.AGENTS) },
                    )
                )
            }
            recentFiles.forEach { fileName ->
                add(
                    GlobalSearchEntry(
                        scope = "Files",
                        title = fileName,
                        subtitle = "File • Attached in session",
                        subtitleColor = TextSecondary,
                        icon = Icons.Default.Description,
                        iconTint = TextSecondary,
                        onOpen = { onNavigateRoute(RaphaelRoute.CHAT) },
                    )
                )
            }
        }
    }

    val filtered = remember(allEntries, query, activeScope) {
        val q = query.trim().lowercase()
        allEntries.filter { entry ->
            val scopeOk = activeScope == "All" || entry.scope == activeScope
            val textOk = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.subtitle.lowercase().contains(q)
            scopeOk && textOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Stitch Search Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SurfaceGraphite)
                    .border(1.dp, BorderGraphite, CircleShape)
                    .testTag("search_back_button")
                    .semantics { contentDescription = "Back to chat" },
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                },
                placeholder = {
                    Text(
                        text = "Search conversations, tasks, plugins, files...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceGraphite,
                    unfocusedContainerColor = SurfaceGraphite,
                    focusedBorderColor = PrimaryGold,
                    unfocusedBorderColor = BorderGraphite,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = PrimaryGold,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("global_query_input"),
            )
        }
        HorizontalDivider(color = BorderGraphite.copy(alpha = 0.6f))

        // Scope Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SEARCH_SCOPES.forEach { scope ->
                val selected = activeScope == scope
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) PrimaryGold else SurfaceGraphite)
                        .border(
                            1.dp,
                            if (selected) PrimaryGold else BorderGraphite,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { activeScope = scope }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = scope,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) OnPrimaryGold else TextSecondary,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (recentSearches.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Recent Searches",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentSearches.forEach { pill ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SurfaceGraphite)
                                        .border(1.dp, BorderGraphite, RoundedCornerShape(999.dp))
                                        .clickable { query = pill }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = pill,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = "No results",
                            tint = TextSecondary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "No matching records",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Try another keyword or clear active scope filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceGraphite)
                            .border(1.dp, BorderGraphite, RoundedCornerShape(12.dp)),
                    ) {
                        filtered.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (query.isNotBlank()) onSaveRecentSearch(query)
                                        entry.onOpen()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = entry.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = entry.subtitleColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = entry.scope,
                                    tint = entry.iconTint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (idx < filtered.lastIndex) {
                                HorizontalDivider(color = BorderGraphite)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
