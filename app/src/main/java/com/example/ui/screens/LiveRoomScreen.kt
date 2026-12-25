package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextAlign
import com.example.BuildConfig
import com.example.voice.VoiceCall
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.ConversationRoom
import com.example.data.FluentLoopCatalog
import kotlinx.coroutines.delay

@Composable
fun LiveRoomScreen(
    room: ConversationRoom,
    currentUserId: String,
    onChangeTopic: (String) -> Unit,
    onFinishRoom: (durationSeconds: Long, confidenceRating: Int) -> Unit,
    onReportAndBlock: (partnerId: String, reason: String, details: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var callStatus by remember { mutableStateOf("Allow the microphone to join the call.") }
    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(true) }
    var category by remember(room.id) { mutableStateOf(room.activityType) }
    val call = remember(room.id) {
        VoiceCall(context, BuildConfig.AGORA_APP_ID, BuildConfig.AGORA_APP_CERTIFICATE) { callStatus = it }
    }
    DisposableEffect(room.id) { onDispose { call.leave() } }
    var menuOpen by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var selectedReason by remember { mutableStateOf(FluentLoopCatalog.reportReasons.first()) }
    var reportDetails by remember { mutableStateOf("") }
    var confidenceRating by remember { mutableIntStateOf(78) }

    val partnerUid = room.memberUids.firstOrNull { it != currentUserId }.orEmpty()
    val partnerName = room.memberNames.getOrNull(
        room.memberUids.indexOfFirst { it != currentUserId }.takeIf { it >= 0 } ?: 1
    ) ?: "Partner"

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) call.join(room.id)
        else callStatus = "Microphone permission is needed for the voice call."
    }

    LaunchedEffect(room.id) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) call.join(room.id)
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        // Room Header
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("room_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave room")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$partnerName • ${room.activityType}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val mins = elapsedSeconds / 60
                        val secs = elapsedSeconds % 60
                        Text(
                            text = "%02d:%02d / %d min • %s".format(mins, secs, room.durationMinutes, room.language),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("room_safety_menu")) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Safety options")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Finish & Rate Session") },
                            onClick = {
                                menuOpen = false
                                showFinishDialog = true
                            }
                        )
                        if (partnerUid.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("Report or Block Partner") },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showReportDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "TALK ABOUT THIS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = room.topicPrompt,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentLoopCatalog.roomActivities.forEach { type ->
                            FilterChip(
                                selected = type == category,
                                onClick = {
                                    category = type
                                    onChangeTopic(FluentLoopCatalog.nextQuestion(type, room.topicPrompt))
                                },
                                label = { Text(type) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onChangeTopic(FluentLoopCatalog.nextQuestion(category, room.topicPrompt))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_next_question")
                    ) {
                        Text("Change question")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = callStatus,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        muted = !muted
                        call.setMuted(muted)
                    },
                    modifier = Modifier.testTag("room_mic_button")
                ) {
                    Icon(if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (muted) "Unmute" else "Mute")
                }
                OutlinedButton(
                    onClick = {
                        speakerOn = !speakerOn
                        call.setSpeaker(speakerOn)
                    }
                ) {
                    Text(if (speakerOn) "Speaker: on" else "Speaker: off")
                }
            }
            Text(
                text = "Calls are live and not recorded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("How confident did you feel?") },
            text = {
                Column {
                    Text("Rate your comfort level during this live chat ($confidenceRating%).")
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = confidenceRating.toFloat(),
                        onValueChange = { confidenceRating = it.toInt() },
                        valueRange = 20f..100f
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showFinishDialog = false
                    onFinishRoom(elapsedSeconds, confidenceRating)
                }) {
                    Text("Save & Finish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Keep Talking") }
            }
        )
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Safety & Moderation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reporting and blocking $partnerName ends this room immediately.")
                    FluentLoopCatalog.reportReasons.forEach { reason ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selectedReason == reason) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = { selectedReason = reason },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(reason)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it.take(300) },
                        label = { Text("Optional details") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showReportDialog = false
                    onReportAndBlock(partnerUid, selectedReason, reportDetails)
                }) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report & Block", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}
