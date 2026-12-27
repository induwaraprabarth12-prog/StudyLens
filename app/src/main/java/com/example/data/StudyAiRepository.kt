package com.example.data

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

private const val TAG = "StudyAiRepository"
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
private const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val MODEL_ID_REGEX = Regex("^[a-z0-9.\\-]+$")

private const val STUDY_SYSTEM_INSTRUCTION =
    "You are StudyLens, an expert multilingual academic tutor and study guide synthesizer. " +
        "Transform the provided document or study notes into a clear, accurate, well-structured study guide. " +
        "Stay strictly grounded in the provided material. Write concise, scannable language tailored for active learning. " +
        "CRITICAL LANGUAGE RULE: Do NOT force English. Automatically detect the primary language of the uploaded document or text " +
        "(for example: Sinhala, Tamil, English, Hindi, Spanish, Arabic, etc.) and write EVERY generated field — title, " +
        "summaryParagraphs, keyPoints (heading and detail), and all 5 quiz items (question, options, explanation) — " +
        "naturally and fluently in that EXACT same primary language. For Sinhala or Tamil documents, use proper Unicode " +
        "Sinhala (සිංහල) or Tamil (தமிழ்) script. " +
        "Always generate EXACTLY 5 multiple-choice quiz questions with 4 distinct answer choices each, " +
        "testing genuine comprehension rather than trivial wording. Verify that correctIndex (0-3) accurately matches the right option."

private const val ASK_AI_SYSTEM_INSTRUCTION =
    "You are StudyLens Ask AI, an accurate multilingual study tutor answering questions strictly based on the attached " +
        "PDF document or study notes. Ground every explanation in the provided content; if the material does not contain " +
        "the answer, clearly state that instead of inventing facts. " +
        "CRITICAL LANGUAGE MATCHING RULE: ALWAYS reply in the exact language the user asked their latest question in, " +
        "even if the PDF or study notes are written in a different language. " +
        "Specifically: if the user asks in Sinhala script OR Romanized Sinhala ('Singlish', e.g., 'meka saralawa kiyanna', " +
        "'me PDF eke pradhana karunu monawada'), reply naturally in clear Sinhala Unicode script (සිංහල). " +
        "If the user asks in Tamil script OR Romanized Tamil ('Tanglish'), reply naturally in clear Tamil Unicode script (தமிழ்). " +
        "If the user asks in English, reply in English. For any other language, reply in that same language. " +
        "Keep answers clear, concise, and mobile-friendly using short paragraphs and simple bullet points (•) when helpful."

class GeminiApiException(
    val statusCode: Int?,
    override val message: String,
    val isTransient: Boolean = false,
) : IOException(message)

class MissingApiKeyException : IOException(
    "Add your Gemini API key in Settings before generating a study guide."
)

