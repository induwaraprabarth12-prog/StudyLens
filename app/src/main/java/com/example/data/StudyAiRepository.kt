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

private const val TAG = "StudyAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

private const val SYSTEM_INSTRUCTION =
    "You are StudyLens, an expert academic tutor and study guide synthesizer. " +
        "Transform the provided document or study notes into a clear, accurate, well-structured study guide. " +
        "Stay strictly grounded in the provided material. Write concise, scannable language tailored for active learning. " +
        "Always generate EXACTLY 5 multiple-choice quiz questions with 4 distinct answer choices each, " +
        "testing genuine comprehension rather than trivial wording. Verify that correctIndex (0-3) accurately matches the right option."

private val studyGuideSchema = Schema.obj(
    properties = mapOf(
        "title" to Schema.string(description = "A concise 3 to 7 word title describing the topic."),
        "estimatedReadMinutes" to Schema.integer(description = "Estimated minutes to read the summary and key points (1 to 15)."),
        "summaryParagraphs" to Schema.array(
            items = Schema.string(),
            description = "2 to 3 crisp, well-written paragraphs summarizing the core concepts clearly.",
        ),
        "keyPoints" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "heading" to Schema.string(description = "Short 2 to 5 word bold label for the takeaway."),
                    "detail" to Schema.string(description = "One clear sentence explaining the takeaway accurately."),
                ),
            ),
            description = "5 to 7 high-yield bullet takeaways extracted from the material.",
        ),
        "quiz" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "question" to Schema.string(description = "Clear comprehension question based on the material."),
                    "options" to Schema.array(
                        items = Schema.string(),
                        description = "Exactly 4 distinct plausible answer choices.",
                    ),
                    "correctIndex" to Schema.integer(description = "Zero-based index (0, 1, 2, or 3) of the single correct option."),
                    "explanation" to Schema.string(description = "Concise 1 to 2 sentence explanation of why the correct option is right."),
                ),
            ),
            description = "EXACTLY 5 multiple-choice questions covering distinct key ideas from the material.",
        ),
    ),
)

class StudyAiRepository {

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = studyGuideSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires LOW (rejects MINIMAL with HTTP 400).
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateFromText(
        text: String,
        sourceLabel: String = "Pasted Notes",
        onProgressStage: (Int) -> Unit = {},
    ): StudyGuide {
        val prompt = content {
            text(
                "Analyze the following study material and generate a structured JSON study guide with " +
                    "a clear summary (2-3 paragraphs), 5-7 key takeaways, and EXACTLY 5 multiple-choice " +
                    "quiz questions (4 options each, 0-based correctIndex, and concise explanation).\n\n" +
                    "STUDY MATERIAL:\n${text.trim()}"
            )
        }
        return executeStudyGeneration(prompt, sourceLabel, onProgressStage)
    }

    suspend fun generateFromPdf(
        pdf: SelectedPdf,
        onProgressStage: (Int) -> Unit = {},
    ): StudyGuide {
        val prompt = content {
            inlineData(pdf.bytes, "application/pdf")
            text(
                "Analyze this PDF document carefully and generate a structured JSON study guide with " +
                    "a clear summary (2-3 paragraphs), 5-7 key takeaways, and EXACTLY 5 multiple-choice " +
                    "quiz questions (4 options each, 0-based correctIndex, and concise explanation)."
            )
        }
        return executeStudyGeneration(prompt, pdf.name, onProgressStage)
    }

    private suspend fun executeStudyGeneration(
        prompt: Content,
        sourceLabel: String,
        onProgressStage: (Int) -> Unit,
    ): StudyGuide {
        onProgressStage(0)
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            var stageAdvancedToSynth = false
            var stageAdvancedToQuiz = false
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    if (!stageAdvancedToSynth && buffer.length > 80) {
                        stageAdvancedToSynth = true
                        onProgressStage(1)
                    }
                    if (!stageAdvancedToQuiz && buffer.contains("\"quiz\"")) {
                        stageAdvancedToQuiz = true
                        onProgressStage(2)
                    }
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        return parseStudyGuide(rawJson, sourceLabel)
    }

    private fun parseStudyGuide(jsonString: String, sourceLabel: String): StudyGuide {
        val root = JSONObject(jsonString)
        val title = root.optString("title", "Study Guide").ifBlank { "Study Guide" }
        val estimatedMinutes = root.optInt("estimatedReadMinutes", 3).coerceIn(1, 30)

        val summaryArray = root.getJSONArray("summaryParagraphs")
        val summaryParagraphs = buildList {
            for (i in 0 until summaryArray.length()) {
                val p = summaryArray.optString(i).trim()
                if (p.isNotEmpty()) add(p)
            }
        }
        if (summaryParagraphs.isEmpty()) {
            throw IllegalStateException("No summary content was generated.")
        }

        val keyPointsArray = root.getJSONArray("keyPoints")
        val keyPoints = buildList {
            for (i in 0 until keyPointsArray.length()) {
                val obj = keyPointsArray.getJSONObject(i)
                val heading = obj.optString("heading").trim()
                val detail = obj.optString("detail").trim()
                if (heading.isNotEmpty() || detail.isNotEmpty()) {
                    add(
                        KeyPoint(
                            heading = heading.ifEmpty { "Takeaway ${i + 1}" },
                            detail = detail,
                        )
                    )
                }
            }
        }

        val quizArray = root.getJSONArray("quiz")
        val quiz = buildList {
            for (i in 0 until quizArray.length()) {
                val obj = quizArray.getJSONObject(i)
                val question = obj.optString("question").trim()
                val optionsArray = obj.getJSONArray("options")
                val options = (0 until optionsArray.length())
                    .map { optionsArray.optString(it).trim() }
                    .filter { it.isNotEmpty() }
                if (question.isNotEmpty() && options.size >= 2) {
                    val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
                    val explanation = obj.optString("explanation").trim()
                    add(
                        QuizQuestion(
                            id = i,
                            question = question,
                            options = options,
                            correctIndex = correctIdx,
                            explanation = explanation,
                        )
                    )
                }
            }
        }

        if (quiz.isEmpty()) {
            throw IllegalStateException("Quiz questions could not be generated. Please retry.")
        }

        return StudyGuide(
            title = title,
            sourceLabel = sourceLabel,
            estimatedReadMinutes = estimatedMinutes,
            summaryParagraphs = summaryParagraphs,
            keyPoints = keyPoints,
            quiz = quiz.take(5),
        )
    }
}
