package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ActiveStudySource
import com.example.data.ApiKeyStore
import com.example.data.ChatMessage
import com.example.data.ChatRole
import com.example.data.GeminiModelOption
import com.example.data.InputMode
import com.example.data.KeyTestStatus
import com.example.data.MissingApiKeyException
import com.example.data.PdfReadError
import com.example.data.PdfReadResult
import com.example.data.PdfReader
import com.example.data.SampleStudyNotes
import com.example.data.SelectedPdf
import com.example.data.StudyAiRepository
import com.example.data.StudyGuide
import com.example.data.StudyResultTab
import com.example.data.StudyUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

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
    val activeSource: ActiveStudySource? = null,
    val selectedTab: StudyResultTab = StudyResultTab.SUMMARY,
    val reviewedKeyPoints: Set<Int> = emptySet(),
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val quizSubmitted: Boolean = false,
    val instantCheckEnabled: Boolean = false,
    val showCompactResults: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatInput: String = "",
    val isChatReplying: Boolean = false,
    val apiKey: String = "",
    val selectedModel: GeminiModelOption = GeminiModelOption.DEFAULT,
    val showSettingsDialog: Boolean = false,
    val missingKeyNotice: Boolean = false,
    val keyTestStatus: KeyTestStatus = KeyTestStatus.Idle,
) {
    val hasApiKey: Boolean
        get() = apiKey.isNotBlank()

    val wordCount: Int
        get() = pastedText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
}

