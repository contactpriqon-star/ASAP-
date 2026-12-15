package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnswerKeyAnalysis
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private data class WeakTopicTimelinePoint(
    val analysisId: String,
    val examTitle: String,
    val dateLabel: String,
    val totalWeakTopics: Int,
    val highSeverityCount: Int,
    val totalMistakes: Int,
    val accuracyPercent: Double,
    val topicMistakes: Map<String, Int>,
    val topicSeverities: Map<String, String>
)

private data class RecurringWeakTopicStat(
    val topic: String,
    val appearances: Int,
    val totalMistakes: Int,
    val highCount: Int,
    val mediumCount: Int,
    val lowCount: Int,
    val latestMistakes: Int,
    val firstMistakes: Int,
    val presentInLatest: Boolean
) {
    val isImproving: Boolean
        get() = !presentInLatest || latestMistakes < firstMistakes
}

private fun normalizeTopicKey(raw: String): String =
    raw.trim().replace(Regex("\\s+"), " ").ifBlank { "General" }

private fun buildTimelinePoints(analyses: List<AnswerKeyAnalysis>): List<WeakTopicTimelinePoint> {
    val sorted = analyses.sortedWith(
        compareBy<AnswerKeyAnalysis> {
            val epoch = it.examDateEpochMs
            if (epoch > 0L) epoch else (it.createdAt?.toDate()?.time ?: 0L)
        }
    )
    val sdf = SimpleDateFormat("dd MMM", Locale.US)
    return sorted.mapIndexed { idx, item ->
        val dateMs = when {
            item.examDateEpochMs > 0L -> item.examDateEpochMs
            item.createdAt != null -> item.createdAt.toDate().time
            else -> 0L
        }
        val dateLabel = if (dateMs > 0L) sdf.format(Date(dateMs)) else "Exam ${idx + 1}"
        val wrongByTopicLower = item.wrongQuestions
            .groupBy { normalizeTopicKey(it.topic).lowercase(Locale.US) }
            .mapValues { it.value.size }
        val mistakesByTopic = linkedMapOf<String, Int>()
        val severitiesByTopic = linkedMapOf<String, String>()
        item.weakTopics.forEach { wt ->
            val key = normalizeTopicKey(wt.topic)
            val sev = wt.severity.uppercase(Locale.US)
            val matchedWrongs = wrongByTopicLower[key.lowercase(Locale.US)] ?: 0
            val fallbackWeight = when (sev) {
                "HIGH" -> 3
                "MEDIUM" -> 2
                else -> 1
            }
            val errCount = if (matchedWrongs > 0) matchedWrongs else fallbackWeight
            mistakesByTopic[key] = (mistakesByTopic[key] ?: 0) + errCount
            severitiesByTopic[key] = sev
        }
        WeakTopicTimelinePoint(
            analysisId = item.id.ifBlank { "idx_$idx" },
            examTitle = item.examTitle.ifBlank { "Exam ${idx + 1}" },
            dateLabel = dateLabel,
            totalWeakTopics = item.weakTopics.size,
            highSeverityCount = item.weakTopics.count { it.severity.equals("HIGH", ignoreCase = true) },
            totalMistakes = mistakesByTopic.values.sum().coerceAtLeast(item.wrongCount.toInt()),
            accuracyPercent = item.accuracyPercent,
            topicMistakes = mistakesByTopic,
            topicSeverities = severitiesByTopic
        )
    }
}

