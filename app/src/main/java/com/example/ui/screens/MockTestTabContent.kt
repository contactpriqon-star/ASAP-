package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.MockSoundEffects
import com.example.data.AnswerKeyAnalysis
import com.example.data.ExamApplication
import com.example.data.MockTestAttempt
import com.example.data.PracticeQuestionItem
import com.example.data.TopicPerformanceItem
import com.example.firebase.UiState
import com.example.ui.components.AnimatedAccuracyRing
import com.example.ui.components.AnimatedOutcomeDistributionBar
import com.example.ui.components.AnimatedResultProgressBar
import com.example.ui.components.AnimatedTopicBreakdownCard
import com.example.ui.components.CelebratoryConfettiOverlay
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HighScoreCelebrationBanner
import com.example.ui.components.MetricBadge
import com.example.ui.components.MockCountdownBadge
import com.example.ui.components.MockPdfExportDialog
import com.example.ui.components.MockTimeUpDialog
import com.example.ui.components.MockTimerConfig
import com.example.ui.components.MockTimerCountdownProgressBar
import com.example.ui.components.MockTimerSettingsDialog
import com.example.ui.components.MockTimerSetupSection
import com.example.ui.components.MockTimerWarningBanner
import com.example.ui.components.StaggeredResultReveal
import com.example.ui.components.TimerAlertSeverity
import com.example.ui.components.TimerWarningEvent
import com.example.ui.components.evaluateTimerWarning
import com.example.ui.components.formatCountdownClock
import com.example.ui.components.isHighScorePerformance
import com.example.ui.components.playTimerWarningTone
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PrepAiTaskState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class ActiveMockSession(
    val examTitle: String,
    val topics: String,
    val durationSeconds: Long,
    val positiveMark: Double,
    val negativeMark: Double,
    val questions: List<PracticeQuestionItem>,
    val timerConfig: MockTimerConfig = MockTimerConfig()
)

private data class CompletedMockReport(
    val attempt: MockTestAttempt,
    val questions: List<PracticeQuestionItem>,
    val selectedOptionIndices: Map<Int, Int>
)

private data class MarkingSchemeOption(
    val label: String,
    val pos: Double,
    val neg: Double
)

private val MARKING_SCHEMES = listOf(
    MarkingSchemeOption("+2 / -0.5", 2.0, 0.5),
    MarkingSchemeOption("+4 / -1", 4.0, 1.0),
    MarkingSchemeOption("+1 / -0.25", 1.0, 0.25),
    MarkingSchemeOption("+1 / 0", 1.0, 0.0)
)

