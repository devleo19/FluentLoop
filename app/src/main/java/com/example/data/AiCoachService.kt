package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiCoachService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiCoachService {

    private val reportSchema = Schema.obj(
        properties = mapOf(
            "confidenceScore" to Schema.integer(description = "Speaking confidence score from 0 to 100"),
            "grammarScore" to Schema.integer(description = "Grammar accuracy score from 0 to 100"),
            "vocabularyScore" to Schema.integer(description = "Vocabulary richness score from 0 to 100"),
            "fluencySummary" to Schema.string(description = "Encouraging 2-3 sentence overall evaluation"),
            "strengths" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concrete strengths demonstrated by the learner"
            ),
            "improvements" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 friendly, actionable areas to improve"
            ),
            "betterStructureTip" to Schema.string(description = "One concrete example showing a clearer or stronger phrasing"),
            "corrections" to Schema.array(
                items = Schema.string(),
                description = "Up to 5 short corrections formatted as 'Said -> Better (why)'"
            )
        )
    )

    private fun reportConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = reportSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = reportConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = reportConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            maxOutputTokens = 1024
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamPartnerReply(
        scenario: SpeakingScenario,
        language: String,
        proficiencyLevel: String,
        history: List<ChatMessage>,
        userMessage: String,
        onPartial: (String) -> Unit
    ): String {
        val systemPrompt = buildString {
            appendLine(scenario.systemPrompt)
            appendLine("Target language: $language. Learner proficiency: $proficiencyLevel.")
            appendLine("Rules:")
            appendLine("- Speak naturally and warmly in $language, keeping replies concise (2-4 sentences).")
            appendLine("- Adapt vocabulary and sentence speed to a $proficiencyLevel learner.")
            appendLine("- Do NOT interrupt or correct grammar mid-conversation. Prioritize natural flow and confidence!")
            appendLine("- Always end with one natural, encouraging follow-up question.")
        }

        val chatHistory: List<Content> = history.map { msg ->
            content(if (msg.isUser) "user" else "model") { text(msg.text) }
        }

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamInterviewReply(
        config: InterviewConfig,
        history: List<ChatMessage>,
        userMessage: String,
        onPartial: (String) -> Unit
    ): String {
        val systemPrompt = buildString {
            appendLine("You are Alex, a warm yet realistic professional HR interviewer conducting a ${config.interviewType} for a ${config.position} role.")
            appendLine("Candidate experience level: ${config.experienceLevel}. Difficulty: ${config.difficulty}. Interview language: ${config.language}.")
            appendLine("Rules:")
            appendLine("- Conduct the interview naturally in ${config.language} with realistic job-specific questions.")
            appendLine("- Acknowledge the candidate's previous answer briefly, then ask ONE thoughtful follow-up or next question.")
            appendLine("- Keep replies concise (2-4 sentences) so the candidate does most of the talking.")
            appendLine("- Do NOT stop to give grammar corrections during the interview; save detailed evaluation for the post-interview report.")
        }

        val chatHistory: List<Content> = history.map { msg ->
            content(if (msg.isUser) "user" else "model") { text(msg.text) }
        }

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateFeedbackReport(
        title: String,
        category: String,
        sessionType: String,
        language: String,
        proficiencyLevel: String,
        durationSeconds: Long,
        transcript: List<ChatMessage>,
        interviewConfig: InterviewConfig? = null
    ): SessionFeedbackReport {
        val formattedTranscript = transcript.joinToString("\n") { msg ->
            val speaker = if (msg.isUser) "Learner" else "Coach"
            "$speaker: ${msg.text}"
        }.take(6000)

        val prompt = buildString {
            if (sessionType == "AI_INTERVIEW" && interviewConfig != null) {
                appendLine("Evaluate this mock ${interviewConfig.interviewType} for the ${interviewConfig.position} position (${interviewConfig.experienceLevel}, ${interviewConfig.difficulty}).")
            } else {
                appendLine("Evaluate this $language speaking practice session ('$title', category: $category, level: $proficiencyLevel).")
            }
            appendLine("Be warm, encouraging, specific, and focus on helping a shy speaker grow confident.")
            appendLine("Identify real grammar/vocabulary mistakes from the learner's lines (or praise good usage if short).")
            appendLine("Transcript:")
            appendLine(formattedTranscript)
        }

        val jsonString = runWithFallback(primaryReportModel, fallbackReportModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonString)
        val strengthsArr = json.optJSONArray("strengths")
        val improvementsArr = json.optJSONArray("improvements")
        val correctionsArr = json.optJSONArray("corrections")

        val strengths = strengthsArr?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.orEmpty()
        val improvements = improvementsArr?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.orEmpty()
        val corrections = correctionsArr?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.orEmpty()

        return SessionFeedbackReport(
            title = title,
            category = category,
            sessionType = sessionType,
            language = language,
            proficiencyLevel = proficiencyLevel,
            durationSeconds = durationSeconds,
            messageCount = transcript.count { it.isUser }.toLong(),
            confidenceScore = json.optInt("confidenceScore", 70).coerceIn(0, 100),
            grammarScore = json.optInt("grammarScore", 68).coerceIn(0, 100),
            vocabularyScore = json.optInt("vocabularyScore", 70).coerceIn(0, 100),
            fluencySummary = json.optString("fluencySummary", "Great speaking effort! Keep showing up consistently."),
            strengths = strengths,
            improvements = improvements,
            betterStructureTip = json.optString("betterStructureTip", ""),
            corrections = corrections
        )
    }

    fun openingInterviewGreeting(config: InterviewConfig): String =
        "Hello! Welcome to your ${config.interviewType} for the ${config.position} role. Take a breath—there's no rush here. To start us off, could you tell me a little about yourself and what draws you to this position?"
}
