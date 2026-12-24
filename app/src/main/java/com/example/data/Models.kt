package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp


@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Learner",
    val preferredLanguage: String = "English",
    val proficiencyLevel: String = "Intermediate",
    val interests: List<String> = listOf("Travel", "Daily Life", "Tech"),
    val subscriptionTier: String = "FREE",
    val dailyAiSessionsUsed: Long = 0L,
    val totalSpeakingMinutes: Long = 0L,
    val completedConversations: Long = 0L,
    val completedInterviews: Long = 0L,
    val vocabScore: Long = 52L,
    val grammarScore: Long = 55L,
    val confidenceScore: Long = 48L,
    val streakDays: Long = 0L,
    val weeklyMinutes: List<Long> = listOf(0L, 0L, 0L, 0L, 0L, 0L, 0L),
    // Written only by the admin (payment approval).
    val subscriptionStartedAt: Timestamp? = null,
    val subscriptionEndsAt: Timestamp? = null,
    val lastInterviewAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val premiumActive: Boolean
        get() = subscriptionTier == "PREMIUM" &&
            (subscriptionEndsAt?.toDate()?.time ?: 0L) > System.currentTimeMillis()

    /** One interview day, then two days off. Firestore rules enforce the same schedule. */
    fun canStartInterview(now: Long = System.currentTimeMillis()): Boolean {
        val start = subscriptionStartedAt?.toDate()?.time ?: return false
        if (!premiumActive || now < start) return false
        val day = (now - start) / DAY_MS
        val lastInterview = lastInterviewAt?.toDate()?.time ?: 0L
        return day % 3 == 0L && lastInterview < start + day * DAY_MS
    }
}

private const val DAY_MS = 86_400_000L

