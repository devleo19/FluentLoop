package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCoachService
import com.example.data.ChatMessage
import com.example.data.ConversationRoom
import com.example.data.FREE_DAILY_AI_LIMIT
import com.example.data.FluentLoopRepository
import com.example.data.InterviewConfig
import com.example.data.MatchQueueEntry
import com.example.data.RoomMessage
import com.example.data.SessionFeedbackReport
import com.example.data.SpeakingScenario
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "FluentLoopVM"

data class AiSessionState(
    val active: Boolean = false,
    val isInterview: Boolean = false,
    val scenario: SpeakingScenario? = null,
    val interviewConfig: InterviewConfig? = null,
    val language: String = "English",
    val proficiencyLevel: String = "Intermediate",
    val messages: List<ChatMessage> = emptyList(),
    val streamingReply: String = "",
    val sending: Boolean = false,
    val generatingReport: Boolean = false,
    val startedAtMs: Long = 0L,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FluentLoopViewModel(
    private val currentUserId: String,
    private val initialDisplayName: String?,
    private val repository: FluentLoopRepository,
    private val aiCoach: AiCoachService = AiCoachService()
) : ViewModel() {

    private fun <T> kotlinx.coroutines.flow.Flow<T>.toSafeUiState(
        fallbackMsg: String
    ): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: fallbackMsg))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeProfile()
        .toSafeUiState("Unable to load your profile.")

    val sessionsState = repository.observeSessions()
        .toSafeUiState("Unable to load your practice history.")

    val blockedIds: StateFlow<Set<String>> = repository.observeBlockedUserIds()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val myQueueEntry: StateFlow<MatchQueueEntry?> = repository.observeMyQueueEntry()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val waitingPartners: StateFlow<List<MatchQueueEntry>> = repository.observeWaitingPartners()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeRooms: StateFlow<List<ConversationRoom>> = repository.observeActiveRooms()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedRoomId = MutableStateFlow<String?>(null)
    val selectedRoomId: StateFlow<String?> = _selectedRoomId.asStateFlow()

    val currentRoom: StateFlow<ConversationRoom?> = _selectedRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(null)
            else repository.observeRoom(roomId)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentRoomMessages: StateFlow<List<RoomMessage>> = _selectedRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeRoomMessages(roomId)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _aiSession = MutableStateFlow(AiSessionState())
    val aiSession: StateFlow<AiSessionState> = _aiSession.asStateFlow()

    private val _latestReport = MutableStateFlow<SessionFeedbackReport?>(null)
    val latestReport: StateFlow<SessionFeedbackReport?> = _latestReport.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _matchingBusy = MutableStateFlow(false)
    val matchingBusy: StateFlow<Boolean> = _matchingBusy.asStateFlow()

    private val _showPaywall = MutableStateFlow(false)
    val showPaywall: StateFlow<Boolean> = _showPaywall.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName)
        }
    }

    private fun currentProfile(): UserProfile =
        (profileState.value as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun dismissReport() {
        _latestReport.value = null
    }

    fun openPaywall() {
        _showPaywall.value = true
    }

    fun dismissPaywall() {
        _showPaywall.value = false
    }

    fun openRoom(roomId: String) {
        _selectedRoomId.value = roomId
    }

    fun closeRoom() {
        _selectedRoomId.value = null
    }

    fun updatePreferences(
        displayName: String,
        language: String,
        level: String,
        interests: List<String>
    ) {
        viewModelScope.launch {
            val result = repository.updatePreferences(displayName, language, level, interests)
            _bannerMessage.value = if (result.isSuccess) {
                "Preferences saved!"
            } else {
                "Could not save preferences right now."
            }
        }
    }

    // --- Smart Speaking Matchmaking ---

    fun startSmartMatch(
        language: String,
        level: String,
        activityType: String,
        sessionMinutes: Int,
        interests: List<String>
    ) {
        if (_matchingBusy.value) return
        viewModelScope.launch {
            _matchingBusy.value = true
            val profile = currentProfile()
            val result = repository.findPartnerOrEnqueue(
                displayName = profile.displayName.ifBlank { initialDisplayName ?: "Learner" },
                language = language,
                proficiencyLevel = level,
                activityType = activityType,
                sessionMinutes = sessionMinutes,
                interests = interests,
                blockedIds = blockedIds.value
            )
            _matchingBusy.value = false
            result.onSuccess { matchedRoomId ->
                if (!matchedRoomId.isNullOrBlank()) {
                    _selectedRoomId.value = matchedRoomId
                    _bannerMessage.value = "Partner found! You're in a live speaking room."
                } else {
                    _bannerMessage.value = "You're in the smart queue—we'll pair you automatically, or chat with Loop AI right now!"
                }
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Matchmaking hit a snag. Try again!"
            }
        }
    }

    fun cancelMatchQueue() {
        viewModelScope.launch {
            repository.cancelQueue()
                .onSuccess { _bannerMessage.value = "Left the matchmaking queue." }
                .onFailure { _bannerMessage.value = "Could not leave queue right now." }
        }
    }

    fun sendLiveRoomMessage(text: String) {
        val room = currentRoom.value ?: return
        val profile = currentProfile()
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendRoomMessage(
                roomId = room.id,
                memberUids = room.memberUids,
                senderName = profile.displayName.ifBlank { "Learner" },
                text = text
            ).onFailure {
                _bannerMessage.value = "Message failed to send."
            }
        }
    }

    fun toggleLiveRoomVideo() {
        val room = currentRoom.value ?: return
        viewModelScope.launch {
            repository.toggleRoomVideo(room.id, !room.videoEnabled)
        }
    }

    fun finishLiveRoom(durationSeconds: Long, confidenceRating: Int) {
        val room = currentRoom.value ?: return
        val msgCount = currentRoomMessages.value.count { it.senderId == currentUserId }.toLong()
        viewModelScope.launch {
            repository.completeRoom(room.id)
            val report = SessionFeedbackReport(
                title = "${room.activityType} with Partner",
                category = room.activityType,
                sessionType = "LIVE_PARTNER",
                language = room.language,
                proficiencyLevel = room.proficiencyLevel,
                durationSeconds = durationSeconds.coerceAtLeast(30L),
                messageCount = msgCount,
                confidenceScore = confidenceRating.coerceIn(0, 100),
                grammarScore = (confidenceRating + 2).coerceIn(0, 100),
                vocabularyScore = (confidenceRating + 4).coerceIn(0, 100),
                fluencySummary = "Nice real-time speaking session! Showing up and talking with another learner is the fastest way to build lasting confidence.",
                strengths = listOf("Practiced live back-and-forth speaking", "Stayed engaged for the session"),
                improvements = listOf("Try adding one follow-up question after each answer"),
                betterStructureTip = "Use the 'Answer + Example + Question' rhythm to keep live chats effortless.",
                corrections = emptyList()
            )
            repository.saveSessionAndProgress(report, currentProfile())
            _selectedRoomId.value = null
            _latestReport.value = report
        }
    }

    fun blockAndReportPartner(
        reportedUserId: String,
        roomId: String?,
        reason: String,
        details: String
    ) {
        viewModelScope.launch {
            repository.submitReport(reportedUserId, roomId, reason, details)
            repository.blockUser(reportedUserId, reason)
            if (roomId != null) {
                repository.completeRoom(roomId)
                _selectedRoomId.value = null
            }
            _bannerMessage.value = "Partner reported and blocked. Your safety comes first."
        }
    }

    // --- AI Conversation Partner ---

    fun startAiScenario(scenario: SpeakingScenario) {
        val profile = currentProfile()
        if (scenario.premiumOnly && !profile.premiumActive) {
            _showPaywall.value = true
            return
        }
        if (!profile.premiumActive && profile.dailyAiSessionsUsed >= FREE_DAILY_AI_LIMIT) {
            _showPaywall.value = true
            _bannerMessage.value = "You used all $FREE_DAILY_AI_LIMIT Free AI chats for today. Unlock Premium for unlimited speaking!"
            return
        }

        viewModelScope.launch {
            repository.incrementAiSessionsUsed()
        }

        _aiSession.value = AiSessionState(
            active = true,
            isInterview = false,
            scenario = scenario,
            language = profile.preferredLanguage,
            proficiencyLevel = profile.proficiencyLevel,
            messages = listOf(
                ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = scenario.opener
                )
            ),
            startedAtMs = System.currentTimeMillis()
        )
    }

    // --- AI HR Interviewer (Premium) ---

    fun startInterview(config: InterviewConfig) {
        val profile = currentProfile()
        if (!profile.premiumActive) {
            _showPaywall.value = true
            return
        }
        if (!profile.canStartInterview()) {
            _bannerMessage.value = "No interview available today: one interview day, then two days off."
            return
        }
        if (claimingInterview) return
        claimingInterview = true

        viewModelScope.launch {
            val claimed = repository.claimInterview()
            claimingInterview = false
            if (claimed.isSuccess) {
                openInterview(config)
            } else {
                _bannerMessage.value = "Could not start the interview. Please try again."
            }
        }
    }

    private var claimingInterview = false

    private fun openInterview(config: InterviewConfig) {
        val greeting = aiCoach.openingInterviewGreeting(config)
        _aiSession.value = AiSessionState(
            active = true,
            isInterview = true,
            interviewConfig = config,
            language = config.language,
            proficiencyLevel = config.experienceLevel,
            messages = listOf(
                ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = greeting
                )
            ),
            startedAtMs = System.currentTimeMillis()
        )
    }

    fun sendAiMessage(rawText: String, onCompletedReply: (String) -> Unit = {}) {
        val text = rawText.trim()
        val state = _aiSession.value
        if (!state.active || state.sending || text.isEmpty()) return

        val userMsg = ChatMessage(UUID.randomUUID().toString(), isUser = true, text = text)
        val historyBefore = state.messages
        _aiSession.value = state.copy(
            messages = historyBefore + userMsg,
            sending = true,
            streamingReply = "",
            error = null
        )

        viewModelScope.launch {
            try {
                val finalReply = if (state.isInterview && state.interviewConfig != null) {
                    aiCoach.streamInterviewReply(
                        config = state.interviewConfig,
                        history = historyBefore,
                        userMessage = text,
                        onPartial = { partial ->
                            _aiSession.value = _aiSession.value.copy(streamingReply = partial)
                        }
                    )
                } else if (state.scenario != null) {
                    aiCoach.streamPartnerReply(
                        scenario = state.scenario,
                        language = state.language,
                        proficiencyLevel = state.proficiencyLevel,
                        history = historyBefore,
                        userMessage = text,
                        onPartial = { partial ->
                            _aiSession.value = _aiSession.value.copy(streamingReply = partial)
                        }
                    )
                } else {
                    ""
                }

                if (finalReply.isBlank()) {
                    _aiSession.value = _aiSession.value.copy(
                        sending = false,
                        streamingReply = "",
                        error = "Loop returned an empty reply. Please try sending that again."
                    )
                    return@launch
                }

                val aiMsg = ChatMessage(UUID.randomUUID().toString(), isUser = false, text = finalReply)
                _aiSession.value = _aiSession.value.copy(
                    messages = _aiSession.value.messages + aiMsg,
                    sending = false,
                    streamingReply = ""
                )
                onCompletedReply(finalReply)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI reply timed out", e)
                _aiSession.value = _aiSession.value.copy(
                    sending = false,
                    streamingReply = "",
                    error = "Response timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat error", e)
                _aiSession.value = _aiSession.value.copy(
                    sending = false,
                    streamingReply = "",
                    error = e.localizedMessage ?: "Couldn't reach AI coach right now."
                )
            }
        }
    }

    fun finishAiSessionAndEvaluate() {
        val state = _aiSession.value
        if (!state.active || state.generatingReport) return
        val userTurns = state.messages.count { it.isUser }
        if (userTurns == 0) {
            _aiSession.value = AiSessionState()
            return
        }

        _aiSession.value = state.copy(generatingReport = true, error = null)
        viewModelScope.launch {
            try {
                val duration = ((System.currentTimeMillis() - state.startedAtMs) / 1000L)
                    .coerceIn(15L, 7200L)
                val title = if (state.isInterview && state.interviewConfig != null) {
                    "${state.interviewConfig.position} (${state.interviewConfig.interviewType})"
                } else {
                    state.scenario?.title ?: "AI Conversation"
                }
                val category = if (state.isInterview && state.interviewConfig != null) {
                    state.interviewConfig.interviewType
                } else {
                    state.scenario?.category ?: "Daily Conversations"
                }
                val sessionType = if (state.isInterview) "AI_INTERVIEW" else "AI_PARTNER"

                val report = aiCoach.generateFeedbackReport(
                    title = title,
                    category = category,
                    sessionType = sessionType,
                    language = state.language,
                    proficiencyLevel = state.proficiencyLevel,
                    durationSeconds = duration,
                    transcript = state.messages,
                    interviewConfig = state.interviewConfig
                )
                repository.saveSessionAndProgress(report, currentProfile())
                _aiSession.value = AiSessionState()
                _latestReport.value = report
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Feedback report timed out", e)
                _aiSession.value = _aiSession.value.copy(
                    generatingReport = false,
                    error = "Feedback generation timed out. Please try ending again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Feedback report failed", e)
                _aiSession.value = _aiSession.value.copy(
                    generatingReport = false,
                    error = e.localizedMessage ?: "Couldn't generate feedback report right now."
                )
            }
        }
    }

    fun exitAiSessionWithoutReport() {
        _aiSession.value = AiSessionState()
    }
}
