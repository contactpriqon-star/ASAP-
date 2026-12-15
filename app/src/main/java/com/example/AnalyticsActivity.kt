package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AnswerKeyAnalysis
import com.example.data.AsapDataRepository
import com.example.data.AsapRepository
import com.example.data.ExamApplication
import com.example.data.GuestLocalRepository
import com.example.data.MockTestAttempt
import com.example.data.PreferencesRepository
import com.example.data.SyllabusChapter
import com.example.export.PdfAndReportExporter
import com.example.ui.components.AnimatedResultProgressBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricBadge
import com.example.ui.components.WeakTopicsProgressChartCard
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.AsapTheme
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class AnalyticsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(applicationContext)
        val firebaseUser = Firebase.auth.currentUser
        val isGuest = firebaseUser == null
        val userId = firebaseUser?.uid ?: GuestLocalRepository.GUEST_USER_ID
        val repository: AsapDataRepository = if (isGuest) {
            GuestLocalRepository(applicationContext)
        } else {
            AsapRepository(applicationContext)
        }

        setContent {
            val themeMode by prefsRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val colorTheme by prefsRepo.colorThemeFlow.collectAsStateWithLifecycle(initialValue = AppColorTheme.COBALT)
            val applications by remember(repository, userId) {
                repository.observeApplications(userId).catch { emit(emptyList()) }
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            val analyses by remember(repository, userId) {
                repository.observeAnalyses(userId).catch { emit(emptyList()) }
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            val syllabusChapters by remember(repository, userId) {
                repository.observeSyllabusChapters(userId).catch { emit(emptyList()) }
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            val mockAttempts by remember(repository, userId) {
                repository.observeMockAttempts(userId).catch { emit(emptyList()) }
            }.collectAsStateWithLifecycle(initialValue = emptyList())

            AsapTheme(themeMode = themeMode, colorTheme = colorTheme) {
                AnalyticsActivityContent(
                    isGuestMode = isGuest,
                    applications = applications,
                    analyses = analyses,
                    syllabusChapters = syllabusChapters,
                    mockAttempts = mockAttempts,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, AnalyticsActivity::class.java)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnalyticsActivityContent(
    isGuestMode: Boolean,
    applications: List<ExamApplication>,
    analyses: List<AnswerKeyAnalysis>,
    syllabusChapters: List<SyllabusChapter>,
    mockAttempts: List<MockTestAttempt>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentIdx by remember(analyses.size) { mutableIntStateOf(0) }
    var previousIdx by remember(analyses.size) { mutableIntStateOf(if (analyses.size > 1) 1 else 0) }

    val totalChapters = syllabusChapters.size
    val doneChapters = syllabusChapters.count { it.statusEnum.isDone }
    val syllabusPct = if (totalChapters > 0) ((doneChapters * 100.0) / totalChapters).roundToInt() else 0
    val avgMockAcc = if (mockAttempts.isNotEmpty()) {
        mockAttempts.map { it.accuracyPercent }.average().roundToInt()
    } else 0
    val avgAnalysisAcc = if (analyses.isNotEmpty()) {
        analyses.map { it.accuracyPercent }.average().roundToInt()
    } else 0

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("analytics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Settings"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Exam Analytics",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isGuestMode) "Room Local Database" else "Firestore Cloud Analytics",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
            ) {
                // 1. Cross-App Summary KPI Grid
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Analytics,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Prep & Exam Overview",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MetricBadge(
                                    label = "Saved Forms",
                                    value = "${applications.size}",
                                    accent = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBadge(
                                    label = "Syllabus",
                                    value = "$syllabusPct%",
                                    accent = EmeraldSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MetricBadge(
                                    label = "AI Key Avg",
                                    value = if (analyses.isEmpty()) "—" else "$avgAnalysisAcc%",
                                    accent = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBadge(
                                    label = "Mock Avg",
                                    value = if (mockAttempts.isEmpty()) "—" else "$avgMockAcc%",
                                    accent = GoldStreak,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2. Score & Accuracy Trend Chart
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.TrendingUp, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Exam Performance Trend",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (analyses.isNotEmpty()) {
                                    FilledTonalButton(
                                        onClick = {
                                            val cur = analyses.getOrNull(currentIdx) ?: analyses.first()
                                            val prev = if (analyses.size > 1) analyses.getOrNull(previousIdx) else null
                                            val file = PdfAndReportExporter.generateComparisonPdf(context, cur, prev, analyses)
                                            PdfAndReportExporter.openPdfFile(context, file)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Opened Comparison Analytics PDF")
                                            }
                                        },
                                        modifier = Modifier.testTag("export_comparison_pdf_button")
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF")
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            if (analyses.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Rounded.CompareArrows,
                                    title = "No analyzed exams to compare yet",
                                    subtitle = "Run at least 1 Answer Key Analysis in the AI Key tab to unlock score trend graphs and head-to-head comparison with past exams."
                                )
                            } else {
                                val chronological = analyses.reversed()
                                val primaryColor = MaterialTheme.colorScheme.primary
                                val secondaryColor = EmeraldSuccess
                                val gridColor = MaterialTheme.colorScheme.outlineVariant

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .padding(horizontal = 8.dp, vertical = 12.dp)
                                ) {
                                    for (i in 0..4) {
                                        val y = size.height * (i / 4f)
                                        drawLine(
                                            color = gridColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.5f
                                        )
                                    }

                                    val points = chronological.mapIndexed { idx, item ->
                                        val x = if (chronological.size == 1) size.width / 2f
                                        else (idx.toFloat() / (chronological.size - 1)) * size.width
                                        val pct = (item.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f)
                                        val y = size.height - (pct * size.height)
                                        Offset(x, y)
                                    }

                                    if (points.size > 1) {
                                        val path = Path().apply {
                                            moveTo(points.first().x, points.first().y)
                                            points.drop(1).forEach { lineTo(it.x, it.y) }
                                        }
                                        drawPath(
                                            path = path,
                                            color = primaryColor,
                                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                                        )
                                    }

                                    points.forEach { pt ->
                                        drawCircle(color = secondaryColor, radius = 9f, center = pt)
                                        drawCircle(color = Color.White, radius = 4f, center = pt)
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = chronological.first().examTitle.take(18),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Accuracy % (${chronological.size} exams)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = chronological.last().examTitle.take(18),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 2B. Weak Topics Progress Chart over Time (Canvas)
                item {
                    WeakTopicsProgressChartCard(analyses = analyses)
                }

                // 3. Head-to-Head Comparison with Last Exams
                if (analyses.size >= 2) {
                    item {
                        val safeCurrent = currentIdx.coerceIn(0, analyses.lastIndex)
                        val safePrevious = previousIdx.coerceIn(0, analyses.lastIndex)
                        val cur = analyses[safeCurrent]
                        val prev = analyses[safePrevious]
                        val scoreDelta = cur.scoreObtained - prev.scoreObtained
                        val accDelta = cur.accuracyPercent - prev.accuracyPercent
                        val wrongDelta = cur.wrongCount - prev.wrongCount

                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CompareArrows, null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Compare with Last Exam",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text("Select Current Exam", style = MaterialTheme.typography.labelSmall)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    analyses.forEachIndexed { idx, item ->
                                        FilterChip(
                                            selected = safeCurrent == idx,
                                            onClick = { currentIdx = idx },
                                            label = { Text(item.examTitle.take(18)) }
                                        )
                                    }
                                }

                                Text("Compare Against Previous Exam", style = MaterialTheme.typography.labelSmall)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    analyses.forEachIndexed { idx, item ->
                                        FilterChip(
                                            selected = safePrevious == idx,
                                            onClick = { previousIdx = idx },
                                            label = { Text(item.examTitle.take(18)) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    MetricBadge(
                                        label = "Score Δ",
                                        value = String.format(Locale.US, "%+.1f", scoreDelta),
                                        accent = if (scoreDelta >= 0) EmeraldSuccess else CrimsonUrgent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricBadge(
                                        label = "Accuracy Δ",
                                        value = String.format(Locale.US, "%+.1f%%", accDelta),
                                        accent = if (accDelta >= 0) EmeraldSuccess else CrimsonUrgent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricBadge(
                                        label = "Wrong Qs Δ",
                                        value = "${if (wrongDelta > 0) "+" else ""}$wrongDelta",
                                        accent = if (wrongDelta <= 0) EmeraldSuccess else CrimsonUrgent,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Mock Test Performance Breakdown Summary
                if (mockAttempts.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Timer, null, tint = GoldStreak)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Recent Timed Mock Scores",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                mockAttempts.take(5).forEachIndexed { idx, attempt ->
                                    val acc = attempt.accuracyPercent.roundToInt()
                                    val color = when {
                                        acc >= 75 -> EmeraldSuccess
                                        acc >= 45 -> GoldStreak
                                        else -> CrimsonUrgent
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = attempt.examTitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.1f/%.1f (%d%%)", attempt.scoreObtained, attempt.maxScore, acc),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = color,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        AnimatedResultProgressBar(
                                            targetProgress = (attempt.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f),
                                            color = color,
                                            height = 6.dp,
                                            delayMs = 90 + (idx * 75),
                                            durationMs = 650,
                                            animationKey = attempt.id.ifBlank { "${attempt.examTitle}_$idx" }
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
}
