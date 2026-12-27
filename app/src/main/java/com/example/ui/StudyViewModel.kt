package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.InputMode
import com.example.data.PdfReadError
import com.example.data.PdfReadResult
import com.example.data.PdfReader
import com.example.data.SampleStudyNotes
import com.example.data.SelectedPdf
import com.example.data.StudyAiRepository
import com.example.data.StudyResultTab
import com.example.data.StudyUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "StudyViewModel"
private const val MIN_TEXT_LENGTH = 40

@Immutable
data class StudyScreenState(
    val inputMode: InputMode = InputMode.PDF,
    val selectedPdf: SelectedPdf? = null,
    val isReadingPdf: Boolean = false,
    val pastedText: String = "",
    val activeSourceLabel: String = "Pasted Notes",
    @StringRes val validationErrorRes: Int? = null,
    val uiState: StudyUiState = StudyUiState.Idle,
    val selectedTab: StudyResultTab = StudyResultTab.SUMMARY,
    val reviewedKeyPoints: Set<Int> = emptySet(),
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val quizSubmitted: Boolean = false,
    val instantCheckEnabled: Boolean = false,
    val showCompactResults: Boolean = false,
) {
    val wordCount: Int
        get() = pastedText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

    val canGenerate: Boolean
        get() = when (inputMode) {
            InputMode.PDF -> selectedPdf != null && !isReadingPdf
            InputMode.TEXT -> pastedText.trim().length >= MIN_TEXT_LENGTH
        }
}

class StudyViewModel(
    private val aiRepository: StudyAiRepository = StudyAiRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow(StudyScreenState())
    val state: StateFlow<StudyScreenState> = _state.asStateFlow()

    private var generationJob: Job? = null

    fun setInputMode(mode: InputMode) {
        _state.update {
            it.copy(
                inputMode = mode,
                validationErrorRes = null,
            )
        }
    }

    fun onTextChanged(text: String) {
        _state.update {
            it.copy(
                pastedText = text,
                activeSourceLabel = if (text == SampleStudyNotes.CONTENT) {
                    SampleStudyNotes.TITLE
                } else {
                    "Pasted Notes"
                },
                validationErrorRes = null,
            )
        }
    }

    fun clearText() {
        _state.update {
            it.copy(
                pastedText = "",
                activeSourceLabel = "Pasted Notes",
                validationErrorRes = null,
            )
        }
    }

    fun loadSampleNotes() {
        _state.update {
            it.copy(
                inputMode = InputMode.TEXT,
                pastedText = SampleStudyNotes.CONTENT,
                activeSourceLabel = SampleStudyNotes.TITLE,
                validationErrorRes = null,
            )
        }
    }

    fun onPdfSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isReadingPdf = true, validationErrorRes = null) }
            when (val result = PdfReader.readFromUri(context, uri)) {
                is PdfReadResult.Success -> {
                    _state.update {
                        it.copy(
                            inputMode = InputMode.PDF,
                            selectedPdf = result.pdf,
                            isReadingPdf = false,
                            validationErrorRes = null,
                        )
                    }
                }
                is PdfReadResult.Error -> {
                    val msgRes = when (result.reason) {
                        PdfReadError.TOO_LARGE -> R.string.error_pdf_too_large
                        PdfReadError.EMPTY -> R.string.error_pdf_empty
                        PdfReadError.UNREADABLE -> R.string.error_pdf_read
                    }
                    _state.update {
                        it.copy(
                            isReadingPdf = false,
                            validationErrorRes = msgRes,
                        )
                    }
                }
            }
        }
    }

    fun removePdf() {
        _state.update {
            it.copy(
                selectedPdf = null,
                validationErrorRes = null,
            )
        }
    }

    fun generateStudyGuide() {
        val current = _state.value
        when (current.inputMode) {
            InputMode.PDF -> {
                val pdf = current.selectedPdf
                if (pdf == null) {
                    _state.update { it.copy(validationErrorRes = R.string.error_no_pdf) }
                    return
                }
                launchGeneration {
                    aiRepository.generateFromPdf(pdf) { stage ->
                        _state.update { s ->
                            if (s.uiState is StudyUiState.Loading) {
                                s.copy(uiState = StudyUiState.Loading(stage))
                            } else {
                                s
                            }
                        }
                    }
                }
            }
            InputMode.TEXT -> {
                val trimmed = current.pastedText.trim()
                if (trimmed.length < MIN_TEXT_LENGTH) {
                    _state.update { it.copy(validationErrorRes = R.string.error_text_too_short) }
                    return
                }
                launchGeneration {
                    aiRepository.generateFromText(
                        text = trimmed,
                        sourceLabel = current.activeSourceLabel,
                    ) { stage ->
                        _state.update { s ->
                            if (s.uiState is StudyUiState.Loading) {
                                s.copy(uiState = StudyUiState.Loading(stage))
                            } else {
                                s
                            }
                        }
                    }
                }
            }
        }
    }

    private fun launchGeneration(block: suspend () -> com.example.data.StudyGuide) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    validationErrorRes = null,
                    uiState = StudyUiState.Loading(stageIndex = 0),
                    selectedTab = StudyResultTab.SUMMARY,
                    reviewedKeyPoints = emptySet(),
                    selectedAnswers = emptyMap(),
                    quizSubmitted = false,
                    showCompactResults = true,
                )
            }
            try {
                val guide = block()
                _state.update {
                    it.copy(
                        uiState = StudyUiState.Success(guide),
                        selectedTab = StudyResultTab.SUMMARY,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Study guide generation timed out", e)
                _state.update {
                    it.copy(
                        uiState = StudyUiState.Error(
                            "Request timed out while analyzing your material. Please try again with a shorter excerpt or check your connection."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study guide generation failed", e)
                _state.update {
                    it.copy(
                        uiState = StudyUiState.Error(
                            e.localizedMessage ?: "Failed to generate study guide. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun selectResultTab(tab: StudyResultTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun toggleKeyPointReviewed(index: Int) {
        _state.update { current ->
            val updated = if (index in current.reviewedKeyPoints) {
                current.reviewedKeyPoints - index
            } else {
                current.reviewedKeyPoints + index
            }
            current.copy(reviewedKeyPoints = updated)
        }
    }

    fun selectQuizAnswer(questionIndex: Int, optionIndex: Int) {
        _state.update { current ->
            if (current.quizSubmitted) return@update current
            if (current.instantCheckEnabled && questionIndex in current.selectedAnswers) {
                return@update current
            }
            val updated = current.selectedAnswers + (questionIndex to optionIndex)
            current.copy(selectedAnswers = updated)
        }
    }

    fun toggleInstantCheck(enabled: Boolean) {
        _state.update { it.copy(instantCheckEnabled = enabled) }
    }

    fun checkQuizScore() {
        val current = _state.value
        if (current.uiState !is StudyUiState.Success) return
        _state.update { it.copy(quizSubmitted = true) }
    }

    fun retakeQuiz() {
        _state.update {
            it.copy(
                selectedAnswers = emptyMap(),
                quizSubmitted = false,
            )
        }
    }

    fun backToInput() {
        generationJob?.cancel()
        _state.update {
            it.copy(
                showCompactResults = false,
                uiState = if (it.uiState is StudyUiState.Loading || it.uiState is StudyUiState.Error) {
                    StudyUiState.Idle
                } else {
                    it.uiState
                },
            )
        }
    }

    fun startNewMaterial() {
        generationJob?.cancel()
        _state.update {
            StudyScreenState(inputMode = it.inputMode)
        }
    }
}