private fun buildRecurringTopicStats(points: List<WeakTopicTimelinePoint>): List<RecurringWeakTopicStat> {
    if (points.isEmpty()) return emptyList()
    val allTopics = linkedSetOf<String>()
    points.forEach { pt -> allTopics.addAll(pt.topicMistakes.keys) }
    val latestPoint = points.last()

    return allTopics.map { topic ->
        var appearances = 0
        var totalMistakes = 0
        var highCount = 0
        var mediumCount = 0
        var lowCount = 0
        var firstMistakes = 0
        var foundFirst = false

        points.forEach { pt ->
            val count = pt.topicMistakes[topic] ?: 0
            if (count > 0) {
                appearances++
                totalMistakes += count
                if (!foundFirst) {
                    firstMistakes = count
                    foundFirst = true
                }
                when (pt.topicSeverities[topic]) {
                    "HIGH" -> highCount++
                    "MEDIUM" -> mediumCount++
                    else -> lowCount++
                }
            }
        }
        val latestMistakes = latestPoint.topicMistakes[topic] ?: 0
        RecurringWeakTopicStat(
            topic = topic,
            appearances = appearances,
            totalMistakes = totalMistakes,
            highCount = highCount,
            mediumCount = mediumCount,
            lowCount = lowCount,
            latestMistakes = latestMistakes,
            firstMistakes = firstMistakes,
            presentInLatest = latestMistakes > 0
        )
    }.sortedWith(
        compareByDescending<RecurringWeakTopicStat> { it.totalMistakes }
            .thenByDescending { it.highCount }
            .thenByDescending { it.appearances }
    )
}