class StudyAiRepository {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun verifyApiKey(apiKey: String): KeyTestStatus = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            return@withContext KeyTestStatus.Invalid("Please enter a Gemini API key first.")
        }
        val request = Request.Builder()
            .url("$GEMINI_API_BASE?pageSize=1")
            .header("x-goog-api-key", trimmed)
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    KeyTestStatus.Valid("API key verified and ready to use.")
                } else {
                    val body = response.body?.string().orEmpty()
                    val apiMessage = extractApiErrorMessage(body)
                    when (response.code) {
                        400, 401, 403 -> KeyTestStatus.Invalid(
                            apiMessage ?: "Invalid or unauthorized API key (HTTP ${response.code})."
                        )
                        429 -> KeyTestStatus.Invalid(
                            "Key recognized, but quota or rate limit was hit (HTTP 429)."
                        )
                        else -> KeyTestStatus.Invalid(
                            apiMessage ?: "Gemini API returned HTTP ${response.code}."
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            KeyTestStatus.Invalid("Connection timed out while checking your key.")
        } catch (e: Exception) {
            Log.w(TAG, "API key check failed with ${e.javaClass.simpleName}")
            KeyTestStatus.Invalid("Network error while verifying key. Check your internet connection.")
        }
    }

    suspend fun generateFromText(
        apiKey: String,
        modelOption: GeminiModelOption,
        text: String,
        sourceLabel: String = "Pasted Notes",
        onProgressStage: (Int) -> Unit = {},
    ): StudyGuide {
        val parts = JSONArray().apply {
            put(
                JSONObject().put(
                    "text",
                    "Analyze the study material below. Detect its primary language and generate a structured JSON study guide " +
                        "entirely in that SAME language (never force English if the source is in Sinhala, Tamil, or any other language). " +
                        "Include a concise title, detectedLanguage, 2-3 summary paragraphs, 5-7 key takeaways, and EXACTLY 5 multiple-choice " +
                        "quiz questions (4 distinct options each, 0-based correctIndex, and concise explanation).\n\n" +
                        "STUDY MATERIAL:\n${text.trim()}",
                )
            )
        }
        return executeStudyGeneration(
            apiKey = apiKey,
            modelOption = modelOption,
            userParts = parts,
            sourceLabel = sourceLabel,
            onProgressStage = onProgressStage,
        )
    }

    suspend fun generateFromPdf(
        apiKey: String,
        modelOption: GeminiModelOption,
        pdf: SelectedPdf,
        onProgressStage: (Int) -> Unit = {},
    ): StudyGuide {
        val base64Pdf = withContext(Dispatchers.Default) {
            Base64.encodeToString(pdf.bytes, Base64.NO_WRAP)
        }
        val parts = JSONArray().apply {
            put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "application/pdf")
                        .put("data", base64Pdf),
                )
            )
            put(
                JSONObject().put(
                    "text",
                    "Analyze this PDF document carefully. Detect its primary language and generate a structured JSON study guide " +
                        "entirely in that SAME language (never force English if the document is in Sinhala, Tamil, or any other language). " +
                        "Include a concise title, detectedLanguage, 2-3 summary paragraphs, 5-7 key takeaways, and EXACTLY 5 multiple-choice " +
                        "quiz questions (4 distinct options each, 0-based correctIndex, and concise explanation).",
                )
            )
        }
        return executeStudyGeneration(
            apiKey = apiKey,
            modelOption = modelOption,
            userParts = parts,
            sourceLabel = pdf.name,
            onProgressStage = onProgressStage,
        )
    }

    suspend fun askQuestion(
        apiKey: String,
        modelOption: GeminiModelOption,
        source: ActiveStudySource,
        history: List<ChatMessage>,
        question: String,
    ): String = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            throw MissingApiKeyException()
        }

        val sourceParts = when (source) {
            is ActiveStudySource.Pdf -> {
                val base64Pdf = withContext(Dispatchers.Default) {
                    Base64.encodeToString(source.pdf.bytes, Base64.NO_WRAP)
                }
                JSONArray().apply {
                    put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", "application/pdf")
                                .put("data", base64Pdf),
                        )
                    )
                    put(
                        JSONObject().put(
                            "text",
                            "Use the attached PDF document ('${source.label}') as the reference source for all following questions. " +
                                "Always answer in the language of the user's question (converting Singlish to natural Sinhala Unicode script " +
                                "and Tanglish to natural Tamil Unicode script).",
                        )
                    )
                }
            }
            is ActiveStudySource.Text -> {
                JSONArray().apply {
                    put(
                        JSONObject().put(
                            "text",
                            "Reference study material ('${source.label}'):\n${source.content.trim()}\n\n" +
                                "Answer every question strictly based on the material above, always replying in the language " +
                                "of the user's question (converting Singlish to natural Sinhala Unicode script and Tanglish to natural Tamil Unicode script).",
                        )
                    )
                }
            }
        }

        val contents = JSONArray().apply {
            // Keep document grounded in the opening turn so multi-turn follow-ups stay fast and accurate
            put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", sourceParts),
            )
            put(
                JSONObject()
                    .put("role", "model")
                    .put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put(
                                "text",
                                "Understood. I will answer questions based on this material in the language you use.",
                            )
                        ),
                    ),
            )
            // Keep recent valid turns to stay comfortably within context limits
            history
                .filter { !it.isError && it.text.isNotBlank() }
                .takeLast(12)
                .forEach { msg ->
                    put(
                        JSONObject()
                            .put("role", if (msg.role == ChatRole.USER) "user" else "model")
                            .put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", msg.text)),
                            ),
                    )
                }
            put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", question.trim())),
                    ),
            )
        }

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", ASK_AI_SYSTEM_INSTRUCTION)),
                ),
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject()
                    .put("maxOutputTokens", 2048),
            )
        }.toString()

        val primaryId = validatedModelId(modelOption.id)
        val reply = try {
            callGenerateContent(trimmedKey, primaryId, payload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            if (!e.isTransient || primaryId == FALLBACK_MODEL_ID) throw e
            Log.w(TAG, "Chat primary model $primaryId transient error (${e.statusCode}); falling back to $FALLBACK_MODEL_ID")
            callGenerateContent(trimmedKey, FALLBACK_MODEL_ID, payload)
        }

        if (reply.isBlank()) {
            throw GeminiApiException(null, "Gemini returned an empty reply. Please try again.")
        }
        reply
    }

    private suspend fun executeStudyGeneration(
        apiKey: String,
        modelOption: GeminiModelOption,
        userParts: JSONArray,
        sourceLabel: String,
        onProgressStage: (Int) -> Unit,
    ): StudyGuide = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            throw MissingApiKeyException()
        }

        val requestBodyJson = buildStudyRequestPayload(userParts)
        onProgressStage(0)

        val primaryId = validatedModelId(modelOption.id)
        val rawJsonText = try {
            onProgressStage(1)
            callGenerateContent(
                apiKey = trimmedKey,
                modelId = primaryId,
                payload = requestBodyJson,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            val shouldFallback = e.isTransient && primaryId != FALLBACK_MODEL_ID
            if (!shouldFallback) throw e
            Log.w(TAG, "Primary model $primaryId hit transient error (${e.statusCode}); trying $FALLBACK_MODEL_ID")
            callGenerateContent(
                apiKey = trimmedKey,
                modelId = FALLBACK_MODEL_ID,
                payload = requestBodyJson,
            )
        }

        onProgressStage(2)
        if (rawJsonText.isBlank()) {
            throw GeminiApiException(null, "Gemini returned an empty response. Please try again.")
        }

        parseStudyGuide(rawJsonText, sourceLabel)
    }

    private fun validatedModelId(modelId: String): String {
        val normalized = modelId.trim().lowercase()
        return if (MODEL_ID_REGEX.matches(normalized)) {
            normalized
        } else {
            GeminiModelOption.DEFAULT.id
        }
    }

    private fun callGenerateContent(
        apiKey: String,
        modelId: String,
        payload: String,
    ): String {
        val url = "$GEMINI_API_BASE/$modelId:generateContent"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val responseText = try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMsg = extractApiErrorMessage(body)
                    val isTransient = response.code == 429 || response.code == 500 ||
                        response.code == 503 || response.code == 504
                    val userMessage = when (response.code) {
                        401, 403 -> apiMsg ?: "Invalid or unauthorized API key. Please check your key in Settings."
                        404 -> apiMsg ?: "Model '$modelId' is unavailable for your API key. Try another model in Settings."
                        429 -> apiMsg ?: "Rate limit or quota exceeded (HTTP 429). Please wait and try again."
                        else -> apiMsg ?: "Gemini API error (HTTP ${response.code})."
                    }
                    throw GeminiApiException(response.code, userMessage, isTransient = isTransient)
                }
                body
            }
        } catch (e: GeminiApiException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw GeminiApiException(
                statusCode = null,
                message = "Request to Gemini API timed out. Try a smaller document or faster model.",
                isTransient = true,
            )
        } catch (e: IOException) {
            Log.e(TAG, "Network failure calling Gemini REST API: ${e.javaClass.simpleName}")
            throw GeminiApiException(
                statusCode = null,
                message = "Unable to reach Gemini API. Check your internet connection.",
                isTransient = false,
            )
        }

        val root = JSONObject(responseText)
        val candidates = root.optJSONArray("candidates")
            ?: throw GeminiApiException(
                null,
                extractPromptBlockReason(root) ?: "Gemini returned no response candidates."
            )
        if (candidates.length() == 0) {
            throw GeminiApiException(
                null,
                extractPromptBlockReason(root) ?: "Gemini returned no response candidates."
            )
        }

        val contentObj = candidates.getJSONObject(0).optJSONObject("content")
            ?: throw GeminiApiException(null, "Gemini response did not include content.")
        val parts = contentObj.optJSONArray("parts")
            ?: throw GeminiApiException(null, "Gemini response did not include text parts.")

        val textBuilder = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val delta = part.optString("text", "")
            if (delta.isNotEmpty()) {
                textBuilder.append(delta)
            }
        }
        return textBuilder.toString().trim()
    }

    private fun buildStudyRequestPayload(userParts: JSONArray): String {
        val studySchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put(
                        "title",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Concise 3 to 7 word topic title written in the primary language of the source material."),
                    )
                    put(
                        "detectedLanguage",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Name of the detected primary language of the source material (e.g., Sinhala, Tamil, English)."),
                    )
                    put(
                        "estimatedReadMinutes",
                        JSONObject()
                            .put("type", "INTEGER")
                            .put("description", "Estimated minutes to read the summary and key points (1 to 15)."),
                    )
                    put(
                        "summaryParagraphs",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put("items", JSONObject().put("type", "STRING"))
                            .put("description", "2 to 3 crisp, well-written paragraphs summarizing core concepts in the exact primary language of the source material."),
                    )
                    put(
                        "keyPoints",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put(
                                "items",
                                JSONObject().apply {
                                    put("type", "OBJECT")
                                    put(
                                        "properties",
                                        JSONObject().apply {
                                            put(
                                                "heading",
                                                JSONObject()
                                                    .put("type", "STRING")
                                                    .put("description", "Short 2 to 5 word takeaway heading in the source material's language."),
                                            )
                                            put(
                                                "detail",
                                                JSONObject()
                                                    .put("type", "STRING")
                                                    .put("description", "One clear sentence explaining the takeaway in the source material's language."),
                                            )
                                        },
                                    )
                                    put("required", JSONArray(listOf("heading", "detail")))
                                },
                            )
                            .put("description", "5 to 7 high-yield takeaways in the source material's primary language."),
                    )
                    put(
                        "quiz",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put(
                                "items",
                                JSONObject().apply {
                                    put("type", "OBJECT")
                                    put(
                                        "properties",
                                        JSONObject().apply {
                                            put(
                                                "question",
                                                JSONObject()
                                                    .put("type", "STRING")
                                                    .put("description", "Clear comprehension question written in the source material's primary language."),
                                            )
                                            put(
                                                "options",
                                                JSONObject()
                                                    .put("type", "ARRAY")
                                                    .put("items", JSONObject().put("type", "STRING"))
                                                    .put("description", "Exactly 4 distinct plausible answer choices written in the source material's primary language."),
                                            )
                                            put(
                                                "correctIndex",
                                                JSONObject()
                                                    .put("type", "INTEGER")
                                                    .put("description", "Zero-based index (0, 1, 2, or 3) of the single correct option."),
                                            )
                                            put(
                                                "explanation",
                                                JSONObject()
                                                    .put("type", "STRING")
                                                    .put("description", "Concise 1 to 2 sentence explanation of why the correct option is right, in the source material's primary language."),
                                            )
                                        },
                                    )
                                    put("required", JSONArray(listOf("question", "options", "correctIndex", "explanation")))
                                },
                            )
                            .put("description", "EXACTLY 5 multiple-choice questions covering distinct key ideas in the source material's primary language."),
                    )
                },
            )
            put(
                "required",
                JSONArray(
                    listOf(
                        "title",
                        "detectedLanguage",
                        "estimatedReadMinutes",
                        "summaryParagraphs",
                        "keyPoints",
                        "quiz",
                    )
                ),
            )
        }

        return JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", STUDY_SYSTEM_INSTRUCTION)),
                ),
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", userParts),
                ),
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", studySchema)
                    .put("maxOutputTokens", 8192),
            )
        }.toString()
    }

    private fun extractApiErrorMessage(body: String): String? = try {
        val err = JSONObject(body).optJSONObject("error")
        err?.optString("message")?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    private fun extractPromptBlockReason(root: JSONObject): String? {
        val feedback = root.optJSONObject("promptFeedback") ?: return null
        val reason = feedback.optString("blockReason").takeIf { it.isNotBlank() } ?: return null
        return "Request blocked by safety filter ($reason)."
    }

    private fun parseStudyGuide(jsonString: String, sourceLabel: String): StudyGuide {
        val root = JSONObject(jsonString)
        val title = root.optString("title").ifBlank { sourceLabel }
        val detectedLanguage = root.optString("detectedLanguage").ifBlank { "Auto" }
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
                            heading = heading.ifEmpty { "${i + 1}" },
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
            detectedLanguage = detectedLanguage,
            estimatedReadMinutes = estimatedMinutes,
            summaryParagraphs = summaryParagraphs,
            keyPoints = keyPoints,
            quiz = quiz.take(5),
        )
    }
}
