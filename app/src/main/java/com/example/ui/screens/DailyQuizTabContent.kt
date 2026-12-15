package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.CachedQuizAttemptUi
import com.example.data.DailyQuizBank
import com.example.data.DailyQuizQuestion
import com.example.data.DailyQuizStats
import com.example.data.ExamApplication
import com.example.ui.components.DailyQuizPdfExportDialog
import com.example.ui.components.DailyQuizSyncQueueDialog
import com.example.ui.components.DailyQuizSyncStatusChip
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricBadge
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DAILY_QUIZ_GOAL = 10
private const val FILTER_ALL_TOPICS = "All Topics"
private const val FILTER_ALL_DIFFICULTY = "ALL"

@Composable
fun DailyQuizTabContent(
    dailyQuizStats: DailyQuizStats,
    cachedQuestions: List<DailyQuizQuestion>,
    cachedAttempts: Map<String, CachedQuizAttemptUi>,
    allCachedAttempts: List<CachedQuizAttemptUi> = emptyList(),
    pendingSyncCount: Int,
    aspirantName: String = "ASAP Aspirant",
    isSyncing: Boolean,
    lastSyncedEpochMs: Long,
    isOnline: Boolean,
    isGuestMode: Boolean,
    isGeneratingDailyQuiz: Boolean,
    soundEffectsEnabled: Boolean,
    applications: List<ExamApplication>,
    analyses: List<AnswerKeyAnalysis>,
    onToggleSoundEffects: (Boolean) -> Unit,
    onSubmitAttempt: (question: DailyQuizQuestion, selectedOptionIndex: Int, hintUsed: Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onRetrySet: (questionIds: List<String>) -> Unit,
    onGenerateAiDailyQuiz: (examTitle: String, focusTopics: String, count: Int) -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    val todayKey = remember { DailyQuizBank.todayDateKey() }
    val todayLabel = remember { DailyQuizBank.todayPrettyLabel() }
    val fallbackCurated = remember(todayKey) { DailyQuizBank.getTodaysQuestions(todayKey) }
    val allQuestions = remember(cachedQuestions, fallbackCurated) {
        if (cachedQuestions.isNotEmpty()) cachedQuestions else fallbackCurated
    }

    var selectedTopic by rememberSaveable { mutableStateOf(FILTER_ALL_TOPICS) }
    var selectedDifficulty by rememberSaveable { mutableStateOf(FILTER_ALL_DIFFICULTY) }
    var unansweredOnly by rememberSaveable { mutableStateOf(false) }

    var revealedHints by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    var celebratedFilterKey by remember { mutableStateOf<String?>(null) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showPdfExportDialog by remember { mutableStateOf(false) }
    var showSyncQueueDialog by remember { mutableStateOf(false) }

    val pendingAttemptsList = remember(allCachedAttempts, cachedAttempts) {
        val source = if (allCachedAttempts.isNotEmpty()) allCachedAttempts else cachedAttempts.values.toList()
        source.filter { it.isPendingSync }
    }

    val topicCounts = remember(allQuestions) {
        val counts = linkedMapOf<String, Int>()
        allQuestions.forEach { q ->
            val t = q.topic.ifBlank { "General" }
            counts[t] = (counts[t] ?: 0) + 1
        }
        counts
    }

    val filteredQuestions = remember(
        allQuestions,
        selectedTopic,
        selectedDifficulty,
        unansweredOnly,
        cachedAttempts
    ) {
        allQuestions.filter { q ->
            val topicMatch = selectedTopic == FILTER_ALL_TOPICS ||
                q.topic.equals(selectedTopic, ignoreCase = true)
            val diffMatch = selectedDifficulty == FILTER_ALL_DIFFICULTY ||
                q.difficulty.equals(selectedDifficulty, ignoreCase = true)
            val answeredMatch = !unansweredOnly || q.id !in cachedAttempts
            topicMatch && diffMatch && answeredMatch
        }
    }

    LaunchedEffect(filteredQuestions.size, selectedTopic, selectedDifficulty) {
        if (filteredQuestions.isEmpty()) {
            currentIndex = 0
        } else if (currentIndex > filteredQuestions.lastIndex) {
            currentIndex = 0
        }
    }

    val filterKey = "$selectedTopic|$selectedDifficulty|${filteredQuestions.size}"
    val answeredInFiltered = remember(filteredQuestions, cachedAttempts) {
        filteredQuestions.count { it.id in cachedAttempts }
    }
    val correctInFiltered = remember(filteredQuestions, cachedAttempts) {
        filteredQuestions.count { q -> cachedAttempts[q.id]?.answeredCorrectly == true }
    }
    val setCompleted = filteredQuestions.isNotEmpty() && answeredInFiltered == filteredQuestions.size
    val setAccuracy = if (answeredInFiltered > 0) {
        ((correctInFiltered * 100.0) / answeredInFiltered).toInt().coerceIn(0, 100)
    } else 0

    LaunchedEffect(setCompleted, filterKey, soundEffectsEnabled) {
        if (setCompleted && setAccuracy >= 75 && celebratedFilterKey != filterKey) {
            celebratedFilterKey = filterKey
            if (soundEffectsEnabled) {
                MockSoundEffects.playHighScoreFanfare()
            }
        }
    }

    val goalProgress by animateFloatAsState(
        targetValue = (dailyQuizStats.todayAnswered.toFloat() / DAILY_QUIZ_GOAL.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "daily_quiz_goal_progress"
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 0. Top Visual Sync Status Indicator Chip + Quick Offline PDF Export Action
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                DailyQuizSyncStatusChip(
                    pendingSyncCount = pendingSyncCount,
                    isSyncing = isSyncing,
                    isOnline = isOnline,
                    isGuestMode = isGuestMode,
                    onClick = { showSyncQueueDialog = true },
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { showPdfExportDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("daily_quiz_export_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = "Export Daily Quiz PDF Report",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "PDF Report",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 1. Daily Practice Hero Card + Streak + Sound FX Toggle + Room Offline Sync Strip
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = todayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = GoldStreak.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = "Daily streak",
                                            tint = GoldStreak,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${dailyQuizStats.dailyStreak}d Streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldStreak
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Daily Practice Quiz",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Offline Room cache, instant hints & auto cloud sync",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Subtle Sound FX toggle pill (48dp touch target)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (soundEffectsEnabled) {
                                EmeraldSuccess.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (soundEffectsEnabled) EmeraldSuccess.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val next = !soundEffectsEnabled
                                    onToggleSoundEffects(next)
                                    if (next) MockSoundEffects.playCorrectAnswerChime()
                                }
                                .testTag("daily_quiz_sound_toggle")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (soundEffectsEnabled) {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    },
                                    contentDescription = if (soundEffectsEnabled) "Mute sound effects" else "Enable sound effects",
                                    tint = if (soundEffectsEnabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (soundEffectsEnabled) "FX On" else "Muted",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (soundEffectsEnabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Room Offline Cache & Reconnect Sync Status Banner
                    DailyQuizOfflineSyncStrip(
                        cachedCount = allQuestions.size,
                        pendingSyncCount = pendingSyncCount,
                        isSyncing = isSyncing,
                        lastSyncedEpochMs = lastSyncedEpochMs,
                        isOnline = isOnline,
                        isGuestMode = isGuestMode,
                        onSyncNow = onSyncNow
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetricBadge(
                            label = "TODAY",
                            value = "${dailyQuizStats.todayAnswered}/$DAILY_QUIZ_GOAL",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            label = "ACCURACY",
                            value = "${dailyQuizStats.todayAccuracyPercent}%",
                            accent = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            label = "ALL TIME",
                            value = "${dailyQuizStats.totalSolved}",
                            accent = CyanSpark,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (dailyQuizStats.todayAnswered >= DAILY_QUIZ_GOAL) {
                                "Daily goal smashed! Keep going for bonus mastery."
                            } else {
                                "Daily Target: ${dailyQuizStats.todayAnswered} of $DAILY_QUIZ_GOAL questions solved"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(goalProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = if (dailyQuizStats.todayAnswered >= DAILY_QUIZ_GOAL) EmeraldSuccess else MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        strokeCap = StrokeCap.Round,
                        color = if (dailyQuizStats.todayAnswered >= DAILY_QUIZ_GOAL) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Spacer(Modifier.height(12.dp))

                    FilledTonalButton(
                        onClick = { showAiDialog = true },
                        enabled = !isGeneratingDailyQuiz && isOnline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("generate_ai_daily_quiz_button")
                    ) {
                        when {
                            isGeneratingDailyQuiz -> {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Generating & caching AI questions...")
                            }
                            !isOnline -> {
                                Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Offline — Practice ${allQuestions.size} Cached Questions")
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Generate Fresh AI Questions & Cache Offline")
                            }
                        }
                    }
                }
            }
        }

        // 2. Topic-Wise & Difficulty Question Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Filter by Topic",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${filteredQuestions.size} Qs matched",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Topic Chips Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedTopic == FILTER_ALL_TOPICS,
                        onClick = {
                            selectedTopic = FILTER_ALL_TOPICS
                            currentIndex = 0
                        },
                        label = { Text("All Topics (${allQuestions.size})") },
                        modifier = Modifier.testTag("daily_topic_chip_all")
                    )
                    topicCounts.forEach { (topic, count) ->
                        FilterChip(
                            selected = selectedTopic.equals(topic, ignoreCase = true),
                            onClick = {
                                selectedTopic = topic
                                currentIndex = 0
                            },
                            label = { Text("$topic ($count)") },
                            modifier = Modifier.testTag(
                                "daily_topic_chip_${topic.lowercase().replace(" ", "_")}"
                            )
                        )
                    }
                }

                // Difficulty & Unanswered Filter Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        FILTER_ALL_DIFFICULTY to "All Levels",
                        "EASY" to "Easy",
                        "MEDIUM" to "Medium",
                        "HARD" to "Hard"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = selectedDifficulty == code,
                            onClick = {
                                selectedDifficulty = code
                                currentIndex = 0
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("daily_diff_chip_${code.lowercase()}")
                        )
                    }

                    FilterChip(
                        selected = unansweredOnly,
                        onClick = {
                            unansweredOnly = !unansweredOnly
                            currentIndex = 0
                        },
                        label = { Text("Unanswered Only") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier.testTag("daily_unanswered_only_chip")
                    )
                }
            }
        }

        // 3. Filtered Set Completion Celebration Banner
        if (setCompleted) {
            item {
                val high = setAccuracy >= 75
                val accent = if (high) EmeraldSuccess else GoldStreak
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Set completed",
                                tint = accent,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (high) "Awesome! Set Mastered ($setAccuracy%)" else "Set Complete ($setAccuracy% Accuracy)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Text(
                                    text = "$correctInFiltered / ${filteredQuestions.size} correct in $selectedTopic",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val idsToClear = filteredQuestions.map { it.id }
                                    revealedHints = revealedHints - idsToClear.toSet()
                                    celebratedFilterKey = null
                                    currentIndex = 0
                                    onRetrySet(idsToClear)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_quiz_retry_set_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry Set")
                            }
                            OutlinedButton(
                                onClick = { showPdfExportDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_quiz_complete_export_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export PDF")
                            }
                            Button(
                                onClick = { showAiDialog = true },
                                enabled = isOnline && !isGeneratingDailyQuiz,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isOnline) "More AI Qs" else "Offline")
                            }
                        }
                    }
                }
            }
        }

        // 4. Active Question Card (or Empty Filter State)
        if (filteredQuestions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.FilterList,
                    title = "No matching questions",
                    subtitle = if (unansweredOnly) {
                        "You've answered all cached questions in this filter! Turn off 'Unanswered Only' or generate fresh AI questions when online."
                    } else {
                        "No cached questions match this topic and difficulty combination. Reset filters to view all questions."
                    },
                    action = {
                        Button(
                            onClick = {
                                selectedTopic = FILTER_ALL_TOPICS
                                selectedDifficulty = FILTER_ALL_DIFFICULTY
                                unansweredOnly = false
                                currentIndex = 0
                            },
                            modifier = Modifier.testTag("daily_quiz_reset_filters_button")
                        ) {
                            Text("Reset Filters")
                        }
                    }
                )
            }
        } else {
            val safeIndex = currentIndex.coerceIn(0, filteredQuestions.lastIndex)
            val question = filteredQuestions[safeIndex]
            val cachedAttempt = cachedAttempts[question.id]
            val pickedIdx = cachedAttempt?.selectedOptionIndex
            val isAnswered = cachedAttempt != null
            val isHintVisible = (question.id in revealedHints) || (cachedAttempt?.hintUsed == true)

            // Compact Question Jump Strip
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    filteredQuestions.forEachIndexed { idx, q ->
                        val ans = cachedAttempts[q.id]
                        val isCurrent = idx == safeIndex
                        val pillBg = when {
                            ans == null && isCurrent -> MaterialTheme.colorScheme.primary
                            ans?.answeredCorrectly == true -> EmeraldSuccess
                            ans != null -> CrimsonUrgent
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val pillFg = when {
                            ans != null || isCurrent -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            border = if (isCurrent) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground)
                            } else null,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { currentIndex = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = pillFg
                                )
                            }
                        }
                    }
                }
            }

            // Main Interactive Question + Instant Hint + Options + Explanation Card
            item(key = question.id) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Top metadata badges
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = question.topic,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                val diffColor = when (question.difficulty.uppercase()) {
                                    "EASY" -> EmeraldSuccess
                                    "HARD" -> CrimsonUrgent
                                    else -> GoldStreak
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = diffColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = question.difficulty.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = diffColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (question.isAiGenerated) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CyanSpark.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "AI Cached",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CyanSpark,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Q ${safeIndex + 1}/${filteredQuestions.size}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (question.subTopic.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = question.subTopic,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = question.questionText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(Modifier.height(12.dp))

                        // Instant Hint Button + Result & Sync Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!isHintVisible) {
                                        revealedHints = revealedHints + question.id
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (soundEffectsEnabled) {
                                            MockSoundEffects.playHintSparkle()
                                        }
                                    } else {
                                        revealedHints = revealedHints - question.id
                                    }
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isHintVisible) GoldStreak else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_quiz_hint_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = "Instant hint",
                                    tint = GoldStreak,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isHintVisible) "Hide Hint" else "Instant Hint",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (cachedAttempt != null) {
                                val wasRight = cachedAttempt.answeredCorrectly
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = (if (wasRight) EmeraldSuccess else CrimsonUrgent).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (wasRight) "Correct!" else "Incorrect",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (wasRight) EmeraldSuccess else CrimsonUrgent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }

                                // Per-question Room/Cloud sync status badge
                                val pending = cachedAttempt.isPendingSync
                                val syncAccent = if (pending) GoldStreak else EmeraldSuccess
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = syncAccent.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (pending) Icons.Rounded.CloudQueue else Icons.Rounded.CloudDone,
                                            contentDescription = if (pending) "Queued offline" else "Synced to cloud",
                                            tint = syncAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (pending) {
                                                if (isGuestMode) "Room Local" else "Queued Offline"
                                            } else {
                                                "Synced"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = syncAccent
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isHintVisible,
                            enter = fadeIn(tween(200)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GoldStreak.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, GoldStreak.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .testTag("daily_quiz_hint_card")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = GoldStreak,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Instant Hint",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldStreak
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = question.hint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // 4 Interactive Option Cards
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            question.options.forEachIndexed { optIdx, optText ->
                                val letter = ('A' + optIdx).toString()
                                val isPicked = pickedIdx == optIdx
                                val isCorrectOpt = optIdx == question.correctIndex

                                val containerColor = when {
                                    !isAnswered -> MaterialTheme.colorScheme.surface
                                    isCorrectOpt -> EmeraldSuccess.copy(alpha = 0.14f)
                                    isPicked && !isCorrectOpt -> CrimsonUrgent.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val borderColor = when {
                                    !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                                    isCorrectOpt -> EmeraldSuccess
                                    isPicked && !isCorrectOpt -> CrimsonUrgent
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                val badgeColor = when {
                                    !isAnswered -> MaterialTheme.colorScheme.surfaceVariant
                                    isCorrectOpt -> EmeraldSuccess
                                    isPicked && !isCorrectOpt -> CrimsonUrgent
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                                val badgeTextColor = when {
                                    isAnswered && (isCorrectOpt || isPicked) -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = containerColor,
                                    border = BorderStroke(
                                        width = if (isAnswered && (isCorrectOpt || isPicked)) 2.dp else 1.dp,
                                        color = borderColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !isAnswered) {
                                            val isRight = optIdx == question.correctIndex
                                            onSubmitAttempt(question, optIdx, isHintVisible)
                                            haptics.performHapticFeedback(
                                                if (isRight) HapticFeedbackType.LongPress
                                                else HapticFeedbackType.TextHandleMove
                                            )
                                            if (soundEffectsEnabled) {
                                                if (isRight) {
                                                    MockSoundEffects.playCorrectAnswerChime()
                                                } else {
                                                    MockSoundEffects.playIncorrectSoftCue()
                                                }
                                            }
                                        }
                                        .testTag("daily_quiz_option_$optIdx")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = badgeColor,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeTextColor
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = optText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isAnswered && isCorrectOpt) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Correct option",
                                                tint = EmeraldSuccess,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else if (isAnswered && isPicked && !isCorrectOpt) {
                                            Icon(
                                                imageVector = Icons.Rounded.Cancel,
                                                contentDescription = "Incorrect option",
                                                tint = CrimsonUrgent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Instant Concept Explanation after answering
                        AnimatedVisibility(
                            visible = isAnswered,
                            enter = fadeIn(tween(240)) + expandVertically(tween(260))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp)
                                    .testTag("daily_quiz_explanation_card")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Concept Explanation",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = question.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Prev / Next Controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                                enabled = safeIndex > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_quiz_prev_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Previous")
                            }
                            Button(
                                onClick = {
                                    if (safeIndex < filteredQuestions.lastIndex) {
                                        currentIndex = safeIndex + 1
                                    } else {
                                        currentIndex = 0
                                    }
                                },
                                enabled = filteredQuestions.size > 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_quiz_next_button")
                            ) {
                                Text(if (safeIndex < filteredQuestions.lastIndex) "Next Question" else "Back to Q1")
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAiDialog) {
        val defaultExam = remember(applications) {
            applications.firstOrNull()?.examName?.ifBlank { "UPSC / SSC / GATE" } ?: "UPSC / SSC / GATE"
        }
        val defaultTopics = remember(selectedTopic, analyses) {
            if (selectedTopic != FILTER_ALL_TOPICS) {
                selectedTopic
            } else {
                analyses.flatMap { it.weakTopics }
                    .map { it.topic }
                    .distinct()
                    .take(3)
                    .joinToString(", ")
                    .ifBlank { "Polity, Economy, Quantitative Aptitude" }
            }
        }
        var examInput by remember(showAiDialog) { mutableStateOf(defaultExam) }
        var topicsInput by remember(showAiDialog) { mutableStateOf(defaultTopics) }
        var countChoice by remember(showAiDialog) { mutableIntStateOf(6) }

        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            title = { Text("Generate Fresh Daily Quiz") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Gemini AI will generate MCQs with instant hints and cache them locally in Room for offline practice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = examInput,
                        onValueChange = { examInput = it },
                        label = { Text("Target Exam") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = topicsInput,
                        onValueChange = { topicsInput = it },
                        label = { Text("Focus Topics") },
                        placeholder = { Text("e.g., Polity, Economy, Reasoning") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(4, 6, 8).forEach { count ->
                            FilterChip(
                                selected = countChoice == count,
                                onClick = { countChoice = count },
                                label = { Text("$count Qs") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAiDialog = false
                        selectedTopic = FILTER_ALL_TOPICS
                        selectedDifficulty = FILTER_ALL_DIFFICULTY
                        unansweredOnly = false
                        currentIndex = 0
                        onGenerateAiDailyQuiz(examInput, topicsInput, countChoice)
                    },
                    modifier = Modifier.testTag("confirm_generate_ai_daily_quiz")
                ) {
                    Text("Generate & Cache")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSyncQueueDialog) {
        DailyQuizSyncQueueDialog(
            pendingAttempts = pendingAttemptsList,
            totalCachedAttempts = allCachedAttempts.size.coerceAtLeast(cachedAttempts.size),
            lastSyncedEpochMs = lastSyncedEpochMs,
            isOnline = isOnline,
            isGuestMode = isGuestMode,
            isSyncing = isSyncing,
            onSyncNow = onSyncNow,
            onExportPdf = { showPdfExportDialog = true },
            onDismiss = { showSyncQueueDialog = false }
        )
    }

    if (showPdfExportDialog) {
        DailyQuizPdfExportDialog(
            aspirantName = aspirantName,
            stats = dailyQuizStats,
            cachedQuestions = allQuestions,
            todayAttempts = cachedAttempts,
            allCachedAttempts = allCachedAttempts,
            pendingSyncCount = pendingSyncCount,
            isOnline = isOnline,
            onDismiss = { showPdfExportDialog = false },
            onExportFeedback = onShowMessage
        )
    }
}

@Composable
private fun DailyQuizOfflineSyncStrip(
    cachedCount: Int,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    lastSyncedEpochMs: Long,
    isOnline: Boolean,
    isGuestMode: Boolean,
    onSyncNow: () -> Unit
) {
    val accent = when {
        !isOnline -> GoldStreak
        isSyncing -> CyanSpark
        pendingSyncCount > 0 && !isGuestMode -> GoldStreak
        else -> EmeraldSuccess
    }
    val icon = when {
        !isOnline -> Icons.Rounded.CloudOff
        isSyncing || (pendingSyncCount > 0 && !isGuestMode) -> Icons.Rounded.CloudSync
        else -> Icons.Rounded.CloudDone
    }
    val headline = when {
        !isOnline -> "Offline Mode · $cachedCount Qs Ready in Room"
        isSyncing -> "Syncing offline quiz attempts to cloud..."
        isGuestMode -> "Room Local Cache Active · $cachedCount Qs Offline-Ready"
        pendingSyncCount > 0 -> "$pendingSyncCount offline attempt(s) queued to sync"
        else -> "Room Cache ($cachedCount Qs) · Cloud Synced"
    }
    val subline = when {
        !isOnline && pendingSyncCount > 0 -> "$pendingSyncCount answer(s) saved locally — auto-syncs on reconnect"
        !isOnline -> "Answers save locally in Room SQLite and sync automatically when back online"
        isGuestMode -> "Sign in with Google anytime to back up daily attempts across devices"
        lastSyncedEpochMs > 0L -> {
            val formatted = remember(lastSyncedEpochMs) {
                SimpleDateFormat("hh:mm a", Locale.US).format(Date(lastSyncedEpochMs))
            }
            "Last synced at $formatted · Auto-sync enabled"
        }
        else -> "Auto-syncs immediately when online & queues offline"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_quiz_offline_sync_strip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = accent,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = headline,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isGuestMode && isOnline && pendingSyncCount > 0 && !isSyncing) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSyncNow() }
                        .testTag("daily_quiz_sync_now_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Sync Now",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}
