package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.intelligence.LanguageResolution
import com.example.data.model.ChatMessage
import com.example.data.model.EmotionAnalysisResult
import com.example.data.model.HologramState
import com.example.data.model.RaphaelMood
import com.example.data.model.ThinkingResolution
import com.example.data.model.UiState
import com.example.data.orchestrator.OrchestrationPlan
import com.example.data.prefs.RaphaelSettings
import com.example.ui.components.LiveTaskExecutionPanel
import com.example.ui.components.MarkdownText
import com.example.ui.components.RaphaelHologram
import com.example.ui.theme.BackgroundBlack
import com.example.ui.theme.BorderGraphite
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.PrimaryGold
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.PendingAttachment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SUGGESTED_PROMPTS = listOf(
    "Summarize my priorities and suggest a focus plan",
    "Review Kotlin Coroutines & Flow architecture best practices",
    "Run a quick check on how to optimize Android audio latency",
    "Explain Quantum Computing in simple Roman Hinglish",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messagesState: UiState<List<ChatMessage>>,
    streamingText: String?,
    isThinking: Boolean,
    hologramState: HologramState,
    voiceAmplitude: Float,
    isListening: Boolean,
    isSpeaking: Boolean,
    pendingAttachment: PendingAttachment?,
    settings: RaphaelSettings,
    orchestrationPlan: OrchestrationPlan?,
    emotionAnalysis: EmotionAnalysisResult,
    currentMood: RaphaelMood = RaphaelMood.NEUTRAL,
    thinkingResolution: ThinkingResolution? = null,
    languageResolution: LanguageResolution? = null,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onRegenerate: () -> Unit,
    onRetryFailed: (ChatMessage) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onStartVoiceInput: ((String) -> Unit) -> Unit,
    onStopVoiceInput: () -> Unit,
    onOpenVoiceMode: () -> Unit,
    onAttachImage: (android.net.Uri) -> Unit,
    onAttachDocument: (android.net.Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onApproveTask: (String) -> Unit,
    onRejectTask: (String) -> Unit,
    onPausePlan: () -> Unit,
    onResumePlan: () -> Unit,
    onCancelTask: (String) -> Unit,
    onRetryFailedPlan: () -> Unit,
    onDismissPlan: () -> Unit,
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onAttachImage(uri) },
    )

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) onAttachDocument(uri) },
    )

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onStartVoiceInput { transcript ->
                    inputText = if (inputText.isBlank()) transcript else "$inputText $transcript"
                }
            }
        },
    )

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val hasMessages = messages.isNotEmpty() || streamingText != null || isThinking

    LaunchedEffect(messages.size, streamingText) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundBlack)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        if (settings.eiShowTransparency) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cueLabel = if (settings.eiEnabled) {
                    "Cue: ${emotionAnalysis.detectedCategory.label}"
                } else {
                    "EI: Off"
                }
                val thinkLabel = (thinkingResolution?.resolvedMode ?: settings.thinkingMode).label
                val langLabel = languageResolution?.effectiveLanguageLabel ?: settings.languageMode.label
                val addressLabel = settings.addressingStyle.resolvePhrase(settings.customAddressingTitle)
                Text(
                    text = "$cueLabel • Mood: ${currentMood.label} • $thinkLabel • $addressLabel • $langLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        orchestrationPlan?.let { activePlan ->
            LiveTaskExecutionPanel(
                plan = activePlan,
                onApproveTask = onApproveTask,
                onRejectTask = onRejectTask,
                onPause = onPausePlan,
                onResume = onResumePlan,
                onCancelTask = onCancelTask,
                onRetryFailed = onRetryFailedPlan,
                onDismissPlan = onDismissPlan,
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!hasMessages) {
                // Empty Chat: Prominent 3D Golden Hologram + Welcome + Suggested Prompts
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        RaphaelHologram(
                            state = hologramState,
                            voiceAmplitude = voiceAmplitude,
                            highDetail = settings.hologramHighDetail,
                            showParticles = settings.hologramShowParticles,
                            size = 210.dp,
                            mood = currentMood,
                        )
                    }
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "RAPHAEL Online",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PrimaryGold,
                            )
                            Text(
                                text = "How can I assist you today? (${settings.selectedProvider.displayName})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    items(SUGGESTED_PROMPTS) { prompt ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceGraphite)
                                .border(1.dp, BorderGraphite, RoundedCornerShape(14.dp))
                                .clickable { onSendMessage(prompt) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageRow(
                            message = msg,
                            isLastModelMessage = msg.id == messages.lastOrNull { it.role == "model" }?.id,
                            isSpeaking = isSpeaking,
                            onRegenerate = onRegenerate,
                            onRetry = { onRetryFailed(msg) },
                            onSpeak = { onSpeakMessage(msg.content) },
                            onStopSpeak = onStopSpeaking,
                        )
                    }

                    if (isThinking) {
                        item(key = "thinking_indicator") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SurfaceGraphite)
                                    .border(1.dp, BorderGraphite, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                RaphaelHologram(
                                    state = HologramState.THINKING,
                                    highDetail = false,
                                    showParticles = false,
                                    size = 28.dp,
                                    mood = currentMood,
                                )
                                Text(
                                    text = "RAPHAEL (${(thinkingResolution?.resolvedMode ?: settings.thinkingMode).label}) is synthesizing...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrimaryGold,
                                )
                            }
                        }
                    }

                    if (!streamingText.isNullOrBlank()) {
                        item(key = "streaming_bubble") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SurfaceGraphite)
                                    .border(1.dp, PrimaryGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "RAPHAEL • Streaming",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryGold,
                                )
                                MarkdownText(markdown = streamingText)
                            }
                        }
                    }
                }
            }
        }

        // Pending Attachment Pill
        if (pendingAttachment != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceGraphite)
                    .border(1.dp, PrimaryGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (pendingAttachment.bitmap != null) {
                    Image(
                        bitmap = pendingAttachment.bitmap.asImageBitmap(),
                        contentDescription = "Attached image",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Icon(Icons.Default.Description, contentDescription = "Document", tint = PrimaryGold)
                }
                Text(
                    text = pendingAttachment.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onClearAttachment,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Remove attachment", tint = TextSecondary)
                }
            }
        }

        // Chat Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundBlack)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = { showAttachSheet = true },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SurfaceGraphite)
                    .border(1.dp, BorderGraphite, CircleShape)
                    .testTag("attach_button")
                    .semantics { contentDescription = "Attach image or document" },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Attach", tint = PrimaryGold)
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = if (isListening) "Listening..." else "Message RAPHAEL...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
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
                    .testTag("chat_input"),
            )

            IconButton(
                onClick = {
                    if (isListening) {
                        onStopVoiceInput()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            onStartVoiceInput { transcript ->
                                inputText = if (inputText.isBlank()) transcript else "$inputText $transcript"
                            }
                        } else {
                            showMicRationale = true
                        }
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isListening) PrimaryGold else SurfaceGraphite)
                    .border(1.dp, BorderGraphite, CircleShape)
                    .testTag("mic_button")
                    .semantics { contentDescription = "Voice dictation microphone" },
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Microphone",
                    tint = if (isListening) BackgroundBlack else TextPrimary,
                )
            }

            val isGenerating = isThinking || streamingText != null
            if (isGenerating) {
                IconButton(
                    onClick = onStopStreaming,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ErrorRed)
                        .testTag("stop_button")
                        .semantics { contentDescription = "Stop response generation" },
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop", tint = BackgroundBlack)
                }
            } else if (inputText.isBlank() && pendingAttachment == null) {
                IconButton(
                    onClick = onOpenVoiceMode,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PrimaryGold)
                        .testTag("voice_conversation_button")
                        .semantics { contentDescription = "Open voice conversation mode" },
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "Voice Conversation", tint = BackgroundBlack)
                }
            } else {
                IconButton(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PrimaryGold)
                        .testTag("send_button")
                        .semantics { contentDescription = "Send message" },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = BackgroundBlack)
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = SurfaceGraphite,
            contentColor = TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Attach Context",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryGold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .clickable {
                            showAttachSheet = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Default.Image, contentDescription = "Photo Picker", tint = PrimaryGold)
                    Column {
                        Text("Image Attachment", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("Zero-permission Android Photo Picker", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .clickable {
                            showAttachSheet = false
                            docPickerLauncher.launch(arrayOf("text/*", "application/json", "application/pdf"))
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Document Picker", tint = PrimaryGold)
                    Column {
                        Text("Document Attachment", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("Select text, code, JSON, or logs via Android SAF", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            containerColor = SurfaceGraphite,
            title = { Text("Microphone Permission", color = TextPrimary) },
            text = {
                Text(
                    "RAPHAEL needs Microphone access only when you tap voice dictation or open Voice Assistant to transcribe your speech on-device.",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showMicRationale = false
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Allow", color = PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { showMicRationale = false }) {
                    Text("Not now", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    isLastModelMessage: Boolean,
    isSpeaking: Boolean,
    onRegenerate: () -> Unit,
    onRetry: () -> Unit,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val isUser = message.role == "user"
    val timeText = remember(message.createdAt) {
        val date = message.createdAt?.toDate() ?: Date()
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    when {
                        message.failed -> ErrorContainer
                        isUser -> PrimaryContainer
                        else -> SurfaceGraphite
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        message.failed -> ErrorRed
                        isUser -> PrimaryGold.copy(alpha = 0.45f)
                        else -> BorderGraphite
                    },
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!message.attachmentLabel.isNullOrBlank()) {
                    Text(
                        text = "[${message.attachmentType ?: "file"}] ${message.attachmentLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryGold,
                    )
                }
                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                } else {
                    MarkdownText(markdown = message.content)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isUser) timeText else "$timeText • ${message.modelName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
        }

        if (!isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(message.content)) },
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = "Copy response" },
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = if (isSpeaking) onStopSpeak else onSpeak,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = "Read response aloud" },
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                        contentDescription = "Speak",
                        tint = if (isSpeaking) PrimaryGold else TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (message.failed) {
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = ErrorRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                    }
                } else if (isLastModelMessage) {
                    IconButton(
                        onClick = onRegenerate,
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = "Regenerate response" },
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Regenerate", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