@Composable
fun WeakTopicsProgressChartCard(
    analyses: List<AnswerKeyAnalysis>,
    modifier: Modifier = Modifier
) {
    val points = remember(analyses) { buildTimelinePoints(analyses) }
    val recurringStats = remember(points) { buildRecurringTopicStats(points) }
    val topTopics = remember(recurringStats) { recurringStats.take(6).map { it.topic } }

    var chartMode by remember { mutableIntStateOf(0) } // 0 = Trend Line, 1 = Topic Frequency Bars
    var selectedTopic by remember(topTopics) { mutableStateOf<String?>(null) }
    var selectedPointIndex by remember(points.size) {
        mutableIntStateOf((points.lastIndex).coerceAtLeast(0))
    }

    var animateChart by remember(analyses.size, chartMode, selectedTopic) { mutableStateOf(false) }
    LaunchedEffect(analyses.size, chartMode, selectedTopic) {
        delay(60L)
        animateChart = true
    }
    val drawProgress by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "weak_topics_chart_sweep"
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weak_topics_progress_chart_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Header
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
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Weak Topics Over Time",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (points.isEmpty()) {
                                "Visual trend from AI Answer Key analyses"
                            } else {
                                "${points.size} analyses • ${recurringStats.size} unique weak topics tracked"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Trend status pill when >= 2 exams exist
                if (points.size >= 2) {
                    val firstMetric = if (selectedTopic == null) {
                        points.first().totalMistakes
                    } else {
                        points.first().topicMistakes[selectedTopic] ?: 0
                    }
                    val lastMetric = if (selectedTopic == null) {
                        points.last().totalMistakes
                    } else {
                        points.last().topicMistakes[selectedTopic] ?: 0
                    }
                    val delta = lastMetric - firstMetric
                    val (badgeLabel, badgeColor, badgeIcon) = when {
                        delta < 0 -> Triple("${delta} errs", EmeraldSuccess, Icons.Rounded.TrendingDown)
                        delta > 0 -> Triple("+${delta} errs", CrimsonUrgent, Icons.Rounded.TrendingUp)
                        else -> Triple("Steady", GoldStreak, Icons.Rounded.TrendingFlat)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }
                }
            }

            if (points.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "No Answer Key History Yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Scan or paste your answer keys to automatically plot weak topic mistakes, severity spikes, and improvement trends over time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return@Column
            }

            // Chart Mode Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = chartMode == 0,
                    onClick = { chartMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("chart_mode_timeline_button")
                ) {
                    Text("Timeline Trend")
                }
                SegmentedButton(
                    selected = chartMode == 1,
                    onClick = { chartMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("chart_mode_frequency_button")
                ) {
                    Text("Topic Breakdown")
                }
            }

            AnimatedContent(
                targetState = chartMode,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "weak_topics_chart_mode"
            ) { mode ->
                if (mode == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Topic Filter Pills
                        if (topTopics.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(
                                    selected = selectedTopic == null,
                                    onClick = { selectedTopic = null },
                                    label = { Text("All Weak Topics") },
                                    modifier = Modifier.testTag("chart_topic_filter_all")
                                )
                                topTopics.forEach { topic ->
                                    FilterChip(
                                        selected = selectedTopic == topic,
                                        onClick = { selectedTopic = if (selectedTopic == topic) null else topic },
                                        label = { Text(topic, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }

                        // Interactive Canvas Area/Line Chart
                        val primaryValues = remember(points, selectedTopic) {
                            points.map { pt ->
                                if (selectedTopic == null) pt.totalMistakes.toFloat()
                                else (pt.topicMistakes[selectedTopic] ?: 0).toFloat()
                            }
                        }
                        val secondaryValues = remember(points, selectedTopic) {
                            if (selectedTopic == null) {
                                points.map { it.highSeverityCount.toFloat() }
                            } else {
                                emptyList()
                            }
                        }
                        val maxValue = remember(primaryValues, secondaryValues) {
                            max(
                                4f,
                                max(
                                    primaryValues.maxOrNull() ?: 4f,
                                    secondaryValues.maxOrNull() ?: 0f
                                )
                            )
                        }

                        val lineColor = if (selectedTopic == null) CrimsonUrgent else MaterialTheme.colorScheme.primary
                        val secondaryLineColor = GoldStreak
                        val gridColor = MaterialTheme.colorScheme.outlineVariant
                        val surfaceBg = MaterialTheme.colorScheme.surface
                        val safeSelectedIdx = selectedPointIndex.coerceIn(0, points.lastIndex)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // Legend row
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ChartLegendDot(
                                            color = lineColor,
                                            label = if (selectedTopic == null) "Weak Mistakes" else "$selectedTopic Errors"
                                        )
                                        if (selectedTopic == null) {
                                            ChartLegendDot(
                                                color = secondaryLineColor,
                                                label = "High-Severity Topics"
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Tap point",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Y-Axis Labels
                                    Column(
                                        verticalArrangement = Arrangement.SpaceBetween,
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier
                                            .height(176.dp)
                                            .width(26.dp)
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "${maxValue.roundToInt()}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${(maxValue / 2f).roundToInt()}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "0",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(Modifier.width(6.dp))

                                    Canvas(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(176.dp)
                                            .pointerInput(points.size) {
                                                detectTapGestures { tapOffset ->
                                                    if (points.isEmpty()) return@detectTapGestures
                                                    val padX = 16.dp.toPx()
                                                    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                                    var bestIdx = 0
                                                    var bestDist = Float.MAX_VALUE
                                                    points.indices.forEach { idx ->
                                                        val px = if (points.size == 1) size.width / 2f
                                                        else padX + (idx.toFloat() / (points.size - 1)) * usableW
                                                        val dist = abs(tapOffset.x - px)
                                                        if (dist < bestDist) {
                                                            bestDist = dist
                                                            bestIdx = idx
                                                        }
                                                    }
                                                    selectedPointIndex = bestIdx
                                                }
                                            }
                                            .testTag("weak_topics_timeline_canvas")
                                    ) {
                                        val padX = 16.dp.toPx()
                                        val padTop = 14.dp.toPx()
                                        val padBottom = 14.dp.toPx()
                                        val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                                        val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                                        // Horizontal dashed gridlines
                                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                                        for (step in 0..4) {
                                            val y = padTop + chartH * (step / 4f)
                                            drawLine(
                                                color = gridColor.copy(alpha = 0.55f),
                                                start = Offset(padX, y),
                                                end = Offset(size.width - padX, y),
                                                strokeWidth = 1.5f,
                                                pathEffect = if (step == 4) null else dashEffect
                                            )
                                        }

                                        fun coordsFor(values: List<Float>): List<Offset> =
                                            values.mapIndexed { idx, v ->
                                                val x = if (values.size == 1) size.width / 2f
                                                else padX + (idx.toFloat() / (values.size - 1)) * chartW
                                                val norm = (v / maxValue).coerceIn(0f, 1f) * drawProgress
                                                val y = padTop + chartH * (1f - norm)
                                                Offset(x, y)
                                            }

                                        val primaryPts = coordsFor(primaryValues)

                                        // Selected vertical guideline
                                        val activePt = primaryPts.getOrNull(safeSelectedIdx)
                                        if (activePt != null) {
                                            drawLine(
                                                color = lineColor.copy(alpha = 0.35f),
                                                start = Offset(activePt.x, padTop),
                                                end = Offset(activePt.x, padTop + chartH),
                                                strokeWidth = 2.5f,
                                                pathEffect = dashEffect
                                            )
                                        }

                                        // Smooth spline path + gradient fill for primary series
                                        if (primaryPts.size >= 2) {
                                            val linePath = buildSmoothCurvePath(primaryPts)
                                            val areaPath = Path().apply {
                                                addPath(linePath)
                                                lineTo(primaryPts.last().x, padTop + chartH)
                                                lineTo(primaryPts.first().x, padTop + chartH)
                                                close()
                                            }
                                            drawPath(
                                                path = areaPath,
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        lineColor.copy(alpha = 0.28f),
                                                        lineColor.copy(alpha = 0.02f)
                                                    ),
                                                    startY = padTop,
                                                    endY = padTop + chartH
                                                )
                                            )
                                            drawPath(
                                                path = linePath,
                                                color = lineColor,
                                                style = Stroke(
                                                    width = 6f,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        } else if (primaryPts.size == 1) {
                                            // Single exam bar column so 1-exam chart looks crisp & clear
                                            val pt = primaryPts.first()
                                            val barW = 36.dp.toPx()
                                            val barH = (padTop + chartH - pt.y).coerceAtLeast(6.dp.toPx())
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(lineColor, lineColor.copy(alpha = 0.45f)),
                                                    startY = pt.y,
                                                    endY = padTop + chartH
                                                ),
                                                topLeft = Offset(pt.x - barW / 2f, pt.y),
                                                size = Size(barW, barH),
                                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                            )
                                        }

                                        // Secondary series (High-Severity weak topics count)
                                        if (secondaryValues.size >= 2) {
                                            val secondaryPts = coordsFor(secondaryValues)
                                            val secPath = buildSmoothCurvePath(secondaryPts)
                                            drawPath(
                                                path = secPath,
                                                color = secondaryLineColor,
                                                style = Stroke(
                                                    width = 4.5f,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round,
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                                                )
                                            )
                                            secondaryPts.forEach { pt ->
                                                drawCircle(color = secondaryLineColor, radius = 6.5f, center = pt)
                                                drawCircle(color = surfaceBg, radius = 3f, center = pt)
                                            }
                                        }

                                        // Primary interactive nodes
                                        primaryPts.forEachIndexed { idx, pt ->
                                            val isSelected = idx == safeSelectedIdx
                                            if (isSelected) {
                                                drawCircle(
                                                    color = lineColor.copy(alpha = 0.22f),
                                                    radius = 18f,
                                                    center = pt
                                                )
                                            }
                                            drawCircle(
                                                color = lineColor,
                                                radius = if (isSelected) 10.5f else 8f,
                                                center = pt
                                            )
                                            drawCircle(
                                                color = surfaceBg,
                                                radius = if (isSelected) 4.8f else 3.5f,
                                                center = pt
                                            )
                                        }
                                    }
                                }

                                // X-Axis Date Labels
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 32.dp, end = 6.dp)
                                ) {
                                    if (points.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = points.first().dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.weight(1f))
                                    } else {
                                        val indicesToShow = if (points.size <= 4) {
                                            points.indices.toList()
                                        } else {
                                            listOf(0, points.size / 2, points.lastIndex).distinct()
                                        }
                                        indicesToShow.forEach { idx ->
                                            Text(
                                                text = points[idx].dateLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (idx == safeSelectedIdx) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                fontWeight = if (idx == safeSelectedIdx) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Tapped Exam Detail Tooltip Card
                        val selectedPoint = points.getOrNull(safeSelectedIdx)
                        if (selectedPoint != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("weak_topics_chart_tooltip")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = selectedPoint.examTitle,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${selectedPoint.dateLabel} • ${String.format(Locale.US, "%.1f%%", selectedPoint.accuracyPercent)} accuracy",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val highlightValue = if (selectedTopic == null) {
                                            "${selectedPoint.totalMistakes} mistakes"
                                        } else {
                                            "${selectedPoint.topicMistakes[selectedTopic] ?: 0} in $selectedTopic"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = lineColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = highlightValue,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = lineColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    if (selectedPoint.topicMistakes.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            selectedPoint.topicMistakes.entries.take(5).forEach { (topic, count) ->
                                                val sevColor = severityColor(selectedPoint.topicSeverities[topic] ?: "MEDIUM")
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = sevColor.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "$topic ($count)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = sevColor,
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
                    }
                } else {
                    // MODE 1: Stacked Severity Bar Breakdown on Canvas
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChartLegendDot(CrimsonUrgent, "High")
                            ChartLegendDot(GoldStreak, "Medium")
                            ChartLegendDot(CyanSpark, "Low")
                        }

                        val maxTotal = (recurringStats.maxOfOrNull { it.totalMistakes } ?: 1).coerceAtLeast(1)
                        val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

                        recurringStats.take(7).forEach { stat ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stat.topic,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    val statusText = when {
                                        points.size >= 2 && !stat.presentInLatest -> "Cleared"
                                        points.size >= 2 && stat.latestMistakes < stat.firstMistakes -> "Improving"
                                        stat.highCount > 0 -> "Priority"
                                        else -> "${stat.appearances}x"
                                    }
                                    val statusColor = when (statusText) {
                                        "Cleared", "Improving" -> EmeraldSuccess
                                        "Priority" -> CrimsonUrgent
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Text(
                                        text = "$statusText • ${stat.totalMistakes} errs",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // Stacked horizontal Canvas bar segmented by High / Medium / Low severity
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                ) {
                                    drawRoundRect(
                                        color = trackColor,
                                        size = size,
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                                    )
                                    val totalBarWidth = size.width * (stat.totalMistakes.toFloat() / maxTotal.toFloat()).coerceIn(0.08f, 1f) * drawProgress
                                    val sevTotal = (stat.highCount + stat.mediumCount + stat.lowCount).coerceAtLeast(1).toFloat()
                                    val highW = totalBarWidth * (stat.highCount / sevTotal)
                                    val medW = totalBarWidth * (stat.mediumCount / sevTotal)
                                    val lowW = (totalBarWidth - highW - medW).coerceAtLeast(0f)

                                    var cursorX = 0f
                                    if (highW > 0f) {
                                        drawRect(
                                            color = CrimsonUrgent,
                                            topLeft = Offset(cursorX, 0f),
                                            size = Size(highW, size.height)
                                        )
                                        cursorX += highW
                                    }
                                    if (medW > 0f) {
                                        drawRect(
                                            color = GoldStreak,
                                            topLeft = Offset(cursorX, 0f),
                                            size = Size(medW, size.height)
                                        )
                                        cursorX += medW
                                    }
                                    if (lowW > 0f) {
                                        drawRect(
                                            color = CyanSpark,
                                            topLeft = Offset(cursorX, 0f),
                                            size = Size(lowW, size.height)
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

private fun buildSmoothCurvePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.lastIndex) {
        val current = points[i]
        val next = points[i + 1]
        val midX = (current.x + next.x) / 2f
        path.cubicTo(
            midX, current.y,
            midX, next.y,
            next.x, next.y
        )
    }
    return path
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
