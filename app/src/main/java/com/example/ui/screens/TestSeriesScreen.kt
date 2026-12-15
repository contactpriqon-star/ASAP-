package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.SubscriptionActivity
import com.example.audio.MockSoundEffects
import com.example.data.CommunityExamCategories
import com.example.data.CommunityMockTest
import com.example.data.MockTestAttempt
import com.example.data.SubscriptionPlanTier
import com.example.data.TestLeaderboardEntry
import com.example.data.TopicPerformanceItem
import com.example.data.UserSubscription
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
import com.example.ui.components.MockTimerConfig
import com.example.ui.components.MockTimerCountdownProgressBar
import com.example.ui.components.MockTimerSettingsDialog
import com.example.ui.components.MockTimerWarningBanner
import com.example.ui.components.StaggeredResultReveal
import com.example.ui.components.TimerAlertSeverity
import com.example.ui.components.TimerWarningEvent
import com.example.ui.components.evaluateTimerWarning
import com.example.ui.components.isHighScorePerformance
import com.example.ui.components.playTimerWarningTone
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class CompletedCommunityRun(
    val test: CommunityMockTest,
    val attempt: MockTestAttempt,
    val selectedOptionIndices: Map<Int, Int>
)

@Composable
fun TestSeriesScreen(
    currentUserId: String,
    isGuestMode: Boolean,
    subscriptionState: UiState<UserSubscription?>,
    communityTestsState: UiState<List<CommunityMockTest>>,
    selectedLeaderboardTestId: String?,
    leaderboardState: UiState<List<TestLeaderboardEntry>>,
    isPublishingTest: Boolean,
    onSelectLeaderboardTest: (String?) -> Unit,
    onGenerateAndPublishTest: (
        examCategory: String,
        examTitle: String,
        topics: String,
        questionCount: Int,
        durationMinutes: Int,
        positiveMark: Double,
        negativeMark: Double,
        onPublished: () -> Unit
    ) -> Unit,
    onSubmitTestResult: (CommunityMockTest, MockTestAttempt) -> Unit,
    onDeletePublishedTest: (String) -> Unit,
    onUpgradeToGoogle: () -> Unit,
    soundEffectsEnabled: Boolean = true
) {
    val context = LocalContext.current
    val allTests = (communityTestsState as? UiState.Success)?.data.orEmpty()
    val activeSub = (subscriptionState as? UiState.Success)?.data
    val activeTier = activeSub?.tierEnum ?: SubscriptionPlanTier.FREE
    val isPaidSubscriber = !isGuestMode &&
        (activeTier == SubscriptionPlanTier.PRO || activeTier == SubscriptionPlanTier.SCHOLAR)

    var selectedExamFilter by rememberSaveable { mutableStateOf("All Exams") }
    var activeRunningTest by remember { mutableStateOf<CommunityMockTest?>(null) }
    var completedRun by remember { mutableStateOf<CompletedCommunityRun?>(null) }
    var showPublishDialog by remember { mutableStateOf(false) }

    val leaderboardTest = remember(allTests, selectedLeaderboardTestId) {
        allTests.firstOrNull { it.id == selectedLeaderboardTestId }
    }

    // 1. Active Timed Test Runner
    val running = activeRunningTest
    if (running != null) {
        CommunityMockRunner(
            test = running,
            soundEffectsEnabled = soundEffectsEnabled,
            onCancel = { activeRunningTest = null },
            onComplete = { attempt, selections ->
                onSubmitTestResult(running, attempt)
                completedRun = CompletedCommunityRun(
                    test = running,
                    attempt = attempt,
                    selectedOptionIndices = selections
                )
                activeRunningTest = null
            }
        )
        return
    }

    // 2. Post-Test Instant Score + Answer Review
    val finished = completedRun
    if (finished != null) {
        CommunityRunResultView(
            run = finished,
            soundEffectsEnabled = soundEffectsEnabled,
            onViewLeaderboard = {
                onSelectLeaderboardTest(finished.test.id)
                completedRun = null
            },
            onDone = { completedRun = null }
        )
        return
    }

    // 3. Live Ranked Aspirants Leaderboard View
    if (leaderboardTest != null) {
        CommunityLeaderboardView(
            test = leaderboardTest,
            currentUserId = currentUserId,
            leaderboardState = leaderboardState,
            onBack = { onSelectLeaderboardTest(null) },
            onStartTest = {
                onSelectLeaderboardTest(null)
                activeRunningTest = leaderboardTest
            }
        )
        return
    }

    // 4. Main Exam-Wise Community Test Series Screen
    val examChips = remember(allTests) {
        val discovered = allTests.map { it.examCategory }.filter { it.isNotBlank() }
        listOf("All Exams") + (CommunityExamCategories.PRESETS + discovered).distinct()
    }
    val filteredTests = remember(allTests, selectedExamFilter) {
        if (selectedExamFilter == "All Exams") allTests
        else allTests.filter { it.examCategory.equals(selectedExamFilter, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Cloud Test Series",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Select an exam • Attempt free • Compare live ranks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EmeraldSuccess
                        ) {
                            Text(
                                text = "FREE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricBadge(
                            label = "Cloud Tests",
                            value = "${allTests.size}",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            label = "Exams",
                            value = "${allTests.map { it.examCategory }.distinct().size}",
                            accent = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            label = "Access",
                            value = "Free All",
                            accent = GoldStreak,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Guest Sign-In Card or Subscriber Generator Card
        item {
            if (isGuestMode) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Sign In Free to Join Cloud Test Series",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "All subscriber-generated mock tests and live aspirant leaderboards are 100% free to attempt once you sign in with Google.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = onUpgradeToGoogle,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_series_guest_signin_button")
                        ) {
                            Text("Sign in with Google (Free)")
                        }
                    }
                }
            } else if (isPaidSubscriber) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = GoldStreak,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${activeTier.displayName} Creator Access Active",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Generate AI mock tests that save directly to the cloud for all aspirants to attempt & rank on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showPublishDialog = true },
                            enabled = !isPublishingTest,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_publish_community_test_button")
                        ) {
                            if (isPublishingTest) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Generating & Publishing to Cloud...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Generate & Publish Cloud Test")
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Attempt Every Test Series Free",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Subscribe to Pro/Scholar to generate & publish new AI tests to the cloud.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { context.startActivity(SubscriptionActivity.createIntent(context)) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("test_series_view_plans_button")
                        ) {
                            Text("Plans", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Exam Filter Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Exam",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    examChips.forEach { exam ->
                        val count = if (exam == "All Exams") allTests.size
                        else allTests.count { it.examCategory.equals(exam, ignoreCase = true) }
                        FilterChip(
                            selected = selectedExamFilter == exam,
                            onClick = { selectedExamFilter = exam },
                            label = {
                                Text(if (count > 0) "$exam ($count)" else exam)
                            },
                            modifier = Modifier.testTag("exam_filter_${exam.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }
        }

        // Loaded Test Series State
        when (communityTestsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "Could not load Cloud Test Series",
                        subtitle = communityTestsState.message
                    )
                }
            }

            is UiState.Success -> {
                if (filteredTests.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.EmojiEvents,
                            title = if (selectedExamFilter == "All Exams") {
                                "No Cloud Mock Tests Published Yet"
                            } else {
                                "No $selectedExamFilter Tests Yet"
                            },
                            subtitle = if (isPaidSubscriber) {
                                "Tap \"Generate & Publish Cloud Test\" above to publish the first $selectedExamFilter test series for all aspirants!"
                            } else {
                                "Subscribers generate AI mock tests that appear here automatically — check All Exams or activate Pro/Scholar to publish the first one."
                            }
                        )
                    }
                } else {
                    items(filteredTests, key = { it.id }) { test ->
                        CommunityTestCard(
                            test = test,
                            isOwner = test.creatorId == currentUserId,
                            onStartTest = { activeRunningTest = test },
                            onViewRanks = { onSelectLeaderboardTest(test.id) },
                            onDelete = { onDeletePublishedTest(test.id) }
                        )
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        GeneratePublishTestDialog(
            defaultCategory = if (selectedExamFilter == "All Exams") "UPSC CSE" else selectedExamFilter,
            isBusy = isPublishingTest,
            onDismiss = { if (!isPublishingTest) showPublishDialog = false },
            onGenerate = { category, title, topics, qCount, mins, pos, neg ->
                onGenerateAndPublishTest(category, title, topics, qCount, mins, pos, neg) {
                    showPublishDialog = false
                    selectedExamFilter = category
                }
            }
        )
    }
}

@Composable
private fun CommunityTestCard(
    test: CommunityMockTest,
    isOwner: Boolean,
    onStartTest: () -> Unit,
    onViewRanks: () -> Unit,
    onDelete: () -> Unit
) {
    val mins = (test.durationSeconds / 60L).coerceAtLeast(1L)
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("community_test_card_${test.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = test.examCategory,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = GoldStreak.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "By ${test.creatorName.take(20)} • ${test.creatorPlanTier}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = GoldStreak,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (isOwner) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete published test",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = test.examTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (test.topics.isNotBlank()) {
                Text(
                    text = test.topics,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TestMetaChip("${test.questions.size} Qs")
                TestMetaChip("$mins min")
                TestMetaChip("+${formatMark(test.positiveMark)} / -${formatMark(test.negativeMark)}")
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onStartTest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("start_community_test_${test.id}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start Free")
                }
                FilledTonalButton(
                    onClick = onViewRanks,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("view_ranks_${test.id}")
                ) {
                    Icon(Icons.Rounded.Leaderboard, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ranks")
                }
            }
        }
    }
}