class StudyViewModel(
    private val apiKeyStore: ApiKeyStore,
    private val aiRepository: StudyAiRepository = StudyAiRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow(
        StudyScreenState(
            apiKey = apiKeyStore.getApiKey(),
            selectedModel = apiKeyStore.getSelectedModel(),
        )
    )
    val state: StateFlow<StudyScreenState> = _state.asStateFlow()

    private var generationJob: Job? = null
    private var chatJob: Job? = null
    private var keyTestJob: Job? = null
    private var lastAskedQuestion: String? = null

    fun openSettings(showMissingNotice: Boolean = false) {
        _state.update {
            it.copy(
                showSettingsDialog = true,
                missingKeyNotice = showMissingNotice,
                keyTestStatus = KeyTestStatus.Idle,
            )
        }
    }

    fun dismissSettings() {
        keyTestJob?.cancel()
        _state.update {
            it.copy(
                showSettingsDialog = false,
                missingKeyNotice = false,
                keyTestStatus = KeyTestStatus.Idle,
            )
        }
    }

    fun testApiKey(candidateKey: String) {
        keyTestJob?.cancel()
        keyTestJob = viewModelScope.launch {
            _state.update { it.copy(keyTestStatus = KeyTestStatus.Testing) }
            val result = aiRepository.verifyApiKey(candidateKey)
            _state.update { it.copy(keyTestStatus = result) }
        }
    }

    fun saveApiSettings(apiKey: String, model: GeminiModelOption) {
        val trimmed = apiKey.trim()
        apiKeyStore.saveApiKey(trimmed)
        apiKeyStore.saveSelectedModel(model)
        keyTestJob?.cancel()
        _state.update {
            it.copy(
                apiKey = trimmed,
                selectedModel = model,
                showSettingsDialog = false,
                missingKeyNotice = false,
                keyTestStatus = KeyTestStatus.Idle,
            )
        }
    }

    fun removeApiKey() {
        apiKeyStore.clearApiKey()
        keyTestJob?.cancel()
        _state.update {
            it.copy(
                apiKey = "",
                keyTestStatus = KeyTestStatus.Idle,
                showSettingsDialog = false,
                missingKeyNotice = false,
            )
        }
    }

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
        if (!current.hasApiKey) {
            openSettings(showMissingNotice = true)
            return
        }

        val apiKey = current.apiKey
        val model = current.selectedModel

        when (current.inputMode) {
            InputMode.PDF -> {
                val pdf = current.selectedPdf
                if (pdf == null) {
                    _state.update { it.copy(validationErrorRes = R.string.error_no_pdf) }
                    return
                }
                val source = ActiveStudySource.Pdf(pdf)
                launchGeneration(source = source) {
                    aiRepository.generateFromPdf(
                        apiKey = apiKey,
                        modelOption = model,
                        pdf = pdf,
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
            InputMode.TEXT -> {
                val trimmed = current.pastedText.trim()
                if (trimmed.length < MIN_TEXT_LENGTH) {
                    _state.update { it.copy(validationErrorRes = R.string.error_text_too_short) }
                    return
                }
                val source = ActiveStudySource.Text(
                    content = trimmed,
                    label = current.activeSourceLabel,
                )
                launchGeneration(source = source) {
                    aiRepository.generateFromText(
                        apiKey = apiKey,
                        modelOption = model,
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

    private fun launchGeneration(
        source: ActiveStudySource,
        block: suspend () -> StudyGuide,
    ) {
        generationJob?.cancel()
        chatJob?.cancel()
        lastAskedQuestion = null
        generationJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    validationErrorRes = null,
                    uiState = StudyUiState.Loading(stageIndex = 0),
                    activeSource = source,
                    selectedTab = StudyResultTab.SUMMARY,
                    reviewedKeyPoints = emptySet(),
                    selectedAnswers = emptyMap(),
                    quizSubmitted = false,
                    chatMessages = emptyList(),
                    chatInput = "",
                    isChatReplying = false,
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
            } catch (e: MissingApiKeyException) {
                _state.update {
                    it.copy(
                        uiState = StudyUiState.Idle,
                        showCompactResults = false,
                        showSettingsDialog = true,
                        missingKeyNotice = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study guide generation failed: ${e.javaClass.simpleName}")
                _state.update {
                    it.copy(
                        uiState = StudyUiState.Error(
                            e.message ?: "Failed to generate study guide. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun onChatInputChanged(text: String) {
        _state.update { it.copy(chatInput = text) }
    }

    fun sendChatQuestion(overrideQuestion: String? = null) {
        val current = _state.value
        val question = (overrideQuestion ?: current.chatInput).trim()
        if (question.isEmpty() || current.isChatReplying) return

        if (!current.hasApiKey) {
            openSettings(showMissingNotice = true)
            return
        }

        val source = current.activeSource ?: return
        val historySnapshot = current.chatMessages.filter { !it.isError }
        lastAskedQuestion = question

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = ChatRole.USER,
            text = question,
        )

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    chatMessages = it.chatMessages.filter { m -> !m.isError } + userMsg,
                    chatInput = if (overrideQuestion == null) "" else it.chatInput,
                    isChatReplying = true,
                )
            }
            try {
                val answer = aiRepository.askQuestion(
                    apiKey = current.apiKey,
                    modelOption = current.selectedModel,
                    source = source,
                    history = historySnapshot,
                    question = question,
                )
                val modelMsg = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = ChatRole.MODEL,
                    text = answer,
                )
                _state.update {
                    it.copy(
                        chatMessages = it.chatMessages + modelMsg,
                        isChatReplying = false,
                    )
                }
            } catch (e: MissingApiKeyException) {
                _state.update {
                    it.copy(
                        isChatReplying = false,
                        showSettingsDialog = true,
                        missingKeyNotice = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ask AI request failed: ${e.javaClass.simpleName}")
                val errorMsg = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = ChatRole.MODEL,
                    text = e.message ?: "Unable to answer right now. Please try again.",
                    isError = true,
                )
                _state.update {
                    it.copy(
                        chatMessages = it.chatMessages + errorMsg,
                        isChatReplying = false,
                    )
                }
            }
        }
    }

    fun retryLastChatQuestion() {
        val question = lastAskedQuestion ?: return
        val current = _state.value
        if (!current.hasApiKey) {
            openSettings(showMissingNotice = true)
            return
        }
        val source = current.activeSource ?: return

        // Drop the trailing error bubble and preceding duplicate user message before retrying
        val cleaned = current.chatMessages
            .dropLastWhile { it.isError }
            .let { list ->
                if (list.lastOrNull()?.role == ChatRole.USER && list.lastOrNull()?.text == question) {
                    list.dropLast(1)
                } else {
                    list
                }
            }

        _state.update { it.copy(chatMessages = cleaned) }
        sendChatQuestion(overrideQuestion = question)
    }

    fun clearChat() {
        chatJob?.cancel()
        lastAskedQuestion = null
        _state.update {
            it.copy(
                chatMessages = emptyList(),
                chatInput = "",
                isChatReplying = false,
            )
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
        chatJob?.cancel()
        lastAskedQuestion = null
        _state.update {
            StudyScreenState(
                inputMode = it.inputMode,
                apiKey = it.apiKey,
                selectedModel = it.selectedModel,
            )
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StudyViewModel(ApiKeyStore(context.applicationContext)) as T
                }
            }
    }
}
