package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.FluentLoopCatalog
import com.example.data.InterviewConfig
import com.example.data.UserProfile
import com.example.ui.components.PremiumBadge
import com.example.ui.components.ScrollableChipPicker

@Composable
fun InterviewLabScreen(
    profile: UserProfile,
    onStartInterview: (InterviewConfig) -> Unit,
    onOpenPaywall: () -> Unit
) {
    var position by remember { mutableStateOf(FluentLoopCatalog.interviewPositions.first()) }
    var experienceLevel by remember { mutableStateOf(FluentLoopCatalog.experienceLevels.first()) }
    var language by remember(profile.preferredLanguage) { mutableStateOf(profile.preferredLanguage) }
    var difficulty by remember { mutableStateOf("Standard") }
    var interviewType by remember { mutableStateOf("HR Interview") }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Interview Lab",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            PremiumBadge()
                        }
                        Text(
                            text = "Practice job interviews with Alex, your AI HR interviewer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_interview_coach),
                        contentDescription = "Alex the cartoon fox HR interviewer wearing glasses and headset",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(26.dp))
                    )
                }
            }

            if (!profile.premiumActive) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Premium Feature",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Unlock job-specific AI interviews, adaptive follow-up questions, grammar evaluation, and answer structure reports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onOpenPaywall,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.testTag("interview_unlock_premium_button")
                            ) {
                                Text("Unlock Premium Preview", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Job Position", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.interviewPositions,
                            selected = position,
                            onSelect = { position = it }
                        )

                        Text("Experience Level", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.experienceLevels,
                            selected = experienceLevel,
                            onSelect = { experienceLevel = it }
                        )

                        Text("Interview Type", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.interviewTypes,
                            selected = interviewType,
                            onSelect = { interviewType = it }
                        )

                        Text("Difficulty", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.interviewDifficulties,
                            selected = difficulty,
                            onSelect = { difficulty = it }
                        )

                        Text("Interview Language", style = MaterialTheme.typography.titleMedium)
                        ScrollableChipPicker(
                            options = FluentLoopCatalog.supportedLanguages,
                            selected = language,
                            onSelect = { language = it }
                        )
                    }
                }
            }

            // What's Included Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("After your interview, you'll get:", style = MaterialTheme.typography.titleSmall)
                        InterviewHighlight("Communication, grammar & vocabulary scores")
                        InterviewHighlight("Specific strengths & areas to sharpen")
                        InterviewHighlight("Stronger phrasing & answer structure tips")
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        if (profile.premiumActive) {
                            onStartInterview(
                                InterviewConfig(
                                    position = position,
                                    experienceLevel = experienceLevel,
                                    language = language,
                                    difficulty = difficulty,
                                    interviewType = interviewType
                                )
                            )
                        } else {
                            onOpenPaywall()
                        }
                    },
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_interview_button")
                ) {
                    Icon(
                        imageVector = if (profile.premiumActive) Icons.Rounded.Badge else Icons.Rounded.Lock,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (profile.premiumActive) "Start Mock Interview" else "Unlock to Start Interview",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun InterviewHighlight(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}