@Composable
private fun TestMetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CommunityLeaderboardView(
    test: CommunityMockTest,
    currentUserId: String,
    leaderboardState: UiState<List<TestLeaderboardEntry>>,
    onBack: () -> Unit,
    onStartTest: () -> Unit
) {
    BackHandler { onBack() }

    val entries = (leaderboardState as? UiState.Success)?.data.orEmpty()
    val myRankIndex = entries.indexOfFirst { it.userId == currentUserId }
    val myEntry = if (myRankIndex >= 0) entries[myRankIndex] else null

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("leaderboard_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Test Series")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = test.examTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${test.examCategory} • Aspirants Rank & Score Board (${entries.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onStartTest,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (myEntry != null) "Retake" else "Attempt")
                }
            }
        }

        if (myEntry != null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(16.dp).fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "YOUR LIVE RANK",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "#${myRankIndex + 1} of ${entries.size}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${formatScore(myEntry.scoreObtained)} / ${formatScore(myEntry.maxScore)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${myEntry.accuracyPercent.roundToInt()}% acc • ${formatDuration(myEntry.timeTakenSeconds)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        when (leaderboardState) {
            is UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Leaderboard,
                        title = "Unable to load rankings",
                        subtitle = leaderboardState.message
                    )
                }
            }

            is UiState.Success -> {
                if (entries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.EmojiEvents,
                            title = "No Ranks Recorded Yet",
                            subtitle = "Be the first aspirant to attempt \"${test.examTitle}\" and claim Rank #1!"
                        )
                    }
                } else {
                    itemsIndexed(entries, key = { _, item -> item.userId.ifBlank { item.id } }) { index, entry ->
                        val rank = index + 1
                        val isMe = entry.userId == currentUserId
                        val rankColor = when (rank) {
                            1 -> GoldStreak
                            2 -> Color(0xFF94A3B8)
                            3 -> Color(0xFFCD7F32)
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isMe) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isMe || rank == 1) 1.5.dp else 1.dp,
                                color = if (isMe) MaterialTheme.colorScheme.primary else if (rank == 1) GoldStreak.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = rankColor.copy(alpha = 0.18f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "#$rank",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = rankColor
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.aspirantName.ifBlank { "Aspirant" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isMe) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "YOU",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${entry.correctCount}✓ ${entry.wrongCount}✗ • ${entry.accuracyPercent.roundToInt()}% acc • ${formatDuration(entry.timeTakenSeconds)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatScore(entry.scoreObtained),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "/ ${formatScore(entry.maxScore)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
private fun CommunityMockRunner(
    test: CommunityMockTest,
    soundEffectsEnabled: Boolean = true,
    onCancel: () -> Unit,
    onComplete: (MockTestAttempt, Map<Int, Int>) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var showExitConfirm by remember { mutableStateOf(false) }
    var showTimerSettings by remember { mutableStateOf(false) }
    BackHandler { showExitConfirm = true }

    val questions = test.questions
    val totalDurationSec = test.durationSeconds.coerceAtLeast(60L)
    var currentIndex by remember { mutableIntStateOf(0) }
    var remainingSeconds by remember(test.id) { mutableLongStateOf(totalDurationSec) }
    var selections by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var markedReview by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var submitted by remember { mutableStateOf(false) }
    var timerConfig by remember(test.id, soundEffectsEnabled) {
        mutableStateOf(
            MockTimerConfig(
                durationMinutes = (totalDurationSec / 60L).toInt().coerceAtLeast(1),
                autoSubmitOnTimeout = true,
                enableSoundAlerts = soundEffectsEnabled,
                enableAnswerSuccessSound = soundEffectsEnabled
            )
        )
    }
    var activeWarning by remember(test.id) { mutableStateOf<TimerWarningEvent?>(null) }
    var triggeredWarningIds by remember(test.id) { mutableStateOf<Set<String>>(emptySet()) }

    fun finishExam() {
        if (submitted) return
        submitted = true
        val elapsed = (test.durationSeconds - remainingSeconds).coerceIn(0L, test.durationSeconds)
        var correct = 0L
        var wrong = 0L
        var unattempted = 0L
        val byTopic = linkedMapOf<String, MutableList<Int>>() // 1=correct, -1=wrong, 0=skip

        questions.forEachIndexed { idx, q ->
            val pickedIdx = selections[idx]
            val correctIdx = optionLetterToIndex(q.correctAnswer, q.options)
            val topicName = q.topic.ifBlank { test.examCategory }
            val list = byTopic.getOrPut(topicName) { mutableListOf() }
            when {
                pickedIdx == null -> {
                    unattempted++
                    list.add(0)
                }
                pickedIdx == correctIdx -> {
                    correct++
                    list.add(1)
                }
                else -> {
                    wrong++
                    list.add(-1)
                }
            }
        }

        val score = (correct * test.positiveMark) - (wrong * test.negativeMark)
        val maxScore = (questions.size * test.positiveMark).coerceAtLeast(1.0)
        val attempted = correct + wrong
        val accuracy = if (attempted > 0L) (correct * 100.0) / attempted else 0.0
        val breakdowns = byTopic.map { (topic, outcomes) ->
            val c = outcomes.count { it == 1 }.toLong()
            val w = outcomes.count { it == -1 }.toLong()
            val s = outcomes.count { it == 0 }.toLong()
            val att = c + w
            TopicPerformanceItem(
                topic = topic,
                totalCount = outcomes.size.toLong(),
                correctCount = c,
                wrongCount = w,
                skippedCount = s,
                accuracyPercent = if (att > 0L) (c * 100.0) / att else 0.0
            )
        }

        val attempt = MockTestAttempt(
            examTitle = test.examTitle,
            topics = test.topics.ifBlank { test.examCategory },
            durationSeconds = test.durationSeconds,
            timeTakenSeconds = elapsed,
            positiveMark = test.positiveMark,
            negativeMark = test.negativeMark,
            totalQuestions = questions.size.toLong(),
            correctCount = correct,
            wrongCount = wrong,
            unattemptedCount = unattempted,
            scoreObtained = score,
            maxScore = maxScore,
            accuracyPercent = accuracy,
            topicBreakdowns = breakdowns
        )
        onComplete(attempt, selections)
    }

    LaunchedEffect(test.id) {
        while (remainingSeconds > 0L && !submitted) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds <= 0L && !submitted) {
            if (timerConfig.enableHapticAlerts) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (timerConfig.enableSoundAlerts) {
                playTimerWarningTone(TimerAlertSeverity.CRITICAL)
            }
            finishExam()
        }
    }

    LaunchedEffect(remainingSeconds, timerConfig) {
        if (!submitted && remainingSeconds > 0L) {
            val event = evaluateTimerWarning(
                remainingSeconds = remainingSeconds,
                totalSeconds = totalDurationSec,
                config = timerConfig,
                triggeredIds = triggeredWarningIds
            )
            if (event != null) {
                triggeredWarningIds = triggeredWarningIds + event.id
                activeWarning = event
                if (timerConfig.enableHapticAlerts) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                if (timerConfig.enableSoundAlerts) {
                    playTimerWarningTone(event.severity)
                }
            }
        }
    }

    LaunchedEffect(activeWarning?.id) {
        val current = activeWarning ?: return@LaunchedEffect
        if (current.severity != TimerAlertSeverity.CRITICAL) {
            delay(6_000L)
            if (activeWarning?.id == current.id) {
                activeWarning = null
            }
        }
    }

    val currentQ = questions.getOrNull(currentIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Timer & Submit Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = test.examTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Q ${currentIndex + 1} / ${questions.size} • ${selections.size} answered",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MockCountdownBadge(
                remainingSeconds = remainingSeconds,
                totalSeconds = totalDurationSec,
                isPaused = false,
                hasActiveWarning = activeWarning != null,
                onClick = { showTimerSettings = true }
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { finishExam() },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("submit_community_test_button")
            ) {
                Text("Submit")
            }
        }

        Spacer(Modifier.height(8.dp))
        MockTimerCountdownProgressBar(
            remainingSeconds = remainingSeconds,
            totalSeconds = totalDurationSec
        )
        MockTimerWarningBanner(
            event = activeWarning,
            onDismiss = { activeWarning = null }
        )

        Spacer(Modifier.height(10.dp))

        // Question Palette Strip
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            questions.indices.forEach { idx ->
                val isAnswered = selections.containsKey(idx)
                val isFlagged = markedReview.contains(idx)
                val isCurrent = idx == currentIndex
                Surface(
                    shape = CircleShape,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        isFlagged -> GoldStreak.copy(alpha = 0.25f)
                        isAnswered -> EmeraldSuccess.copy(alpha = 0.2f)
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = if (isCurrent) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { currentIndex = idx }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (currentQ != null) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        if (currentQ.topic.isNotBlank()) {
                            Text(
                                text = currentQ.topic,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = currentQ.questionText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                currentQ.options.forEachIndexed { optIdx, optText ->
                    val letter = ('A' + optIdx).toString()
                    val selected = selections[currentIndex] == optIdx
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (selected) {
                                    selections = selections - currentIndex
                                } else {
                                    selections = selections + (currentIndex to optIdx)
                                    if (timerConfig.enableSoundAlerts) {
                                        val isCorrect = optIdx == optionLetterToIndex(currentQ.correctAnswer, currentQ.options)
                                        if (isCorrect && timerConfig.enableAnswerSuccessSound) {
                                            MockSoundEffects.playCorrectAnswerChime()
                                        } else {
                                            MockSoundEffects.playOptionTap()
                                        }
                                    }
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = optText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Bottom Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = { if (currentIndex > 0) currentIndex-- },
                enabled = currentIndex > 0,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Prev")
            }
            FilledTonalButton(
                onClick = {
                    markedReview = if (currentIndex in markedReview) {
                        markedReview - currentIndex
                    } else {
                        markedReview + currentIndex
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Mark for review",
                    tint = if (currentIndex in markedReview) GoldStreak else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
            Button(
                onClick = {
                    if (currentIndex < questions.lastIndex) currentIndex++ else finishExam()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (currentIndex < questions.lastIndex) "Next" else "Finish")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp))
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Exit Test?") },
            text = { Text("Your current attempt will not be submitted to the leaderboard if you leave now.") },
            confirmButton = {
                Button(onClick = {
                    showExitConfirm = false
                    onCancel()
                }) { Text("Leave Test") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Continue") }
            }
        )
    }

    if (showTimerSettings) {
        MockTimerSettingsDialog(
            config = timerConfig,
            remainingSeconds = remainingSeconds,
            totalSeconds = totalDurationSec,
            isPaused = false,
            allowTimeControls = false,
            onUpdateConfig = { timerConfig = it },
            onDismiss = { showTimerSettings = false }
        )
    }
}

@Composable
private fun CommunityRunResultView(
    run: CompletedCommunityRun,
    soundEffectsEnabled: Boolean = true,
    onViewLeaderboard: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler { onDone() }
    val context = LocalContext.current
    val attempt = run.attempt
    val revealedTracker = remember(run) { mutableMapOf<Any, Boolean>() }
    val isHighScore = remember(attempt) {
        isHighScorePerformance(
            accuracyPercent = attempt.accuracyPercent,
            scoreObtained = attempt.scoreObtained,
            maxScore = attempt.maxScore
        )
    }
    var confettiTrigger by remember(run) { mutableIntStateOf(0) }
    var showExportDialog by remember { mutableStateOf(false) }

    var heroCountStarted by remember(run) { mutableStateOf(false) }
    LaunchedEffect(run) {
        delay(80L)
        heroCountStarted = true
        if (isHighScore && soundEffectsEnabled) {
            MockSoundEffects.playHighScoreFanfare()
        }
    }

    val animatedScore by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.scoreObtained.toFloat() else 0f,
        animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
        label = "community_score_count"
    )
    val animatedCorrect by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.correctCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "community_correct_count"
    )
    val animatedWrong by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.wrongCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "community_wrong_count"
    )
    val animatedSkipped by animateFloatAsState(
        targetValue = if (heroCountStarted) attempt.unattemptedCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "community_skipped_count"
    )

    val scoreRatio = if (attempt.maxScore > 0.0) {
        (attempt.scoreObtained / attempt.maxScore).toFloat().coerceIn(0f, 1f)
    } else 0f
    val accuracyColor = when {
        attempt.accuracyPercent >= 75.0 -> EmeraldSuccess
        attempt.accuracyPercent >= 45.0 -> GoldStreak
        else -> CrimsonUrgent
    }
    val topicOffset = 2
    val answersHeaderIndex = topicOffset + attempt.topicBreakdowns.size

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "community_result_hero") {
                StaggeredResultReveal(
                    revealKey = "community_result_hero",
                    staggerIndex = 0,
                    revealedTracker = revealedTracker
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            if (isHighScore) {
                                HighScoreCelebrationBanner(
                                    accuracyPercent = attempt.accuracyPercent,
                                    onReplayConfetti = { confettiTrigger++ },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Rank Submitted!",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldSuccess
                                    )
                                }
                                Text(
                                    text = "${formatScore(animatedScore.toDouble())} / ${formatScore(attempt.maxScore)}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Time: ${formatDuration(attempt.timeTakenSeconds)} / ${formatDuration(attempt.durationSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            AnimatedAccuracyRing(
                                accuracyPercent = attempt.accuracyPercent,
                                size = 84.dp,
                                strokeWidth = 7.dp,
                                accentColor = accuracyColor,
                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                                labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                animationKey = run
                            )
                        }

                        AnimatedResultProgressBar(
                            targetProgress = scoreRatio,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                            height = 8.dp,
                            delayMs = 140,
                            durationMs = 740,
                            animationKey = run
                        )

                        AnimatedOutcomeDistributionBar(
                            correctCount = attempt.correctCount,
                            wrongCount = attempt.wrongCount,
                            skippedCount = attempt.unattemptedCount,
                            height = 9.dp,
                            animationKey = run
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricBadge("Correct", "${animatedCorrect.roundToInt()}", EmeraldSuccess, Modifier.weight(1f))
                            MetricBadge("Wrong", "${animatedWrong.roundToInt()}", CrimsonUrgent, Modifier.weight(1f))
                            MetricBadge("Skipped", "${animatedSkipped.roundToInt()}", GoldStreak, Modifier.weight(1f))
                        }

                        FilledTonalButton(
                            onClick = { showExportDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_community_mock_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export Multi-Format PDF Report", fontWeight = FontWeight.SemiBold)
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onViewLeaderboard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Icon(Icons.Rounded.Leaderboard, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("View Live Ranks")
                            }
                            OutlinedButton(
                                onClick = onDone,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.8f)
                            ) {
                                Text("Done")
                            }
                        }
                    }
                }
            }
        }

        if (attempt.topicBreakdowns.isNotEmpty()) {
            item(key = "community_topic_header") {
                StaggeredResultReveal(
                    revealKey = "community_topic_header",
                    staggerIndex = 1,
                    revealedTracker = revealedTracker
                ) {
                    Text(
                        text = "Topic-Wise Performance Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            itemsIndexed(
                items = attempt.topicBreakdowns,
                key = { idx, item -> "community_topic_${idx}_${item.topic}" }
            ) { idx, item ->
                AnimatedTopicBreakdownCard(
                    item = item,
                    staggerIndex = topicOffset + idx,
                    revealKey = "community_topic_${idx}_${item.topic}",
                    revealedTracker = revealedTracker
                )
            }
        }

        item(key = "community_answers_header") {
            StaggeredResultReveal(
                revealKey = "community_answers_header",
                staggerIndex = answersHeaderIndex,
                revealedTracker = revealedTracker
            ) {
                Text(
                    text = "Answer Key & Explanations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        itemsIndexed(
            items = run.test.questions,
            key = { idx, _ -> "community_answer_$idx" }
        ) { idx, q ->
            val pickedIdx = run.selectedOptionIndices[idx]
            val correctIdx = optionLetterToIndex(q.correctAnswer, q.options)
            val isCorrect = pickedIdx == correctIdx

            StaggeredResultReveal(
                revealKey = "community_answer_$idx",
                staggerIndex = answersHeaderIndex + 1 + idx,
                revealedTracker = revealedTracker
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            pickedIdx == null -> MaterialTheme.colorScheme.outlineVariant
                            isCorrect -> EmeraldSuccess.copy(alpha = 0.6f)
                            else -> CrimsonUrgent.copy(alpha = 0.6f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Q${idx + 1}. ${q.questionText}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val pickedText = pickedIdx?.let { q.options.getOrNull(it) } ?: "Not attempted"
                        val correctText = q.options.getOrNull(correctIdx) ?: q.correctAnswer
                        Text(
                            text = "Your Answer: $pickedText",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pickedIdx == null) MaterialTheme.colorScheme.onSurfaceVariant else if (isCorrect) EmeraldSuccess else CrimsonUrgent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Correct Answer: $correctText",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.Bold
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
        }

        CelebratoryConfettiOverlay(
            enabled = isHighScore,
            triggerKey = run to confettiTrigger,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showExportDialog) {
        MockPdfExportDialog(
            attempt = attempt,
            questions = run.test.questions,
            selectedOptionIndices = run.selectedOptionIndices,
            onDismiss = { showExportDialog = false },
            onExportFeedback = { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun GeneratePublishTestDialog(
    defaultCategory: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (
        examCategory: String,
        examTitle: String,
        topics: String,
        questionCount: Int,
        durationMinutes: Int,
        positiveMark: Double,
        negativeMark: Double
    ) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(defaultCategory) }
    var title by remember { mutableStateOf("$defaultCategory Full Mock Series") }
    var topics by remember { mutableStateOf("") }
    var questionCount by remember { mutableIntStateOf(10) }
    var durationMinutes by remember { mutableIntStateOf(15) }
    var positiveMark by remember { mutableDoubleStateOf(2.0) }
    var negativeMark by remember { mutableDoubleStateOf(0.5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
        title = { Text("Generate & Publish Cloud Test") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Select Exam Category",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    CommunityExamCategories.PRESETS.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                if (title.endsWith("Full Mock Series")) {
                                    title = "$cat Full Mock Series"
                                }
                            },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Test Series Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topics,
                    onValueChange = { topics = it.take(200) },
                    label = { Text("Focus Topics") },
                    placeholder = { Text("e.g., Polity, Economy, Current Affairs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Questions & Duration",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(5 to 5, 10 to 15, 15 to 20, 20 to 30).forEach { (qs, mins) ->
                        FilterChip(
                            selected = questionCount == qs,
                            onClick = {
                                questionCount = qs
                                durationMinutes = mins
                            },
                            label = { Text("$qs Qs • ${mins}m") }
                        )
                    }
                }

                Text(
                    text = "Marking Scheme",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        Triple("+2 / -0.5", 2.0, 0.5),
                        Triple("+4 / -1", 4.0, 1.0),
                        Triple("+1 / -0.25", 1.0, 0.25),
                        Triple("+1 / 0", 1.0, 0.0)
                    ).forEach { (label, pos, neg) ->
                        FilterChip(
                            selected = positiveMark == pos && negativeMark == neg,
                            onClick = {
                                positiveMark = pos
                                negativeMark = neg
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && title.isNotBlank(),
                onClick = {
                    onGenerate(
                        selectedCategory,
                        title.trim(),
                        topics.trim(),
                        questionCount,
                        durationMinutes,
                        positiveMark,
                        negativeMark
                    )
                },
                modifier = Modifier.testTag("confirm_publish_community_test_button")
            ) {
                Text(if (isBusy) "Publishing..." else "Generate & Publish")
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun optionLetterToIndex(raw: String, options: List<String> = emptyList()): Int {
    val clean = raw.trim()
    val exactIdx = options.indexOfFirst { it.trim().equals(clean, ignoreCase = true) }
    if (exactIdx >= 0) return exactIdx
    val upper = clean.uppercase(Locale.US)
    return when {
        upper == "A" || upper.startsWith("A)") || upper.startsWith("A.") || upper == "OPTION A" || upper == "0" -> 0
        upper == "B" || upper.startsWith("B)") || upper.startsWith("B.") || upper == "OPTION B" || upper == "1" -> 1
        upper == "C" || upper.startsWith("C)") || upper.startsWith("C.") || upper == "OPTION C" || upper == "2" -> 2
        upper == "D" || upper.startsWith("D)") || upper.startsWith("D.") || upper == "OPTION D" || upper == "3" -> 3
        upper.startsWith("A") -> 0
        upper.startsWith("B") -> 1
        upper.startsWith("C") -> 2
        upper.startsWith("D") -> 3
        else -> 0
    }
}

private fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private fun formatScore(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.2f", value)
}

private fun formatMark(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}
