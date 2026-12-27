package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.StudyGuide
import com.example.data.StudyResultTab
import com.example.data.StudyUiState
import com.example.ui.components.ApiKeySettingsDialog
import com.example.ui.components.EmptyResultsPane
import com.example.ui.components.ErrorStudyPanel
import com.example.ui.components.InputPane
import com.example.ui.components.LoadingStudyPanel
import com.example.ui.components.ResultsPane
import com.example.ui.components.StudyTopBar
import kotlinx.coroutines.launch

@Composable
fun StudyLensApp() {
    val context = LocalContext.current
    val factory = remember(context.applicationContext) {
        StudyViewModel.factory(context.applicationContext)
    }
    val viewModel: StudyViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val copiedMessage = stringResource(R.string.summary_copied)
    val answerCopiedMessage = stringResource(R.string.ask_ai_copied)
    val savedMessage = stringResource(R.string.settings_saved_snackbar)
    val removedMessage = stringResource(R.string.settings_removed_snackbar)

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.onPdfSelected(context, uri)
        }
    }

    val copySummaryAction: (StudyGuide) -> Unit = { guide ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val summaryText = buildString {
            appendLine(guide.title)
            appendLine()
            guide.summaryParagraphs.forEach { appendLine(it).appendLine() }
        }.trim()
        clipboard.setPrimaryClip(ClipData.newPlainText(guide.title, summaryText))
        scope.launch {
            snackbarHostState.showSnackbar(copiedMessage)
        }
    }

    val copyChatAnswerAction: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Ask AI", text))
        scope.launch {
            snackbarHostState.showSnackbar(answerCopiedMessage)
        }
    }

    val shareGuideAction: (StudyGuide) -> Unit = { guide ->
        val subject = context.getString(R.string.share_subject_fmt, guide.title)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, guide.toPlainTextShare())
        }
        context.startActivity(Intent.createChooser(shareIntent, subject))
    }

    if (state.showSettingsDialog) {
        ApiKeySettingsDialog(
            initialApiKey = state.apiKey,
            selectedModel = state.selectedModel,
            keyTestStatus = state.keyTestStatus,
            missingKeyNotice = state.missingKeyNotice,
            onDismiss = viewModel::dismissSettings,
            onTestKey = viewModel::testApiKey,
            onSave = { key, model ->
                viewModel.saveApiSettings(key, model)
                scope.launch { snackbarHostState.showSnackbar(savedMessage) }
            },
            onRemoveKey = {
                viewModel.removeApiKey()
                scope.launch { snackbarHostState.showSnackbar(removedMessage) }
            },
        )
    }

    val isGenerating = state.uiState is StudyUiState.Loading
    val hasResults = state.uiState is StudyUiState.Success

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            val isExpanded = maxWidth >= 840.dp

            if (!isExpanded && state.showCompactResults) {
                BackHandler {
                    viewModel.backToInput()
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                StudyTopBar(
                    showBack = !isExpanded && state.showCompactResults,
                    showNewAction = hasResults && (isExpanded || state.showCompactResults),
                    hasApiKey = state.hasApiKey,
                    onBack = viewModel::backToInput,
                    onNewMaterial = viewModel::startNewMaterial,
                    onOpenSettings = { viewModel.openSettings(showMissingNotice = false) },
                )

                if (isExpanded) {
                    val rightScrollState = rememberScrollState()
                    LaunchedEffect(state.chatMessages.size, state.isChatReplying, state.selectedTab) {
                        if (state.selectedTab == StudyResultTab.ASK_AI &&
                            (state.chatMessages.isNotEmpty() || state.isChatReplying)
                        ) {
                            rightScrollState.animateScrollTo(rightScrollState.maxValue)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp),
                        ) {
                            InputPane(
                                state = state,
                                isGenerating = isGenerating,
                                hasResults = hasResults,
                                showHero = true,
                                onModeSelected = viewModel::setInputMode,
                                onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onRemovePdf = viewModel::removePdf,
                                onTextChanged = viewModel::onTextChanged,
                                onClearText = viewModel::clearText,
                                onTrySample = viewModel::loadSampleNotes,
                                onGenerate = viewModel::generateStudyGuide,
                                onOpenSettings = { viewModel.openSettings(showMissingNotice = false) },
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .verticalScroll(rightScrollState)
                                .padding(bottom = 24.dp),
                        ) {
                            StudyRightPaneContent(
                                state = state,
                                viewModel = viewModel,
                                onCopySummary = copySummaryAction,
                                onShareGuide = shareGuideAction,
                                onCopyChatAnswer = copyChatAnswerAction,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        AnimatedContent(
                            targetState = state.showCompactResults,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "compact_screen_transition",
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp),
                        ) { showingResults ->
                            val scrollState = rememberScrollState()
                            LaunchedEffect(
                                showingResults,
                                state.chatMessages.size,
                                state.isChatReplying,
                                state.selectedTab,
                            ) {
                                if (showingResults &&
                                    state.selectedTab == StudyResultTab.ASK_AI &&
                                    (state.chatMessages.isNotEmpty() || state.isChatReplying)
                                ) {
                                    scrollState.animateScrollTo(scrollState.maxValue)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .padding(
                                        PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 4.dp,
                                            bottom = 28.dp,
                                        )
                                    ),
                            ) {
                                if (!showingResults) {
                                    InputPane(
                                        state = state,
                                        isGenerating = isGenerating,
                                        hasResults = hasResults,
                                        showHero = true,
                                        onModeSelected = viewModel::setInputMode,
                                        onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                        onRemovePdf = viewModel::removePdf,
                                        onTextChanged = viewModel::onTextChanged,
                                        onClearText = viewModel::clearText,
                                        onTrySample = viewModel::loadSampleNotes,
                                        onGenerate = viewModel::generateStudyGuide,
                                        onOpenSettings = { viewModel.openSettings(showMissingNotice = false) },
                                    )
                                } else {
                                    StudyRightPaneContent(
                                        state = state,
                                        viewModel = viewModel,
                                        onCopySummary = copySummaryAction,
                                        onShareGuide = shareGuideAction,
                                        onCopyChatAnswer = copyChatAnswerAction,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyRightPaneContent(
    state: StudyScreenState,
    viewModel: StudyViewModel,
    onCopySummary: (StudyGuide) -> Unit,
    onShareGuide: (StudyGuide) -> Unit,
    onCopyChatAnswer: (String) -> Unit,
) {
    when (val ui = state.uiState) {
        StudyUiState.Idle -> EmptyResultsPane()
        is StudyUiState.Loading -> LoadingStudyPanel(stageIndex = ui.stageIndex)
        is StudyUiState.Error -> ErrorStudyPanel(
            message = ui.message,
            onRetry = viewModel::generateStudyGuide,
            onBackToInput = viewModel::backToInput,
        )
        is StudyUiState.Success -> ResultsPane(
            guide = ui.studyGuide,
            selectedTab = state.selectedTab,
            reviewedKeyPoints = state.reviewedKeyPoints,
            selectedAnswers = state.selectedAnswers,
            quizSubmitted = state.quizSubmitted,
            instantCheckEnabled = state.instantCheckEnabled,
            chatMessages = state.chatMessages,
            chatInput = state.chatInput,
            isChatReplying = state.isChatReplying,
            onSelectTab = viewModel::selectResultTab,
            onToggleKeyPoint = viewModel::toggleKeyPointReviewed,
            onSelectQuizAnswer = viewModel::selectQuizAnswer,
            onToggleInstantCheck = viewModel::toggleInstantCheck,
            onCheckScore = viewModel::checkQuizScore,
            onRetakeQuiz = viewModel::retakeQuiz,
            onCopySummary = { onCopySummary(ui.studyGuide) },
            onShareGuide = { onShareGuide(ui.studyGuide) },
            onChatInputChanged = viewModel::onChatInputChanged,
            onSendChatQuestion = { viewModel.sendChatQuestion() },
            onStarterClick = { starter -> viewModel.sendChatQuestion(overrideQuestion = starter) },
            onRetryLastChat = viewModel::retryLastChatQuestion,
            onClearChat = viewModel::clearChat,
            onCopyChatAnswer = onCopyChatAnswer,
        )
    }
}
