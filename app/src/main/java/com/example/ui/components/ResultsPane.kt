package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatMessage
import com.example.data.KeyPoint
import com.example.data.QuizQuestion
import com.example.data.StudyGuide
import com.example.data.StudyResultTab
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalStudyColors
import com.example.ui.theme.MultilingualText

@Composable
fun EmptyResultsPane(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, LocalStudyColors.current.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = stringResource(R.string.empty_results_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_results_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsPane(
    guide: StudyGuide,
    selectedTab: StudyResultTab,
    reviewedKeyPoints: Set<Int>,
    selectedAnswers: Map<Int, Int>,
    quizSubmitted: Boolean,
    instantCheckEnabled: Boolean,
    chatMessages: List<ChatMessage>,
    chatInput: String,
    isChatReplying: Boolean,
    onSelectTab: (StudyResultTab) -> Unit,
    onToggleKeyPoint: (Int) -> Unit,
    onSelectQuizAnswer: (Int, Int) -> Unit,
    onToggleInstantCheck: (Boolean) -> Unit,
    onCheckScore: () -> Unit,
    onRetakeQuiz: () -> Unit,
    onCopySummary: () -> Unit,
    onShareGuide: () -> Unit,
    onChatInputChanged: (String) -> Unit,
    onSendChatQuestion: () -> Unit,
    onStarterClick: (String) -> Unit,
    onRetryLastChat: () -> Unit,
    onClearChat: () -> Unit,
    onCopyChatAnswer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Topic Header Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("study_header_card"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, LocalStudyColors.current.cardBorderStrong),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MultilingualText(
                            text = guide.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MetaChip(label = guide.sourceLabel)
                            MetaChip(
                                label = guide.detectedLanguage,
                                icon = Icons.Rounded.Translate,
                            )
                            MetaChip(
                                label = stringResource(R.string.read_time_fmt, guide.estimatedReadMinutes),
                                icon = Icons.Rounded.Schedule,
                            )
                        }
                    }
                    IconButton(
                        onClick = onShareGuide,
                        modifier = Modifier.testTag("share_guide_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share_guide),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // 4-Tab Bar (Summary | Points | Quiz | Ask AI)
        ResultTabSwitcher(
            selectedTab = selectedTab,
            keyPointCount = guide.keyPoints.size,
            quizCount = guide.quiz.size,
            chatCount = chatMessages.count { it.role == com.example.data.ChatRole.USER },
            onSelectTab = onSelectTab,
        )

        // Active Tab Body
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "result_tab_body",
        ) { tab ->
            when (tab) {
                StudyResultTab.SUMMARY -> SummarySection(
                    guide = guide,
                    onCopySummary = onCopySummary,
                    onShareGuide = onShareGuide,
                    onStartQuiz = { onSelectTab(StudyResultTab.QUIZ) },
                )
                StudyResultTab.KEY_POINTS -> KeyPointsSection(
                    keyPoints = guide.keyPoints,
                    reviewedIndices = reviewedKeyPoints,
                    onToggleKeyPoint = onToggleKeyPoint,
                )
                StudyResultTab.QUIZ -> QuizSection(
                    questions = guide.quiz,
                    selectedAnswers = selectedAnswers,
                    quizSubmitted = quizSubmitted,
                    instantCheckEnabled = instantCheckEnabled,
                    onSelectAnswer = onSelectQuizAnswer,
                    onToggleInstantCheck = onToggleInstantCheck,
                    onCheckScore = onCheckScore,
                    onRetakeQuiz = onRetakeQuiz,
                )
                StudyResultTab.ASK_AI -> AskAiSection(
                    sourceLabel = guide.sourceLabel,
                    messages = chatMessages,
                    inputText = chatInput,
                    isReplying = isChatReplying,
                    onInputChanged = onChatInputChanged,
                    onSendQuestion = onSendChatQuestion,
                    onStarterClick = onStarterClick,
                    onRetryLast = onRetryLastChat,
                    onClearChat = onClearChat,
                    onCopyAnswer = onCopyChatAnswer,
                )
            }
        }
    }
}

@Composable
private fun MetaChip(
    label: String,
    icon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(50.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp),
                )
            }
            MultilingualText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ResultTabSwitcher(
    selectedTab: StudyResultTab,
    keyPointCount: Int,
    quizCount: Int,
    chatCount: Int,
    onSelectTab: (StudyResultTab) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, LocalStudyColors.current.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ResultTabButton(
                label = stringResource(R.string.result_tab_summary),
                icon = Icons.Rounded.MenuBook,
                badge = null,
                selected = selectedTab == StudyResultTab.SUMMARY,
                onClick = { onSelectTab(StudyResultTab.SUMMARY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_summary"),
            )
            ResultTabButton(
                label = stringResource(R.string.result_tab_points_short),
                icon = Icons.Rounded.FormatListBulleted,
                badge = "$keyPointCount",
                selected = selectedTab == StudyResultTab.KEY_POINTS,
                onClick = { onSelectTab(StudyResultTab.KEY_POINTS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_key_points"),
            )
            ResultTabButton(
                label = stringResource(R.string.result_tab_quiz),
                icon = Icons.Rounded.Quiz,
                badge = "$quizCount",
                selected = selectedTab == StudyResultTab.QUIZ,
                onClick = { onSelectTab(StudyResultTab.QUIZ) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_quiz"),
            )
            ResultTabButton(
                label = stringResource(R.string.result_tab_ask_ai),
                icon = Icons.Rounded.Forum,
                badge = if (chatCount > 0) "$chatCount" else null,
                selected = selectedTab == StudyResultTab.ASK_AI,
                onClick = { onSelectTab(StudyResultTab.ASK_AI) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_ask_ai"),
            )
        }
    }
}

@Composable
private fun ResultTabButton(
    label: String,
    icon: ImageVector,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        label = "result_tab_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "result_tab_fg",
    )

    Column(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SummarySection(
    guide: StudyGuide,
    onCopySummary: () -> Unit,
    onShareGuide: () -> Unit,
    onStartQuiz: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("summary_card"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, LocalStudyColors.current.cardBorderStrong),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.summary_section_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.word_count_fmt, guide.wordCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                guide.summaryParagraphs.forEach { paragraph ->
                    MultilingualText(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        parseBoldMarkers = true,
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onCopySummary,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_summary_button"),
                        border = BorderStroke(1.dp, LocalStudyColors.current.cardBorderStrong),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_summary),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_copy_summary),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onShareGuide,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("summary_share_button"),
                        border = BorderStroke(1.dp, LocalStudyColors.current.cardBorderStrong),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_share_guide),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Button(
            onClick = onStartQuiz,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("jump_to_quiz_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Quiz,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Take the ${guide.quiz.size}-Question Quiz",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun KeyPointsSection(
    keyPoints: List<KeyPoint>,
    reviewedIndices: Set<Int>,
    onToggleKeyPoint: (Int) -> Unit,
) {
    val progress = if (keyPoints.isNotEmpty()) {
        reviewedIndices.size.toFloat() / keyPoints.size.toFloat()
    } else {
        0f
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.key_points_section_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.key_points_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.reviewed_count_fmt, reviewedIndices.size, keyPoints.size),
                style = MaterialTheme.typography.labelMedium,
                color = if (reviewedIndices.size == keyPoints.size && keyPoints.isNotEmpty()) {
                    LocalStudyColors.current.success
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            color = LocalStudyColors.current.success,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )

        keyPoints.forEachIndexed { index, point ->
            val reviewed = index in reviewedIndices
            val borderColor by animateColorAsState(
                targetValue = if (reviewed) {
                    LocalStudyColors.current.success.copy(alpha = 0.5f)
                } else {
                    LocalStudyColors.current.cardBorderStrong
                },
                label = "kp_border_$index",
            )
            val cardColor by animateColorAsState(
                targetValue = if (reviewed) {
                    LocalStudyColors.current.successContainer.copy(alpha = 0.3f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                label = "kp_bg_$index",
            )

            Surface(
                onClick = { onToggleKeyPoint(index) },
                shape = MaterialTheme.shapes.medium,
                color = cardColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("key_point_card_$index"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (reviewed) {
                                    LocalStudyColors.current.success
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (reviewed) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MultilingualText(
                            text = point.heading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (point.detail.isNotEmpty()) {
                            MultilingualText(
                                text = point.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizSection(
    questions: List<QuizQuestion>,
    selectedAnswers: Map<Int, Int>,
    quizSubmitted: Boolean,
    instantCheckEnabled: Boolean,
    onSelectAnswer: (Int, Int) -> Unit,
    onToggleInstantCheck: (Boolean) -> Unit,
    onCheckScore: () -> Unit,
    onRetakeQuiz: () -> Unit,
) {
    val semanticColors = LocalStudyColors.current
    val answeredCount = selectedAnswers.size
    val totalCount = questions.size
    val correctCount = questions.indices.count { idx ->
        selectedAnswers[idx] == questions[idx].correctIndex
    }
    val remainingCount = (totalCount - answeredCount).coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.quiz_section_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.answered_count_fmt, answeredCount, totalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.quiz_instant_check),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Switch(
                    checked = instantCheckEnabled,
                    onCheckedChange = onToggleInstantCheck,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("instant_check_switch"),
                )
            }
        }

        AnimatedVisibility(visible = quizSubmitted) {
            val pct = if (totalCount > 0) (correctCount * 100) / totalCount else 0
            val (accent, messageRes) = when {
                pct >= 100 -> semanticColors.success to R.string.quiz_score_mastered
                pct >= 80 -> MaterialTheme.colorScheme.primary to R.string.quiz_score_strong
                pct >= 60 -> semanticColors.warning to R.string.quiz_score_good
                else -> MaterialTheme.colorScheme.error to R.string.quiz_score_review
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quiz_score_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    ScoreRingGauge(
                        score = correctCount,
                        total = totalCount,
                        accentColor = accent,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(messageRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedButton(
                            onClick = onRetakeQuiz,
                            border = BorderStroke(1.dp, LocalStudyColors.current.cardBorderStrong),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("retake_quiz_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_retake_quiz),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        questions.forEachIndexed { qIdx, question ->
            val selectedOpt = selectedAnswers[qIdx]
            val revealForQuestion = quizSubmitted || (instantCheckEnabled && selectedOpt != null)

            QuizQuestionCard(
                index = qIdx,
                question = question,
                selectedOption = selectedOpt,
                revealed = revealForQuestion,
                onSelectOption = { optIdx -> onSelectAnswer(qIdx, optIdx) },
            )
        }

        if (!quizSubmitted) {
            Text(
                text = if (remainingCount > 0) {
                    stringResource(R.string.quiz_unanswered_hint, remainingCount)
                } else {
                    stringResource(R.string.quiz_all_answered_hint)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (remainingCount == 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onCheckScore,
                enabled = answeredCount > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("check_score_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_check_score),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun QuizQuestionCard(
    index: Int,
    question: QuizQuestion,
    selectedOption: Int?,
    revealed: Boolean,
    onSelectOption: (Int) -> Unit,
) {
    val letters = listOf("A", "B", "C", "D")
    val semanticColors = LocalStudyColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_question_$index"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semanticColors.cardBorderStrong),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.question_number_fmt, index + 1),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                MultilingualText(
                    text = question.question,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                question.options.forEachIndexed { optIdx, optionText ->
                    val isSelected = selectedOption == optIdx
                    val isCorrect = optIdx == question.correctIndex

                    val bgColor by animateColorAsState(
                        targetValue = when {
                            revealed && isCorrect -> semanticColors.successContainer.copy(alpha = 0.7f)
                            revealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                        label = "opt_bg_${index}_$optIdx",
                    )

                    val borderColor by animateColorAsState(
                        targetValue = when {
                            revealed && isCorrect -> semanticColors.success
                            revealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> semanticColors.cardBorder
                        },
                        label = "opt_border_${index}_$optIdx",
                    )

                    val badgeColor = when {
                        revealed && isCorrect -> semanticColors.success
                        revealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                    val badgeTextColor = when {
                        (revealed && (isCorrect || isSelected)) || isSelected -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .clickable(enabled = !revealed) { onSelectOption(optIdx) }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("quiz_option_${index}_$optIdx"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = letters.getOrElse(optIdx) { "${optIdx + 1}" },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = badgeTextColor,
                            )
                        }
                        MultilingualText(
                            text = optionText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (revealed && isCorrect) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = semanticColors.success,
                                modifier = Modifier.size(20.dp),
                            )
                        } else if (revealed && isSelected && !isCorrect) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = revealed && question.explanation.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, semanticColors.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.quiz_explanation_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        MultilingualText(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
