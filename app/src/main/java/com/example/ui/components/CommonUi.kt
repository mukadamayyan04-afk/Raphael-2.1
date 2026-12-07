package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.HologramState
import com.example.firebase.GoogleSignInButton
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.SurfaceSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class RaphaelRoute(
    val route: String,
    val title: String,
    val icon: ImageVector,
) {
    CHAT("chat", "RAPHAEL", Icons.Default.AutoAwesome),
    SEARCH("search", "Search", Icons.Default.Search),
    HISTORY("history", "Chat History", Icons.Default.History),
    AGENTS("agents", "AI Agents", Icons.Default.SmartToy),
    API_HUB("api_hub", "Universal API Hub", Icons.Default.Public),
    INTELLIGENCE("intelligence", "Personality & Mood Studio", Icons.Default.Psychology),
    CONTINUOUS_MODE("continuous", "Continuous Mode", Icons.Default.Sync),
    VOICE("voice", "Voice Assistant", Icons.Default.GraphicEq),
    TASKS("tasks", "Tasks", Icons.Default.CheckCircle),
    AUTOMATION("automation", "Automation", Icons.Default.Bolt),
    MEMORY("memory", "Memory", Icons.Default.Memory),
    PROVIDERS("providers", "AI Providers", Icons.Default.Hub),
    PLUGINS("plugins", "Plugins & Connectors", Icons.Default.Extension),
    PERMISSIONS("permissions", "Permissions", Icons.Default.Security),
    ACTIVITY_LOGS("activity_logs", "Activity Logs", Icons.Default.Terminal),
    BACKGROUND_JOBS("background_jobs", "Background Jobs", Icons.Default.WorkHistory),
    FEATURES("features", "Feature Configuration", Icons.Default.Tune),
    PROMPTS("prompts", "Custom Prompts", Icons.Default.Memory),
    SETTINGS("settings", "Settings", Icons.Default.Settings),
}

@Composable
fun RaphaelTopBar(
    title: String,
    isOnline: Boolean,
    hologramState: HologramState,
    showCompactHologram: Boolean,
    voiceAmplitude: Float,
    onMenuClick: () -> Unit,
    onNewChatClick: () -> Unit,
    onSearchClick: () -> Unit,
    mood: com.example.data.model.RaphaelMood = com.example.data.model.RaphaelMood.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = BackgroundBlack,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hamburger_menu_button")
                            .semantics { contentDescription = "Open navigation menu" },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            tint = TextPrimary,
                        )
                    }

                    if (showCompactHologram) {
                        RaphaelHologram(
                            state = hologramState,
                            voiceAmplitude = voiceAmplitude,
                            highDetail = false,
                            showParticles = false,
                            size = 34.dp,
                            mood = mood,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            !isOnline -> ErrorRed
                                            hologramState == HologramState.ERROR -> ErrorRed
                                            else -> SuccessGreen
                                        }
                                    )
                            )
                        }
                        Text(
                            text = if (!isOnline) "OFFLINE" else hologramState.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!isOnline) ErrorRed else PrimaryGold,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("top_search_button")
                            .semantics { contentDescription = "Global search" },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = TextSecondary,
                        )
                    }
                    IconButton(
                        onClick = onNewChatClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("new_chat_button")
                            .semantics { contentDescription = "New chat" },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Chat",
                            tint = PrimaryGold,
                        )
                    }
                }
            }
            HorizontalDivider(color = BorderGraphite.copy(alpha = 0.6f), thickness = 1.dp)
        }
    }
}

@Composable
fun RaphaelDrawerSheetContent(
    currentRoute: RaphaelRoute,
    userName: String,
    userEmail: String,
    isGuestSession: Boolean,
    onUpgradeToGoogle: () -> Unit,
    onSelectRoute: (RaphaelRoute) -> Unit,
    onNewChat: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 310.dp)
            .background(SurfaceSecondary)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            RaphaelHologram(
                state = HologramState.IDLE,
                highDetail = false,
                showParticles = false,
                size = 42.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RAPHAEL",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PrimaryGold,
                )
                Text(
                    text = if (isGuestSession) "Guest Mode • Local Vault" else userName.ifBlank { "Personal Hybrid AI" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isGuestSession) PrimaryGold else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isGuestSession) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceGraphite)
                    .border(1.dp, PrimaryGold, RoundedCornerShape(12.dp))
                    .clickable(onClick = onUpgradeToGoogle)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("drawer_upgrade_google"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Person, contentDescription = "Upgrade Guest Account", tint = PrimaryGold, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Upgrade Guest to Google", style = MaterialTheme.typography.labelMedium, color = PrimaryGold)
                        Text("Sync local chats, tasks & memories safely", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(PrimaryContainer)
                .border(1.dp, PrimaryGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .clickable(onClick = onNewChat)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("drawer_new_chat"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Chat", tint = PrimaryGold)
                Text(
                    text = "New Chat",
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryGold,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = BorderGraphite)
        Spacer(modifier = Modifier.height(8.dp))

        val drawerItems = RaphaelRoute.entries.filter { it != RaphaelRoute.CHAT }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(drawerItems, key = { it.route }) { dest ->
                val selected = currentRoute == dest
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) SurfaceElevated else BackgroundBlack.copy(alpha = 0f))
                        .clickable { onSelectRoute(dest) }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("drawer_${dest.route}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.title,
                        tint = if (selected) PrimaryGold else TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = dest.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) TextPrimary else TextSecondary,
                    )
                }
            }
        }

        if (userEmail.isNotBlank()) {
            HorizontalDivider(color = BorderGraphite)
            Text(
                text = userEmail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun RaphaelAuthScreen(
    authError: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            RaphaelHologram(
                state = if (authError != null) HologramState.ERROR else HologramState.IDLE,
                size = 210.dp,
            )

            Text(
                text = "RAPHAEL",
                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                color = PrimaryGold,
            )

            Text(
                text = "Responsive Artificial Personal Hybrid Assistant & Electronic Lifeform",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceGraphite)
                    .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Secure Cloud Sync & AI Access",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Sign in with Google for cloud backup, or start in persistent Guest Mode and upgrade anytime without losing history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                GoogleSignInButton(
                    onAuthSuccess = onAuthSuccess,
                    onAuthError = onAuthError,
                )
                OutlinedButton(
                    onClick = onContinueAsGuest,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("guest_sign_in_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Continue as Guest",
                        tint = PrimaryGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Continue as Guest",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryGold,
                    )
                }
            }

            if (!authError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ErrorContainer)
                        .border(1.dp, ErrorRed, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
            }
        }
    }
}
