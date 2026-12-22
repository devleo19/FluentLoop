package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConversationRoom
import com.example.data.FREE_DAILY_AI_LIMIT
import com.example.data.PracticeSession
import com.example.data.UserProfile
import com.example.ui.components.PremiumBadge
import com.example.ui.components.ScoreGaugePill

@Composable
fun HomeScreen(
    profile: UserProfile,
    recentSessions: List<PracticeSession>,
    activeRooms: List<ConversationRoom>,
    onOpenFindPartner: () -> Unit,
    onOpenAiPractice: () -> Unit,
    onOpenInterviewLab: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onOpenPaywall: () -> Unit
) {
    val firstName = profile.displayName.substringBefore(" ").ifBlank { "Friend" }
    val recommendation = buildRecommendation(profile)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Greeting & Plan Pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hey, $firstName!",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ready to speak ${profile.preferredLanguage} today?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${profile.streakDays}d",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        if (!profile.premiumActive) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onOpenPaywall() }
                                    .testTag("home_upgrade_pill")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    PremiumBadge()
                                }
                            }
                        }
                    }
                }
            }

            // Hero Mascot Card
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mascot_hero),
                            contentDescription = "Loop mascot ready to chat",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colorStops = arrayOf(
                                            0.0f to MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
                                            0.55f to MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                                            1.0f to Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.66f)
                                .padding(18.dp)
                                .align(Alignment.CenterStart)
                        ) {
                            Text(
                                text = "Loop is ready!",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (profile.premiumActive) {
                                    "Unlimited AI chats & HR interviews unlocked."
                                } else {
                                    "${(FREE_DAILY_AI_LIMIT - profile.dailyAiSessionsUsed).coerceAtLeast(0)} of $FREE_DAILY_AI_LIMIT free AI chats left today."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onOpenAiPractice,
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("hero_start_speaking_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Speak Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Active live room banner if matched!
            if (activeRooms.isNotEmpty()) {
                item {
                    val room = activeRooms.first()
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onOpenRoom(room.id) }
                            .testTag("home_active_room_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Room Ready!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "${room.activityType} • ${room.language}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Join room",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            // Quick Action Tiles
            item {
                Text(
                    text = "Choose Your Practice",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickPracticeCard(
                        title = "Find Partner",
                        subtitle = "Live match",
                        icon = Icons.Rounded.Forum,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenFindPartner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_find_partner")
                    )
                    QuickPracticeCard(
                        title = "AI Chat",
                        subtitle = "Roleplays",
                        icon = Icons.Rounded.AutoAwesome,
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onOpenAiPractice,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_ai_practice")
                    )
                    QuickPracticeCard(
                        title = "Interview",
                        subtitle = "HR coach",
                        icon = Icons.Rounded.Badge,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        accent = MaterialTheme.colorScheme.primary,
                        showPro = !profile.premiumActive,
                        onClick = onOpenInterviewLab,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_interview_lab")
                    )
                }
            }

            // Confidence Progress Row
            item {
                Text(
                    text = "Your Speaking Pulse",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScoreGaugePill(
                        label = "Confidence",
                        score = profile.confidenceScore.toInt(),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    ScoreGaugePill(
                        label = "Grammar",
                        score = profile.grammarScore.toInt(),
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    ScoreGaugePill(
                        label = "Vocab",
                        score = profile.vocabScore.toInt(),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Personalized Recommendation Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            when (recommendation.target) {
                                "partner" -> onOpenFindPartner()
                                "interview" -> onOpenInterviewLab()
                                else -> onOpenAiPractice()
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PICKED FOR YOU",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = recommendation.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = recommendation.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open recommendation",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Recent Sessions
            item {
                Text(
                    text = "Recent Sessions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (recentSessions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Your first chat starts your streak!",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Try a 5-minute warm-up with Loop AI or match with another learner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recentSessions.take(4), key = { it.id }) { session ->
                    RecentSessionRow(session = session)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

private data class Recommendation(val title: String, val body: String, val target: String)

private fun buildRecommendation(profile: UserProfile): Recommendation = when {
    profile.completedConversations == 0L -> Recommendation(
        title = "Warm up with Cozy Café Catch-Up",
        body = "Low-pressure 5-minute AI chat designed for shy speakers.",
        target = "ai"
    )
    profile.confidenceScore < 65L -> Recommendation(
        title = "Try a Live Daily Conversation",
        body = "Short real-time chats with peers boost speaking confidence fastest.",
        target = "partner"
    )
    profile.completedInterviews == 0L -> Recommendation(
        title = "Step into the Interview Lab",
        body = "Practice answering HR questions naturally before your next interview.",
        target = "interview"
    )
    else -> Recommendation(
        title = "Challenge yourself with a Roleplay",
        body = "Push your vocabulary with workplace or debate prompts.",
        target = "ai"
    )
}

@Composable
private fun QuickPracticeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    container: Color,
    accent: Color,
    showPro: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = container,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (showPro) {
                    PremiumBadge()
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentSessionRow(session: PracticeSession) {
    val badgeColor = when (session.sessionType) {
        "AI_INTERVIEW" -> MaterialTheme.colorScheme.primaryContainer
        "LIVE_PARTNER" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val icon = when (session.sessionType) {
        "AI_INTERVIEW" -> Icons.Rounded.Badge
        "LIVE_PARTNER" -> Icons.Rounded.Forum
        else -> Icons.Rounded.AutoAwesome
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${session.category} • ${(session.durationSeconds / 60).coerceAtLeast(1)} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "${session.confidenceScore}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
