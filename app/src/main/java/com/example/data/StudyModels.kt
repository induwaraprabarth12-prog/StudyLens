package com.example.data

import androidx.compose.runtime.Immutable

enum class InputMode {
    PDF,
    TEXT,
}

enum class StudyResultTab {
    SUMMARY,
    KEY_POINTS,
    QUIZ,
    ASK_AI,
}

enum class ChatRole {
    USER,
    MODEL,
}

@Immutable
data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val isError: Boolean = false,
)

sealed interface ActiveStudySource {
    val label: String

    data class Pdf(val pdf: SelectedPdf) : ActiveStudySource {
        override val label: String get() = pdf.name
    }

    data class Text(
        val content: String,
        override val label: String,
    ) : ActiveStudySource
}

@Immutable
data class SelectedPdf(
    val name: String,
    val sizeBytes: Long,
    val bytes: ByteArray,
) {
    val formattedSize: String
        get() = when {
            sizeBytes >= 1024L * 1024L -> String.format("%.1f MB", sizeBytes / (1024f * 1024f))
            sizeBytes >= 1024L -> String.format("%d KB", sizeBytes / 1024L)
            else -> "$sizeBytes B"
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SelectedPdf) return false
        return name == other.name && sizeBytes == other.sizeBytes && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

@Immutable
data class KeyPoint(
    val heading: String,
    val detail: String,
)

@Immutable
data class QuizQuestion(
    val id: Int,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

@Immutable
data class StudyGuide(
    val title: String,
    val sourceLabel: String,
    val detectedLanguage: String,
    val estimatedReadMinutes: Int,
    val summaryParagraphs: List<String>,
    val keyPoints: List<KeyPoint>,
    val quiz: List<QuizQuestion>,
) {
    val wordCount: Int
        get() = summaryParagraphs.sumOf { p ->
            p.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        }

    fun toPlainTextShare(): String = buildString {
        appendLine(title)
        appendLine("$sourceLabel • $detectedLanguage • $estimatedReadMinutes min")
        appendLine()
        summaryParagraphs.forEach { appendLine(it).appendLine() }
        keyPoints.forEachIndexed { i, kp ->
            appendLine("${i + 1}. ${kp.heading}: ${kp.detail}")
        }
        appendLine()
        quiz.forEachIndexed { i, q ->
            appendLine("Q${i + 1}: ${q.question}")
            val letters = listOf("A", "B", "C", "D")
            q.options.forEachIndexed { idx, opt ->
                appendLine("   ${letters.getOrElse(idx) { "${idx + 1}" }}. $opt")
            }
            appendLine()
        }
    }.trim()
}

sealed interface StudyUiState {
    data object Idle : StudyUiState
    data class Loading(val stageIndex: Int = 0) : StudyUiState
    data class Success(val studyGuide: StudyGuide) : StudyUiState
    data class Error(val message: String) : StudyUiState
}

object SampleStudyNotes {
    const val TITLE = "Cognitive Load & Spaced Repetition"
    val CONTENT = """
        Cognitive Load Theory, developed by John Sweller in 1988, explains how working memory limits affect learning. Working memory can hold only a small number of novel elements at once, typically around four chunks of information. Instruction introduces three types of load: intrinsic load (the inherent difficulty of the material), extraneous load (unnecessary mental effort caused by poor presentation or distractions), and germane load (productive effort dedicated to building long-term mental schemas).

        Effective study reduces extraneous load by chunking concepts, combining concise visuals with clear narration, and removing clutter. Meanwhile, learners maximize germane load through active retrieval practice—testing themselves rather than passively rereading notes.

        Spaced repetition leverages the forgetting curve, first documented by Hermann Ebbinghaus. Reviewing material at expanding intervals (for example, 1 day, 3 days, 7 days, and 21 days) forces the brain to reconstruct memories right before they fade. Combining spaced repetition with interleaving—mixing related problem types rather than blocking one topic for hours—strengthens discrimination skills and long-term retention for exams.
    """.trimIndent()
}