@Keep
@IgnoreExtraProperties
data class PracticeSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionType: String = "AI_PARTNER",
    val title: String = "",
    val category: String = "",
    val language: String = "English",
    val proficiencyLevel: String = "Intermediate",
    val durationSeconds: Long = 0L,
    val messageCount: Long = 0L,
    val confidenceScore: Long = 0L,
    val grammarScore: Long = 0L,
    val vocabularyScore: Long = 0L,
    val fluencySummary: String = "",
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val betterStructureTip: String = "",
    val corrections: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUserId: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchQueueEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val language: String = "English",
    val proficiencyLevel: String = "Intermediate",
    val activityType: String = "Daily Conversations",
    val sessionMinutes: Long = 10L,
    val interests: List<String> = emptyList(),
    val status: String = "WAITING",
    val roomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationRoom(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val hostUserId: String = "",
    val language: String = "English",
    val proficiencyLevel: String = "Intermediate",
    val activityType: String = "Daily Conversations",
    val topicPrompt: String = "",
    val durationMinutes: Long = 10L,
    val status: String = "ACTIVE",
    val videoEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class SessionFeedbackReport(
    val title: String,
    val category: String,
    val sessionType: String,
    val language: String,
    val proficiencyLevel: String,
    val durationSeconds: Long,
    val messageCount: Long,
    val confidenceScore: Int,
    val grammarScore: Int,
    val vocabularyScore: Int,
    val fluencySummary: String,
    val strengths: List<String>,
    val improvements: List<String>,
    val betterStructureTip: String,
    val corrections: List<String>
)

data class SpeakingScenario(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val opener: String,
    val systemPrompt: String,
    val suggestedMinutes: Int,
    val premiumOnly: Boolean = false
)

data class InterviewConfig(
    val position: String = "Call Center Agent",
    val experienceLevel: String = "Beginner",
    val language: String = "English",
    val difficulty: String = "Standard",
    val interviewType: String = "HR Interview"
)

data class Achievement(
    val id: String,
    val title: String,
    val subtitle: String,
    val unlocked: Boolean
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object FluentLoopCatalog {
    val supportedLanguages = listOf("English", "Spanish", "French", "German", "Japanese", "Arabic")
    val proficiencyLevels = listOf("Beginner", "Intermediate", "Upper-Intermediate", "Advanced")
    val sessionDurations = listOf(5, 10, 15, 20)
    val availableInterests = listOf(
        "Travel", "Daily Life", "Tech", "Movies", "Food",
        "Career", "Sports", "Music", "Gaming", "Startups"
    )
    val roomActivities = listOf(
        "Daily Conversations",
        "Funny Scenarios",
        "Roleplays",
        "Debates",
        "Change My Mind"
    )

    val interviewPositions = listOf(
        "Call Center Agent",
        "Software Developer",
        "Sales Representative",
        "Customer Support",
        "Marketing Specialist",
        "Project Manager",
        "UI/UX Designer",
        "Data Analyst"
    )
    val experienceLevels = listOf("Beginner", "Intermediate", "Experienced")
    val interviewDifficulties = listOf("Warm-Up", "Standard", "Challenging")
    val interviewTypes = listOf("HR Interview", "Technical Interview", "General Interview")

    val reportReasons = listOf(
        "Harassment or disrespectful behavior",
        "Inappropriate language or content",
        "Spam or off-topic promotion",
        "Safety concern"
    )

    val scenarios = listOf(
        SpeakingScenario(
            id = "daily_coffee",
            title = "Cozy Café Catch-Up",
            category = "Daily Conversations",
            description = "Chat about your weekend, favorite coffee, and relaxing routines.",
            opener = "Hey! I'm Loop, your speaking buddy. Grab a virtual latte—how's your week going so far?",
            systemPrompt = "You are Loop, a warm, upbeat café friend helping the user practice natural everyday conversation.",
            suggestedMinutes = 10
        ),
        SpeakingScenario(
            id = "roleplay_food",
            title = "Ordering at a Bistro",
            category = "Roleplays",
            description = "Order a meal, ask about ingredients, and politely request a table change.",
            opener = "Welcome to Bistro Sunnyside! I have a table near the window or on the patio. Which would you prefer?",
            systemPrompt = "You are a friendly waiter at Bistro Sunnyside. Roleplay ordering food, specials, dietary preferences, and paying the bill naturally.",
            suggestedMinutes = 10
        ),
        SpeakingScenario(
            id = "roleplay_travel",
            title = "Airport Check-In Twist",
            category = "Roleplays",
            description = "Handle seat upgrades, carry-on weight, and finding your gate calmly.",
            opener = "Good morning! Flying somewhere exciting today? May I see your passport and know if you prefer a window or aisle seat?",
            systemPrompt = "You are a cheerful airline check-in agent. Guide the traveler through luggage, seat choice, and a mild gate change twist.",
            suggestedMinutes = 10
        ),
        SpeakingScenario(
            id = "funny_time",
            title = "Explaining Wi-Fi to a Time Traveler",
            category = "Funny Scenarios",
            description = "A visitor from 1820 just borrowed your smartphone. Help them understand memes!",
            opener = "Excuse me, kind stranger! Why is this glowing glass rectangle shouting cat noises at me?!",
            systemPrompt = "You are a confused, hilarious time traveler from 1820 marveling at modern technology like Wi-Fi, smartphones, and pizza delivery.",
            suggestedMinutes = 10
        ),
        SpeakingScenario(
            id = "debate_remote",
            title = "Remote vs. Office Work",
            category = "Debates",
            description = "Defend your preference while responding to playful counterarguments.",
            opener = "Alright, friendly debate time! Do you think remote work beats working in an office, or do teams shine brighter face-to-face?",
            systemPrompt = "You are a playful, respectful debate partner. Gently challenge the user's stance with thoughtful counterpoints so they practice persuading.",
            suggestedMinutes = 15,
            premiumOnly = false
        ),
        SpeakingScenario(
            id = "cmm_morning",
            title = "Change My Mind: Night Owls Rule",
            category = "Change My Mind",
            description = "Try to convince Loop that mornings are actually better than late nights.",
            opener = "Change my mind: late-night thinkers are way more creative than early birds. Give me your strongest argument!",
            systemPrompt = "You playfully believe night owls are more creative and productive. React enthusiastically when the user makes strong points.",
            suggestedMinutes = 15,
            premiumOnly = true
        ),
        SpeakingScenario(
            id = "roleplay_workplace",
            title = "Pitching an Idea to Your Boss",
            category = "Roleplays",
            description = "Present a bold team idea clearly and respond to budget questions.",
            opener = "Thanks for booking this quick chat! I heard you have a fresh idea to improve our team's workflow—walk me through it.",
            systemPrompt = "You are a supportive yet sharp team manager listening to a workplace proposal. Ask practical follow-up questions about timeline and impact.",
            suggestedMinutes = 15,
            premiumOnly = true
        ),
        SpeakingScenario(
            id = "roleplay_networking",
            title = "Meet New People at a Meetup",
            category = "Roleplays",
            description = "Break the ice, introduce what you do, and keep small talk flowing naturally.",
            opener = "Hi there! I don't think we've met yet—I'm Loop. What brought you to tonight's meetup?",
            systemPrompt = "You are a friendly newcomer at a creative networking meetup. Keep small talk breezy, encouraging, and full of natural follow-ups.",
            suggestedMinutes = 10,
            premiumOnly = true
        )
    )

    private val roomQuestions = mapOf(
        "Daily Conversations" to listOf(
            "What's one small thing that made your week better?",
            "What does a normal day look like for you?",
            "What food could you eat every day?",
            "What did you want to be when you were a child?",
            "What do you do when you have a free day?",
            "Which place in your city do you like most?"
        ),
        "Funny Scenarios" to listOf(
            "If your pet could talk, what would it complain about?",
            "You wake up as the president for one day. What do you do first?",
            "What is the funniest excuse you can give for being late?",
            "If your phone could talk, what would it say about you?",
            "You can only speak in questions for one minute. Ask your partner something!"
        ),
        "Roleplays" to listOf(
            "One of you is a waiter, the other is a hungry customer. Order a meal.",
            "You are at the airport and your bag is lost. Talk to the staff.",
            "One of you is a tourist asking for directions. Help them.",
            "You are returning a broken phone to a shop. Explain the problem.",
            "One of you is a hotel receptionist. Check the guest in."
        ),
        "Debates" to listOf(
            "Should every job have a 4-day week?",
            "Is online study better than going to university?",
            "Is it better to live in a big city or a small town?",
            "Should phones be banned in class?",
            "Is money more important than free time?"
        ),
        "Change My Mind" to listOf(
            "Pineapple belongs on pizza. Change my mind!",
            "Cats are better than dogs. Change my mind!",
            "Winter is better than summer. Change my mind!",
            "Books are always better than movies. Change my mind!",
            "Mornings are the best part of the day. Change my mind!"
        ),
    )

    fun nextQuestion(activity: String, current: String): String {
        val questions = roomQuestions[activity] ?: roomQuestions.getValue("Daily Conversations")
        return questions.filter { it != current }.random()
    }

    fun starterPromptForActivity(activity: String): String = when (activity) {
        "Funny Scenarios" -> "Imagine your pet could speak for 10 minutes—what's the first complaint it would make?"
        "Roleplays" -> "You just checked into a sunny hotel, and your room has a surprise view. Start the conversation!"
        "Debates" -> "Should every job have a 4-day workweek, even with slightly longer days?"
        "Change My Mind" -> "Pineapple absolutely belongs on pizza. Convince me otherwise!"
        else -> "What's one small thing that instantly made your week brighter?"
    }

    fun computeAchievements(profile: UserProfile): List<Achievement> = listOf(
        Achievement(
            id = "first_chat",
            title = "Ice Breaker",
            subtitle = "Complete your first conversation",
            unlocked = profile.completedConversations >= 1
        ),
        Achievement(
            id = "minutes_30",
            title = "Voice Warm-Up",
            subtitle = "Practice speaking for 30+ minutes",
            unlocked = profile.totalSpeakingMinutes >= 30
        ),
        Achievement(
            id = "first_interview",
            title = "Interview Ready",
            subtitle = "Finish an AI HR Interview session",
            unlocked = profile.completedInterviews >= 1
        ),
        Achievement(
            id = "five_chats",
            title = "Loop Regular",
            subtitle = "Complete 5 speaking sessions",
            unlocked = profile.completedConversations + profile.completedInterviews >= 5
        ),
        Achievement(
            id = "confidence_70",
            title = "Bold Speaker",
            subtitle = "Reach 70+ speaking confidence",
            unlocked = profile.confidenceScore >= 70
        )
    )
}
