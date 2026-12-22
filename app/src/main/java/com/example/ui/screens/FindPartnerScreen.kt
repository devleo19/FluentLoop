package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConversationRoom
import com.example.data.FluentLoopCatalog
import com.example.data.MatchQueueEntry
import com.example.data.UserProfile
import com.example.ui.components.ScrollableChipPicker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FindPartnerScreen(
    profile: UserProfile,
    myQueueEntry: MatchQueueEntry?,
    waitingPartners: List<MatchQueueEntry>,
    activeRooms: List<ConversationRoom>,
    matchingBusy: Boolean,
    onStartMatch: (language: String, level: String, activity: String, minutes: Int, interests: List<String>) -> Unit,
    onCancelQueue: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onFallbackToAi: () -> Unit
) {
    var selectedLanguage by remember(profile.preferredLanguage) { mutableStateOf(profile.preferredLanguage) }
    var selectedLevel by remember(profile.proficiencyLevel) { mutableStateOf(profile.proficiencyLevel) }
    var selectedActivity by remember { mutableStateOf(FluentLoopCatalog.roomActivities.first()) }
    var selectedMinutes by remember { mutableIntStateOf(10) }
    var selectedInterests by remember(profile.interests) { mutableStateOf(profile.interests.take(3)) }

    // Automatically open room if someone matched us while we waited
    LaunchedEffect(myQueueEntry?.status, myQueueEntry?.roomId) {
        if (myQueueEntry?.status == "MATCHED" && myQueueEntry.roomId.isNotBlank()) {
            onOpenRoom(myQueueEntry.roomId)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Find a Partner",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Smart matching pairs you automatically—no groups or awkward empty rooms.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_match_partners),
                        contentDescription = "Two learners connected across a glowing speech loop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                            .clip(RoundedCornerShape(26.dp))
                    )
                }
            }

            // Live Waiting Count Pill
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val count = waitingPartners.size
                        Text(
                            text = if (count > 0) {
                                "$count compatible learner${if (count == 1) "" else "s"} ready to talk right now!"
                            } else {
                                "Join the queue or jump straight into Loop AI with zero wait."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            // Active Rooms
            if (activeRooms.isNotEmpty()) {
                item {
                    Text(
                        text = "Your Live Rooms",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                items(activeRooms, key = { it.id }) { room ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onOpenRoom(room.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Forum, contentDescription = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.activityType, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${room.language} • ${room.proficiencyLevel} • ${room.durationMinutes} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Open room")
                        }
                    }
                }
            }

            // Waiting Queue Active Card
            if (myQueueEntry?.status == "WAITING") {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Finding your speaking buddy...",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${myQueueEntry.language} • ${myQueueEntry.proficiencyLevel} • ${myQueueEntry.activityType}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onFallbackToAi,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("queue_practice_ai_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Practice with Loop AI Instead", fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onCancelQueue,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cancel_queue_button")
                            ) {
                                Text("Leave Queue")
                            }
                        }
                    }
                }
            } else {
                // Match Preferences Form
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Preferred Language", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.supportedLanguages,
                            selected = selectedLanguage,
                            onSelect = { selectedLanguage = it }
                        )

                        Text("Proficiency Level", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.proficiencyLevels,
                            selected = selectedLevel,
                            onSelect = { selectedLevel = it }
                        )

                        Text("Room Activity", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.roomActivities,
                            selected = selectedActivity,
                            onSelect = { selectedActivity = it }
                        )

                        Text("Session Duration", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FluentLoopCatalog.sessionDurations.forEach { mins ->
                                val isSelected = mins == selectedMinutes
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedMinutes = mins },
                                    label = { Text("$mins min") },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        Text("Interests (pick up to 4)", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FluentLoopCatalog.availableInterests.forEach { interest ->
                                val active = interest in selectedInterests
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        selectedInterests = if (active) {
                                            selectedInterests - interest
                                        } else if (selectedInterests.size < 4) {
                                            selectedInterests + interest
                                        } else {
                                            selectedInterests
                                        }
                                    },
                                    label = { Text(interest) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = {
                                onStartMatch(
                                    selectedLanguage,
                                    selectedLevel,
                                    selectedActivity,
                                    selectedMinutes,
                                    selectedInterests
                                )
                            },
                            enabled = !matchingBusy,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("find_partner_button")
                        ) {
                            if (matchingBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Find Speaking Partner", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = onFallbackToAi,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("no_wait_ai_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Or Chat with Loop AI Right Now")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
