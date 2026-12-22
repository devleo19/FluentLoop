package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.AiSessionState
import com.example.voice.VoiceCoachHelper
import kotlinx.coroutines.delay

@Composable
fun AiChatScreen(
    state: AiSessionState,
    onSendMessage: (String, (String) -> Unit) -> Unit,
    onFinishAndEvaluate: () -> Unit,
    onExitWithoutReport: () -> Unit
) {
    val context = LocalContext.current
    val voiceHelper = remember { VoiceCoachHelper(context) }
    DisposableEffect(Unit) { onDispose { voiceHelper.release() } }

    var draft by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var voiceHint by remember { mutableStateOf<String?>(null) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var showExitDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val hasUserMessages = state.messages.any { it.isUser }

    BackHandler {
        if (hasUserMessages) showExitDialog = true else onExitWithoutReport()
    }

    LaunchedEffect(state.startedAtMs) {
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - state.startedAtMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    // Speak opening greeting when session begins
    LaunchedEffect(state.startedAtMs) {
        val opening = state.messages.firstOrNull()?.text.orEmpty()
        if (voiceEnabled && opening.isNotBlank()) {
            delay(350L)
            voiceHelper.speak(opening, state.language)
        }
    }

    LaunchedEffect(state.messages.size, state.streamingReply) {
        val target = state.messages.size + if (state.streamingReply.isNotBlank()) 1 else 0
        if (target > 0) {
            listState.animateScrollToItem(target - 1)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceHelper.stopSpeaking()
            listening = true
            voiceHint = "Listening... speak naturally!"
            voiceHelper.startListening(
                language = state.language,
                onPartial = { draft = it },
                onResult = { spoken ->
                    listening = false
                    voiceHint = null
                    draft = ""
                    onSendMessage(spoken) { reply ->
                        if (voiceEnabled) voiceHelper.speak(reply, state.language)
                    }
                },
                onError = { err ->
                    listening = false
                    voiceHint = err
                }
            )
        } else {
            voiceHint = "Microphone permission lets you speak out loud. You can also type below."
        }
    }

    val titleText = if (state.isInterview) {
        state.interviewConfig?.position ?: "AI Interview"
    } else {
        state.scenario?.title ?: "Loop AI Chat"
    }
    val subtitleText = if (state.isInterview) {
        "HR Interviewer: Alex • %02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)
    } else {
        "Loop AI • ${state.language} • %02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (hasUserMessages) showExitDialog = true else onExitWithoutReport() },
                    modifier = Modifier.testTag("ai_chat_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = titleText, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        voiceEnabled = !voiceEnabled
                        if (!voiceEnabled) voiceHelper.stopSpeaking()
                    },
                    modifier = Modifier.testTag("ai_tts_toggle")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = if (voiceEnabled) "Mute AI voice" else "Enable AI voice",
                        tint = if (voiceEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasUserMessages) {
                    Button(
                        onClick = onFinishAndEvaluate,
                        enabled = !state.generatingReport && !state.sending,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("finish_and_report_button")
                    ) {
                        if (state.generatingReport) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Report", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                ChatBubble(
                    text = msg.text,
                    isUser = msg.isUser,
                    speakerLabel = if (msg.isUser) "You" else if (state.isInterview) "Alex (HR)" else "Loop"
                )
            }

            if (state.sending) {
                item(key = "streaming") {
                    if (state.streamingReply.isNotBlank()) {
                        ChatBubble(
                            text = state.streamingReply,
                            isUser = false,
                            speakerLabel = if (state.isInterview) "Alex (HR)" else "Loop"
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Thinking...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        if (state.generatingReport) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (state.isInterview) "Building your interview evaluation report..."
                        else "Preparing your gentle feedback notes...",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (state.error != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = state.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (voiceHint != null) {
            Text(
                text = voiceHint.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )
        }

        // Voice-First Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (listening) {
                            voiceHelper.stopListening()
                            listening = false
                            voiceHint = null
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                voiceHelper.stopSpeaking()
                                listening = true
                                voiceHint = "Listening... speak naturally!"
                                voiceHelper.startListening(
                                    language = state.language,
                                    onPartial = { draft = it },
                                    onResult = { spoken ->
                                        listening = false
                                        voiceHint = null
                                        draft = ""
                                        onSendMessage(spoken) { reply ->
                                            if (voiceEnabled) voiceHelper.speak(reply, state.language)
                                        }
                                    },
                                    onError = { err ->
                                        listening = false
                                        voiceHint = err
                                    }
                                )
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    enabled = !state.sending && !state.generatingReport,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (listening) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primary
                        )
                        .testTag("ai_mic_button")
                ) {
                    Icon(
                        imageVector = if (listening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (listening) "Stop microphone" else "Speak answer",
                        tint = if (listening) MaterialTheme.colorScheme.error else Color.White
                    )
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(if (state.isInterview) "Speak or type your answer..." else "Say anything in ${state.language}...") },
                    shape = RoundedCornerShape(22.dp),
                    maxLines = 3,
                    enabled = !state.generatingReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_message_input")
                )

                IconButton(
                    onClick = {
                        val toSend = draft.trim()
                        if (toSend.isNotEmpty()) {
                            draft = ""
                            voiceHelper.stopSpeaking()
                            onSendMessage(toSend) { reply ->
                                if (voiceEnabled) voiceHelper.speak(reply, state.language)
                            }
                        }
                    },
                    enabled = draft.isNotBlank() && !state.sending && !state.generatingReport,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (draft.isNotBlank() && !state.sending) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = MaterialTheme.colorScheme.onSecondary
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Get your feedback report?") },
            text = {
                Text("You've been doing great! Finish now to receive your personalized score, strengths, and gentle grammar tips.")
            },
            confirmButton = {
                Button(onClick = {
                    showExitDialog = false
                    onFinishAndEvaluate()
                }) {
                    Text("Get Report", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    onExitWithoutReport()
                }) {
                    Text("Exit Only")
                }
            }
        )
    }
}

@Composable
private fun ChatBubble(text: String, isUser: Boolean, speakerLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = if (isUser) 22.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 22.dp
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = if (isUser) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = speakerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