@Composable
fun MockTestTabContent(
    mockAttemptsState: UiState<List<MockTestAttempt>>,
    prepAiState: PrepAiTaskState,
    applications: List<ExamApplication>,
    analyses: List<AnswerKeyAnalysis>,
    onGenerateMockTest: (String, String, Int, Int, Double, Double) -> Unit,
    onSaveMockAttempt: (MockTestAttempt) -> Unit,
    onDeleteMockAttempt: (String) -> Unit,
    onResetPrepAiState: () -> Unit,
    onShowMessage: (String) -> Unit,
    soundEffectsEnabled: Boolean = true
) {
    var activeSession by remember { mutableStateOf<ActiveMockSession?>(null) }
    var completedReport by remember { mutableStateOf<CompletedMockReport?>(null) }
    var timerConfig by remember(soundEffectsEnabled) {
        mutableStateOf(
            MockTimerConfig(
                enableSoundAlerts = soundEffectsEnabled,
                enableAnswerSuccessSound = soundEffectsEnabled
            )
        )
    }

    // Automatically launch timed test runner when AI questions arrive
    LaunchedEffect(prepAiState) {
        if (prepAiState is PrepAiTaskState.MockTestReady) {
            activeSession = ActiveMockSession(
                examTitle = prepAiState.examTitle,
                topics = prepAiState.topics,
                durationSeconds = prepAiState.durationSeconds,
                positiveMark = prepAiState.positiveMark,
                negativeMark = prepAiState.negativeMark,
                questions = prepAiState.questions,
                timerConfig = timerConfig.copy(
                    durationMinutes = (prepAiState.durationSeconds / 60L).toInt()
                        .coerceIn(MockTimerConfig.MIN_TIMER_MINUTES, MockTimerConfig.MAX_TIMER_MINUTES)
                )
            )
            completedReport = null
            onResetPrepAiState()
        }
    }

    val currentMode = when {
        activeSession != null -> 1
        completedReport != null -> 2
        else -> 0
    }

    if (currentMode != 0) {
        AnimatedContent(
            targetState = currentMode,
            transitionSpec = {
                (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 18 }) togetherWith
                    fadeOut(tween(180))
            },
            label = "mock_test_stage_transition"
        ) { mode ->
            when (mode) {
                1 -> {
                    val currentSession = activeSession
                    if (currentSession != null) {
                        TimedMockRunnerView(
                            session = currentSession,
                            onAbort = { activeSession = null },
                            onSubmit = { selectedMap, timeTakenSec ->
                                val attempt = evaluateMockAttempt(
                                    session = currentSession,
                                    selectedOptionIndices = selectedMap,
                                    timeTakenSeconds = timeTakenSec
                                )
                                onSaveMockAttempt(attempt)
                                completedReport = CompletedMockReport(
                                    attempt = attempt,
                                    questions = currentSession.questions,
                                    selectedOptionIndices = selectedMap
                                )
                                activeSession = null
                            }
                        )
                    }
                }
                2 -> {
                    val currentReport = completedReport
                    if (currentReport != null) {
                        BackHandler { completedReport = null }
                        MockResultBreakdownView(
                            report = currentReport,
                            soundEffectsEnabled = timerConfig.enableSoundAlerts,
                            onClose = { completedReport = null },
                            onRetake = {
                                activeSession = ActiveMockSession(
                                    examTitle = currentReport.attempt.examTitle,
                                    topics = currentReport.attempt.topics,
                                    durationSeconds = currentReport.attempt.durationSeconds,
                                    positiveMark = currentReport.attempt.positiveMark,
                                    negativeMark = currentReport.attempt.negativeMark,
                                    questions = currentReport.questions,
                                    timerConfig = timerConfig.copy(
                                        durationMinutes = (currentReport.attempt.durationSeconds / 60L).toInt()
                                            .coerceIn(MockTimerConfig.MIN_TIMER_MINUTES, MockTimerConfig.MAX_TIMER_MINUTES)
                                    )
                                )
                                completedReport = null
                            },
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
        return
    }

    // Setup & History View
    var examTitle by rememberSaveable { mutableStateOf(applications.firstOrNull()?.examName ?: "UPSC CSE Prelims") }
    var topics by rememberSaveable { mutableStateOf("") }
    var questionCount by rememberSaveable { mutableIntStateOf(8) }
    var posMark by rememberSaveable { mutableDoubleStateOf(2.0) }
    var negMark by rememberSaveable { mutableDoubleStateOf(0.5) }
    var exportingHistoryAttempt by remember { mutableStateOf<MockTestAttempt?>(null) }

    val weakTopicsFromAnalyses = remember(analyses) {
        analyses.flatMap { it.weakTopics }.map { it.topic }.distinct().take(4).joinToString(", ")
    }
    val attempts = (mockAttemptsState as? UiState.Success)?.data.orEmpty()
    val isGenerating = prepAiState is PrepAiTaskState.Loading

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Timed Mock Builder Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Timed Mock Test Simulator",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Live countdown timer, negative marking, instant score & topic breakdown.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = examTitle,
                        onValueChange = { examTitle = it },
                        label = { Text("Target Exam") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mock_exam_input")
                    )

                    OutlinedTextField(
                        value = topics,
                        onValueChange = { topics = it },
                        label = { Text("Focus Topics (comma-separated)") },
                        placeholder = { Text("e.g. Polity, Economy, Modern History") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mock_topics_input")
                    )

                    if (weakTopicsFromAnalyses.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { topics = weakTopicsFromAnalyses },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Target Weak Topics: $weakTopicsFromAnalyses",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    // Question Count selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        Text("Questions:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(5, 8, 12, 15).forEach { count ->
                            FilterChip(
                                selected = questionCount == count,
                                onClick = { questionCount = count },
                                label = { Text("$count Qs") }
                            )
                        }
                    }

                    // Customizable Countdown Timer & Warning Alerts
                    MockTimerSetupSection(
                        config = timerConfig,
                        onConfigChange = { timerConfig = it }
                    )

                    // Marking scheme selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        Text("Marking:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MARKING_SCHEMES.forEach { scheme ->
                            FilterChip(
                                selected = posMark == scheme.pos && negMark == scheme.neg,
                                onClick = {
                                    posMark = scheme.pos
                                    negMark = scheme.neg
                                },
                                label = { Text(scheme.label) }
                            )
                        }
                    }

                    if (prepAiState is PrepAiTaskState.Loading) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = prepAiState.statusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (prepAiState is PrepAiTaskState.Error) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = prepAiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onResetPrepAiState) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }

                    Button(
                        enabled = !isGenerating,
                        onClick = {
                            if (examTitle.trim().isEmpty()) {
                                onShowMessage("Enter a target exam name to start your mock test.")
                            } else {
                                onGenerateMockTest(
                                    examTitle.trim(),
                                    topics.trim().ifBlank { "Core High-Yield Syllabus" },
                                    questionCount,
                                    timerConfig.durationMinutes,
                                    posMark,
                                    negMark
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("start_mock_test_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isGenerating) "Preparing Mock Paper..." else "Start ${timerConfig.durationMinutes}-Min Timed Mock Test")
                    }
                }
            }
        }

        // Past Mock Attempts History
        item {
            Text(
                text = "Recent Mock Test History (${attempts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        when (mockAttemptsState) {
            is UiState.Loading -> {
                item {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Timer,
                        title = "Couldn't load mock history",
                        subtitle = mockAttemptsState.message
                    )
                }
            }

            is UiState.Success -> {
                if (attempts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Timer,
                            title = "No Mock Attempts Yet",
                            subtitle = "Configure a timed exam above to benchmark your speed, accuracy, and topic-wise strengths."
                        )
                    }
                } else {
                    items(attempts, key = { it.id }) { attempt ->
                        MockAttemptHistoryCard(
                            attempt = attempt,
                            onExportPdf = { exportingHistoryAttempt = attempt },
                            onDelete = { onDeleteMockAttempt(attempt.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    val historyExportTarget = exportingHistoryAttempt
    if (historyExportTarget != null) {
        MockPdfExportDialog(
            attempt = historyExportTarget,
            onDismiss = { exportingHistoryAttempt = null },
            onExportFeedback = onShowMessage
        )
    }
}

@Composable
private fun TimedMockRunnerView(
    session: ActiveMockSession,
    onAbort: () -> Unit,
    onSubmit: (Map<Int, Int>, Long) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedAnswers by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var markedForReview by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var liveTimerConfig by remember(session) { mutableStateOf(session.timerConfig) }
    var totalSeconds by remember(session) { mutableLongStateOf(session.durationSeconds.coerceAtLeast(60L)) }
    var remainingSeconds by remember(session) { mutableLongStateOf(session.durationSeconds.coerceAtLeast(60L)) }
    var elapsedSeconds by remember(session) { mutableLongStateOf(0L) }
    var isPaused by remember(session) { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showTimerSettings by remember { mutableStateOf(false) }
    var showTimeUpDialog by remember { mutableStateOf(false) }
    var activeWarning by remember(session) { mutableStateOf<TimerWarningEvent?>(null) }
    var triggeredWarningIds by remember(session) { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler { showExitConfirm = true }

    // Live 1-second countdown timer supporting pause/resume, grace time, and custom timeout behavior
    LaunchedEffect(session, submitted, isPaused, showTimeUpDialog) {
        while (!submitted && !isPaused && !showTimeUpDialog && remainingSeconds > 0L) {
            delay(1000L)
            remainingSeconds = (remainingSeconds - 1L).coerceAtLeast(0L)
            elapsedSeconds += 1L
        }
        if (!submitted && !isPaused && !showTimeUpDialog && remainingSeconds == 0L) {
            if (liveTimerConfig.enableHapticAlerts) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (liveTimerConfig.enableSoundAlerts) {
                playTimerWarningTone(TimerAlertSeverity.CRITICAL)
            }
            if (liveTimerConfig.autoSubmitOnTimeout) {
                submitted = true
                onSubmit(selectedAnswers, elapsedSeconds.coerceAtLeast(1L))
            } else {
                showTimeUpDialog = true
            }
        }
    }

    // Evaluate customizable warning alert thresholds every second
    LaunchedEffect(remainingSeconds, totalSeconds, liveTimerConfig, isPaused) {
        if (!submitted && !isPaused && remainingSeconds > 0L) {
            val event = evaluateTimerWarning(
                remainingSeconds = remainingSeconds,
                totalSeconds = totalSeconds,
                config = liveTimerConfig,
                triggeredIds = triggeredWarningIds
            )
            if (event != null) {
                triggeredWarningIds = triggeredWarningIds + event.id
                activeWarning = event
                if (liveTimerConfig.enableHapticAlerts) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                if (liveTimerConfig.enableSoundAlerts) {
                    playTimerWarningTone(event.severity)
                }
            }
        }
    }

    // Auto-clear non-critical warning banners after 6 seconds so the workspace stays clean
    LaunchedEffect(activeWarning?.id) {
        val current = activeWarning ?: return@LaunchedEffect
        if (current.severity != TimerAlertSeverity.CRITICAL) {
            delay(6_000L)
            if (activeWarning?.id == current.id) {
                activeWarning = null
            }
        }
    }

    val isUrgent = remainingSeconds <= 60L
    val question = session.questions.getOrNull(currentIndex) ?: return

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky Live Timer Bar
        Surface(
            color = when {
                isPaused -> GoldStreak.copy(alpha = 0.10f)
                isUrgent -> CrimsonUrgent.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = { showExitConfirm = true }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit mock test")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MockCountdownBadge(
                        remainingSeconds = remainingSeconds,
                        totalSeconds = totalSeconds,
                        isPaused = isPaused,
                        hasActiveWarning = activeWarning != null,
                        onClick = { showTimerSettings = true }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${selectedAnswers.size}/${session.questions.size} answered • +${session.positiveMark}/-${session.negativeMark}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showSubmitConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("submit_mock_test_button")
                ) {
                    Text("Submit")
                }
            }
        }

        // Visual countdown progress bar shifting smoothly with remaining time
        MockTimerCountdownProgressBar(
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds
        )

        // Slide-in Warning Alert Banner whenever a configured threshold triggers
        MockTimerWarningBanner(
            event = activeWarning,
            onDismiss = { activeWarning = null }
        )

        // Question Palette Strip
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            session.questions.indices.forEach { idx ->
                val isCurrent = idx == currentIndex
                val isAnswered = selectedAnswers.containsKey(idx)
                val isMarked = idx in markedForReview
                val bgColor = when {
                    isCurrent -> MaterialTheme.colorScheme.primary
                    isMarked -> GoldStreak.copy(alpha = 0.22f)
                    isAnswered -> EmeraldSuccess.copy(alpha = 0.2f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val fgColor = when {
                    isCurrent -> MaterialTheme.colorScheme.onPrimary
                    isMarked -> GoldStreak
                    isAnswered -> EmeraldSuccess
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = CircleShape,
                    color = bgColor,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { currentIndex = idx }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = fgColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Question & Options Scroll Area
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Q${currentIndex + 1} • ${question.topic.ifBlank { "General" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (currentIndex in markedForReview) {
                                Text(
                                    text = "Marked for review",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldStreak,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = question.questionText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            itemsIndexed(question.options) { optIdx, optionText ->
                val isSelected = selectedAnswers[currentIndex] == optIdx
                val letter = ('A' + optIdx).toString()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            selectedAnswers = selectedAnswers + (currentIndex to optIdx)
                            if (liveTimerConfig.enableSoundAlerts) {
                                val correct = isOptionCorrect(optionText, question.correctAnswer, optIdx)
                                if (correct && liveTimerConfig.enableAnswerSuccessSound) {
                                    MockSoundEffects.playCorrectAnswerChime()
                                } else {
                                    MockSoundEffects.playOptionTap()
                                }
                            }
                        }
                        .testTag("mock_option_${currentIndex}_$optIdx")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stripLeadingOptionPrefix(optionText),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        // Bottom runner controls
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        enabled = selectedAnswers.containsKey(currentIndex),
                        onClick = { selectedAnswers = selectedAnswers - currentIndex }
                    ) {
                        Text("Clear")
                    }
                    TextButton(
                        onClick = {
                            markedForReview = if (currentIndex in markedForReview) {
                                markedForReview - currentIndex
                            } else {
                                markedForReview + currentIndex
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (currentIndex in markedForReview) Icons.Rounded.Flag else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = GoldStreak,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Review")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        enabled = currentIndex > 0,
                        onClick = { currentIndex = (currentIndex - 1).coerceAtLeast(0) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous", modifier = Modifier.size(16.dp))
                    }
                    Button(
                        onClick = {
                            if (currentIndex < session.questions.lastIndex) {
                                currentIndex += 1
                            } else {
                                showSubmitConfirm = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(if (currentIndex < session.questions.lastIndex) "Next" else "Finish")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        val unattempted = session.questions.size - selectedAnswers.size
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Mock Test?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Answered: ${selectedAnswers.size} / ${session.questions.size}\nUnattempted: $unattempted\nTime Remaining: ${formatCountdownClock(remainingSeconds)}"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        submitted = true
                        onSubmit(selectedAnswers, elapsedSeconds.coerceAtLeast(1L))
                    }
                ) {
                    Text("Submit & Score")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("Keep Solving") }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Exit Mock Test?", fontWeight = FontWeight.Bold) },
            text = { Text("Your current timer and answers won't be scored if you exit now.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonUrgent),
                    onClick = {
                        showExitConfirm = false
                        onAbort()
                    }
                ) { Text("Exit") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Stay") }
            }
        )
    }

    if (showTimerSettings) {
        MockTimerSettingsDialog(
            config = liveTimerConfig,
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds,
            isPaused = isPaused,
            allowTimeControls = true,
            onUpdateConfig = { liveTimerConfig = it },
            onTogglePause = { isPaused = !isPaused },
            onAddExtraMinutes = { addMins ->
                val addSecs = addMins * 60L
                remainingSeconds += addSecs
                totalSeconds += addSecs
                activeWarning = null
            },
            onDismiss = { showTimerSettings = false }
        )
    }

    if (showTimeUpDialog) {
        MockTimeUpDialog(
            answeredCount = selectedAnswers.size,
            totalQuestions = session.questions.size,
            onSubmitNow = {
                showTimeUpDialog = false
                submitted = true
                onSubmit(selectedAnswers, elapsedSeconds.coerceAtLeast(1L))
            },
            onAddGraceMinutes = { graceMins ->
                val addSecs = graceMins * 60L
                remainingSeconds = addSecs
                totalSeconds += addSecs
                activeWarning = null
                showTimeUpDialog = false
            }
        )
    }
}

@Composable
private fun MockResultBreakdownView(
    report: CompletedMockReport,
    soundEffectsEnabled: Boolean = true,
    onClose: () -> Unit,
    onRetake: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val attempt = report.attempt
    val revealedTracker = remember(report) { mutableMapOf<Any, Boolean>() }
    val isHighScore = remember(attempt) {
        isHighScorePerformance(
            accuracyPercent = attempt.accuracyPercent,
            scoreObtained = attempt.scoreObtained,
            maxScore = attempt.maxScore
        )
    }
    var confettiTrigger by remember(report) { mutableIntStateOf(0) }
    var showExportDialog by remember { mutableStateOf(false) }

    var heroCountStarted by remember(report) { mutableStateOf(false) }
    LaunchedEffect(report) {
        delay(80L)
        heroCountStarted = true
        if (isHighScore && soundEffectsEnabled) {
            MockSoundEffects.playHighScoreFanfare()
        }
    }

    val animatedScore by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.scoreObtained.toFloat() else 0f,
        animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
        label = "mock_net_score_count"
    )
    val animatedCorrect by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.correctCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "mock_correct_count"
    )
    val animatedWrong by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.wrongCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "mock_wrong_count"
    )
    val animatedSkipped by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.unattemptedCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "mock_skipped_count"
    )

    val scoreText = String.format(Locale.US, "%.2f / %.1f", animatedScore.toDouble(), attempt.maxScore)
    val scoreRatio = if (attempt.maxScore > 0.0) {
        (attempt.scoreObtained / attempt.maxScore).toFloat().coerceIn(0f, 1f)
    } else 0f
    val accuracyColor = when {
        attempt.accuracyPercent >= 75.0 -> EmeraldSuccess
        attempt.accuracyPercent >= 45.0 -> GoldStreak
        else -> CrimsonUrgent
    }
    val topicOffset = 2
    val solutionsHeaderIndex = topicOffset + attempt.topicBreakdowns.size

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Score Summary Hero Card
            item(key = "hero_summary") {
                StaggeredResultReveal(
                    revealKey = "hero_summary",
                    staggerIndex = 0,
                    revealedTracker = revealedTracker
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        border = BorderStroke(
                            width = if (isHighScore) 1.5.dp else 1.dp,
                            color = if (isHighScore) GoldStreak.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            if (isHighScore) {
                                HighScoreCelebrationBanner(
                                    accuracyPercent = attempt.accuracyPercent,
                                    onReplayConfetti = { confettiTrigger++ },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                            Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Instant Score Report",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = attempt.examTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Time taken: ${formatTimerMmSs(attempt.timeTakenSeconds)} / ${formatTimerMmSs(attempt.durationSeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                AnimatedAccuracyRing(
                                    accuracyPercent = attempt.accuracyPercent,
                                    size = 86.dp,
                                    strokeWidth = 7.dp,
                                    accentColor = accuracyColor,
                                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    animationKey = report,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Net Score: $scoreText",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(scoreRatio * 100f).roundToInt()}% of max",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        AnimatedResultProgressBar(
                            targetProgress = scoreRatio,
                            color = MaterialTheme.colorScheme.primary,
                            height = 8.dp,
                            delayMs = 140,
                            durationMs = 740,
                            animationKey = report
                        )

                        Spacer(Modifier.height(12.dp))
                        AnimatedOutcomeDistributionBar(
                            correctCount = attempt.correctCount,
                            wrongCount = attempt.wrongCount,
                            skippedCount = attempt.unattemptedCount,
                            height = 9.dp,
                            animationKey = report
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricBadge("Correct", "${animatedCorrect.roundToInt()}", EmeraldSuccess, Modifier.weight(1f))
                            MetricBadge("Wrong", "${animatedWrong.roundToInt()}", CrimsonUrgent, Modifier.weight(1f))
                            MetricBadge("Skipped", "${animatedSkipped.roundToInt()}", GoldStreak, Modifier.weight(1f))
                        }

                        Spacer(Modifier.height(14.dp))
                        FilledTonalButton(
                            onClick = { showExportDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_mock_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Export Multi-Format PDF Report", fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onRetake, modifier = Modifier.weight(1f)) {
                                Text("Retake Test")
                            }
                            Button(onClick = onClose, modifier = Modifier.weight(1f).testTag("mock_report_done_button")) {
                                Text("Back to Setup")
                            }
                        }
                    }
                }
            }
        }

        // Topic-wise Performance Breakdown
        if (attempt.topicBreakdowns.isNotEmpty()) {
            item(key = "topic_header") {
                StaggeredResultReveal(
                    revealKey = "topic_header",
                    staggerIndex = 1,
                    revealedTracker = revealedTracker
                ) {
                    Text(
                        text = "Topic-Wise Performance Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            itemsIndexed(
                items = attempt.topicBreakdowns,
                key = { idx, item -> "topic_${idx}_${item.topic}" }
            ) { idx, item ->
                AnimatedTopicBreakdownCard(
                    item = item,
                    staggerIndex = topicOffset + idx,
                    revealKey = "topic_${idx}_${item.topic}",
                    revealedTracker = revealedTracker
                )
            }
        }

        // Detailed Question Solutions
        item(key = "solutions_header") {
            StaggeredResultReveal(
                revealKey = "solutions_header",
                staggerIndex = solutionsHeaderIndex,
                revealedTracker = revealedTracker
            ) {
                Text(
                    text = "Question-by-Question Solutions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        itemsIndexed(
            items = report.questions,
            key = { idx, _ -> "solution_$idx" }
        ) { idx, q ->
            val selectedIdx = report.selectedOptionIndices[idx]
            val selectedText = selectedIdx?.let { q.options.getOrNull(it) }
            val isCorrect = selectedIdx != null && selectedText != null &&
                isOptionCorrect(selectedText, q.correctAnswer, selectedIdx)
            val statusColor = when {
                selectedIdx == null -> GoldStreak
                isCorrect -> EmeraldSuccess
                else -> CrimsonUrgent
            }
            val statusLabel = when {
                selectedIdx == null -> "Skipped"
                isCorrect -> "Correct (+${attempt.positiveMark})"
                else -> "Wrong (-${attempt.negativeMark})"
            }

            StaggeredResultReveal(
                revealKey = "solution_$idx",
                staggerIndex = solutionsHeaderIndex + 1 + idx,
                revealedTracker = revealedTracker
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Q${idx + 1} • ${q.topic}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanSpark,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = q.questionText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (selectedText != null) {
                            Text(
                                text = "Your Answer: $selectedText",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCorrect) EmeraldSuccess else CrimsonUrgent
                            )
                        }
                        Text(
                            text = "Correct Answer: ${q.correctAnswer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (q.explanation.isNotBlank()) {
                            Text(
                                text = q.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
        }

        CelebratoryConfettiOverlay(
            enabled = isHighScore,
            triggerKey = report to confettiTrigger,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showExportDialog) {
        MockPdfExportDialog(
            attempt = attempt,
            questions = report.questions,
            selectedOptionIndices = report.selectedOptionIndices,
            onDismiss = { showExportDialog = false },
            onExportFeedback = onShowMessage
        )
    }
}

@Composable
private fun MockAttemptHistoryCard(
    attempt: MockTestAttempt,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val pct = attempt.accuracyPercent.roundToInt()
    val scoreFormatted = String.format(Locale.US, "%.2f / %.1f", attempt.scoreObtained, attempt.maxScore)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attempt.examTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${attempt.topics.ifBlank { "General" }} • ${formatTimerMmSs(attempt.timeTakenSeconds)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (pct >= 70) EmeraldSuccess.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (pct >= 70) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onExportPdf,
                    modifier = Modifier.testTag("export_history_pdf_${attempt.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = "Export score report PDF",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete mock attempt",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Score: $scoreFormatted  •  ✓ ${attempt.correctCount}  ✗ ${attempt.wrongCount}  – ${attempt.unattemptedCount}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (attempt.topicBreakdowns.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    attempt.topicBreakdowns.take(5).forEach { tb ->
                        val tColor = when {
                            tb.accuracyPercent >= 75.0 -> EmeraldSuccess
                            tb.accuracyPercent >= 45.0 -> GoldStreak
                            else -> CrimsonUrgent
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${tb.topic}: ${tb.accuracyPercent.roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = tColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun evaluateMockAttempt(
    session: ActiveMockSession,
    selectedOptionIndices: Map<Int, Int>,
    timeTakenSeconds: Long
): MockTestAttempt {
    var correct = 0L
    var wrong = 0L
    var unattempted = 0L

    val topicBuckets = linkedMapOf<String, Triple<Long, Long, Long>>() // correct, wrong, skipped

    session.questions.forEachIndexed { idx, q ->
        val topicKey = q.topic.trim().ifBlank { "General" }
        val prev = topicBuckets[topicKey] ?: Triple(0L, 0L, 0L)
        val selIdx = selectedOptionIndices[idx]
        if (selIdx == null) {
            unattempted++
            topicBuckets[topicKey] = Triple(prev.first, prev.second, prev.third + 1L)
        } else {
            val selText = q.options.getOrNull(selIdx).orEmpty()
            if (isOptionCorrect(selText, q.correctAnswer, selIdx)) {
                correct++
                topicBuckets[topicKey] = Triple(prev.first + 1L, prev.second, prev.third)
            } else {
                wrong++
                topicBuckets[topicKey] = Triple(prev.first, prev.second + 1L, prev.third)
            }
        }
    }

    val total = session.questions.size.toLong()
    val scoreObtained = (correct * session.positiveMark) - (wrong * session.negativeMark)
    val maxScore = total * session.positiveMark
    val attempted = correct + wrong
    val accuracyPercent = if (attempted > 0L) {
        (correct.toDouble() / attempted.toDouble()) * 100.0
    } else 0.0

    val breakdowns = topicBuckets.map { (topic, counts) ->
        val tTotal = counts.first + counts.second + counts.third
        val tAttempted = counts.first + counts.second
        val tAcc = if (tAttempted > 0L) (counts.first.toDouble() / tAttempted.toDouble()) * 100.0 else 0.0
        TopicPerformanceItem(
            topic = topic,
            totalCount = tTotal,
            correctCount = counts.first,
            wrongCount = counts.second,
            skippedCount = counts.third,
            accuracyPercent = tAcc
        )
    }

    return MockTestAttempt(
        examTitle = session.examTitle,
        topics = session.topics,
        durationSeconds = session.durationSeconds,
        timeTakenSeconds = timeTakenSeconds.coerceIn(0L, session.durationSeconds),
        positiveMark = session.positiveMark,
        negativeMark = session.negativeMark,
        totalQuestions = total,
        correctCount = correct,
        wrongCount = wrong,
        unattemptedCount = unattempted,
        scoreObtained = scoreObtained,
        maxScore = maxScore,
        accuracyPercent = accuracyPercent,
        topicBreakdowns = breakdowns
    )
}

private fun isOptionCorrect(selectedOption: String, correctAnswer: String, selectedIndex: Int): Boolean {
    val normSelected = selectedOption.trim().lowercase()
    val normCorrect = correctAnswer.trim().lowercase()
    if (normCorrect.isEmpty()) return false
    if (normSelected == normCorrect) return true

    val letter = ('a' + selectedIndex).toString()
    // Match "a", "a.", "a)", "(a)", "option a"
    val correctLetter = extractLeadingLetter(normCorrect)
    if (correctLetter != null && correctLetter == letter) return true

    val cleanSelected = stripLeadingOptionPrefix(normSelected).trim()
    val cleanCorrect = stripLeadingOptionPrefix(normCorrect).trim()
    if (cleanSelected.isNotEmpty() && cleanCorrect.isNotEmpty() && cleanSelected == cleanCorrect) return true

    return false
}

private fun extractLeadingLetter(text: String): String? {
    val t = text.trim()
    if (t.length == 1 && t[0] in 'a'..'f') return t
    val regex = Regex("""^(?:option\s*)?\(?([a-f])\)?(?:[\.\)\:\-\s]|$)""")
    return regex.find(t)?.groupValues?.getOrNull(1)
}

private fun stripLeadingOptionPrefix(text: String): String {
    return text.trim().replace(Regex("""^(?:[A-Fa-f][\.\)\:\-]\s*|\([A-Fa-f]\)\s*)"""), "")
}

private fun formatTimerMmSs(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
