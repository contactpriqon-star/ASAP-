package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.TopicPerformanceItem
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Staggered spring + fade entrance wrapper for timed mock test results cards.
 * Passing [revealedTracker] prevents flicker when scrolling back up in a LazyColumn.
 */
@Composable
fun StaggeredResultReveal(
    revealKey: Any,
    staggerIndex: Int,
    modifier: Modifier = Modifier,
    staggerStepMs: Int = 55,
    maxStaggerSteps: Int = 8,
    revealedTracker: MutableMap<Any, Boolean>? = null,
    content: @Composable () -> Unit
) {
    var visible by remember(revealKey) {
        mutableStateOf(revealedTracker?.get(revealKey) == true)
    }

    LaunchedEffect(revealKey) {
        if (!visible) {
            val cappedIndex = staggerIndex.coerceIn(0, maxStaggerSteps)
            if (cappedIndex > 0) {
                delay((cappedIndex * staggerStepMs).toLong())
            }
            visible = true
            revealedTracker?.put(revealKey, true)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        ) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { fullHeight -> (fullHeight / 6).coerceAtMost(48) }
        ) + scaleIn(
            initialScale = 0.96f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        ),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Animated circular accuracy ring with smooth sweep arc and synchronized count-up readout.
 */
@Composable
fun AnimatedAccuracyRing(
    accuracyPercent: Double,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 8.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
    labelColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    animationKey: Any = accuracyPercent
) {
    val targetFraction = (accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f)
    var started by remember(animationKey) { mutableStateOf(false) }

    LaunchedEffect(animationKey) {
        delay(100L)
        started = true
    }

    val animatedFraction by animateFloatAsState(
        targetValue = if (started) targetFraction else 0f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "accuracy_ring_fraction"
    )
    val animatedColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 360),
        label = "accuracy_ring_color"
    )
    val displayedPct = (animatedFraction * 100f).roundToInt()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.matchParentSize().padding(strokeWidth / 2)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            if (animatedFraction > 0.001f) {
                drawArc(
                    color = animatedColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedFraction,
                    useCenter = false,
                    style = stroke
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$displayedPct%",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = labelColor,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Accuracy",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * Smoothly animated linear progress bar that transitions from 0% to [targetProgress] on entrance.
 */
@Composable
fun AnimatedResultProgressBar(
    targetProgress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    delayMs: Int = 120,
    durationMs: Int = 680,
    animationKey: Any = targetProgress,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val clamped = targetProgress.coerceIn(0f, 1f)
    var started by remember(animationKey) { mutableStateOf(false) }

    LaunchedEffect(animationKey) {
        if (delayMs > 0) delay(delayMs.toLong())
        started = true
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (started) clamped else 0f,
        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        label = "result_progress_bar"
    )
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 320),
        label = "result_progress_color"
    )

    LinearProgressIndicator(
        progress = { animatedProgress },
        strokeCap = StrokeCap.Round,
        color = animatedColor,
        trackColor = trackColor,
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
    )
}

/**
 * Segmented outcome distribution bar (Correct / Wrong / Skipped) that smoothly expands on entrance.
 */
@Composable
fun AnimatedOutcomeDistributionBar(
    correctCount: Long,
    wrongCount: Long,
    skippedCount: Long,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    animationKey: Any = Triple(correctCount, wrongCount, skippedCount)
) {
    val total = (correctCount + wrongCount + skippedCount).coerceAtLeast(1L).toFloat()
    var started by remember(animationKey) { mutableStateOf(false) }

    LaunchedEffect(animationKey) {
        delay(160L)
        started = true
    }

    val revealScale by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "outcome_distribution_reveal"
    )

    val correctFraction = ((correctCount / total) * revealScale).coerceIn(0f, 1f)
    val wrongFraction = ((wrongCount / total) * revealScale).coerceIn(0f, 1f)
    val skippedFraction = ((skippedCount / total) * revealScale).coerceIn(0f, 1f)
    val remainingFraction = (1f - correctFraction - wrongFraction - skippedFraction).coerceAtLeast(0f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (correctFraction > 0.001f) {
            Box(
                modifier = Modifier
                    .weight(correctFraction)
                    .fillMaxHeight()
                    .background(EmeraldSuccess)
            )
        }
        if (wrongFraction > 0.001f) {
            Box(
                modifier = Modifier
                    .weight(wrongFraction)
                    .fillMaxHeight()
                    .background(CrimsonUrgent)
            )
        }
        if (skippedFraction > 0.001f) {
            Box(
                modifier = Modifier
                    .weight(skippedFraction)
                    .fillMaxHeight()
                    .background(GoldStreak)
            )
        }
        if (remainingFraction > 0.001f) {
            Spacer(modifier = Modifier.weight(remainingFraction))
        }
    }
}

/**
 * Topic-wise performance breakdown card with staggered entrance, synchronized animated
 * percentage pill, and smooth progress bar fill.
 */
@Composable
fun AnimatedTopicBreakdownCard(
    item: TopicPerformanceItem,
    staggerIndex: Int,
    revealKey: Any,
    revealedTracker: MutableMap<Any, Boolean>? = null,
    modifier: Modifier = Modifier
) {
    val pct = item.accuracyPercent.roundToInt().coerceIn(0, 100)
    val bandColor = when {
        pct >= 75 -> EmeraldSuccess
        pct >= 45 -> GoldStreak
        else -> CrimsonUrgent
    }
    val bandLabel = when {
        pct >= 75 -> "Strong"
        pct >= 45 -> "Moderate"
        else -> "Needs Focus"
    }

    var barStarted by remember(revealKey) {
        mutableStateOf(revealedTracker?.get("bar_$revealKey") == true)
    }

    LaunchedEffect(revealKey) {
        if (!barStarted) {
            val cappedDelay = (staggerIndex.coerceIn(0, 8) * 65L) + 140L
            delay(cappedDelay)
            barStarted = true
            revealedTracker?.put("bar_$revealKey", true)
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (barStarted) (item.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "topic_progress_$revealKey"
    )
    val displayedPct = (animatedProgress * 100f).roundToInt()

    StaggeredResultReveal(
        revealKey = revealKey,
        staggerIndex = staggerIndex,
        revealedTracker = revealedTracker,
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.topic,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = bandColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$bandLabel • $displayedPct%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = bandColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    strokeCap = StrokeCap.Round,
                    color = bandColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Correct: ${item.correctCount}  •  Wrong: ${item.wrongCount}  •  Skipped: ${item.skippedCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Returns true when a mock test score qualifies for a celebratory confetti burst
 * (75%+ accuracy or 75%+ of maximum possible score).
 */
fun isHighScorePerformance(accuracyPercent: Double, scoreObtained: Double, maxScore: Double): Boolean {
    val scoreRatio = if (maxScore > 0.0) (scoreObtained / maxScore) * 100.0 else 0.0
    return accuracyPercent >= 75.0 || scoreRatio >= 75.0
}

private enum class ConfettiShape { RIBBON, CIRCLE, STAR }

private data class ConfettiParticle(
    val startXFraction: Float,
    val startYFraction: Float,
    val velocityX: Float,
    val velocityY: Float,
    val gravity: Float,
    val sizeDp: Float,
    val colorIndex: Int,
    val shape: ConfettiShape,
    val spinSpeed: Float,
    val initialAngle: Float,
    val wobbleAmp: Float,
    val wobbleFreq: Float,
    val startDelayFraction: Float
)

/**
 * Non-blocking full-viewport celebratory confetti & spark particle overlay for high-scoring tests.
 * Re-triggers automatically whenever [triggerKey] changes and [enabled] is true.
 */
@Composable
fun CelebratoryConfettiOverlay(
    enabled: Boolean,
    triggerKey: Any,
    modifier: Modifier = Modifier,
    particleCount: Int = 78
) {
    if (!enabled) return

    val primaryColor = MaterialTheme.colorScheme.primary
    val palette = remember(primaryColor) {
        listOf(
            GoldStreak,
            EmeraldSuccess,
            CyanSpark,
            primaryColor,
            Color(0xFFF43F5E),
            Color(0xFF8B5CF6),
            Color(0xFFF59E0B)
        )
    }

    val particles = remember(triggerKey, particleCount) {
        val rng = Random(triggerKey.hashCode())
        List(particleCount) { idx ->
            val fromLeftCannon = idx % 3 == 0
            val fromRightCannon = idx % 3 == 1
            val startX = when {
                fromLeftCannon -> 0.08f + rng.nextFloat() * 0.14f
                fromRightCannon -> 0.78f + rng.nextFloat() * 0.14f
                else -> 0.15f + rng.nextFloat() * 0.70f
            }
            val startY = if (fromLeftCannon || fromRightCannon) {
                0.22f + rng.nextFloat() * 0.08f
            } else {
                -0.06f - rng.nextFloat() * 0.10f
            }
            val vx = when {
                fromLeftCannon -> 0.20f + rng.nextFloat() * 0.55f
                fromRightCannon -> -(0.20f + rng.nextFloat() * 0.55f)
                else -> (rng.nextFloat() - 0.5f) * 0.35f
            }
            val vy = if (fromLeftCannon || fromRightCannon) {
                -(0.52f + rng.nextFloat() * 0.45f)
            } else {
                0.08f + rng.nextFloat() * 0.28f
            }
            ConfettiParticle(
                startXFraction = startX,
                startYFraction = startY,
                velocityX = vx,
                velocityY = vy,
                gravity = 1.15f + rng.nextFloat() * 0.55f,
                sizeDp = 5.5f + rng.nextFloat() * 6.5f,
                colorIndex = idx % 7,
                shape = when (idx % 5) {
                    0 -> ConfettiShape.STAR
                    1 -> ConfettiShape.CIRCLE
                    else -> ConfettiShape.RIBBON
                },
                spinSpeed = (if (rng.nextBoolean()) 1f else -1f) * (240f + rng.nextFloat() * 420f),
                initialAngle = rng.nextFloat() * 360f,
                wobbleAmp = 10f + rng.nextFloat() * 24f,
                wobbleFreq = 3.5f + rng.nextFloat() * 5.0f,
                startDelayFraction = rng.nextFloat() * 0.14f
            )
        }
    }

    val progress = remember(triggerKey) { Animatable(0f) }

    LaunchedEffect(triggerKey, enabled) {
        if (enabled) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 3400, easing = LinearEasing)
            )
        }
    }

    val globalT = progress.value
    if (globalT <= 0f || globalT >= 0.999f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        particles.forEach { p ->
            val localT = ((globalT - p.startDelayFraction) / (1f - p.startDelayFraction)).coerceIn(0f, 1f)
            if (localT <= 0f) return@forEach

            val alpha = when {
                localT < 0.08f -> localT / 0.08f
                localT > 0.72f -> ((1f - localT) / 0.28f).coerceIn(0f, 1f)
                else -> 1f
            }
            if (alpha <= 0.01f) return@forEach

            val drag = 1f - 0.35f * localT
            val x = (p.startXFraction * w) +
                (p.velocityX * w * localT * drag) +
                (sin(localT * p.wobbleFreq * PI.toFloat()) * p.wobbleAmp)
            val y = (p.startYFraction * h) +
                (p.velocityY * h * localT) +
                (0.5f * p.gravity * h * localT * localT)

            if (y > h + 40f || x < -40f || x > w + 40f) return@forEach

            val particleSize = p.sizeDp.dp.toPx()
            val angle = p.initialAngle + p.spinSpeed * localT
            val flipScaleY = (0.35f + 0.65f * abs(cos(localT * 9f + p.initialAngle))).coerceIn(0.3f, 1f)
            val color = palette[p.colorIndex % palette.size].copy(alpha = alpha * 0.92f)

            withTransform({
                translate(left = x, top = y)
                rotate(degrees = angle, pivot = Offset.Zero)
                scale(scaleX = 1f, scaleY = flipScaleY, pivot = Offset.Zero)
            }) {
                when (p.shape) {
                    ConfettiShape.RIBBON -> {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(-particleSize * 0.65f, -particleSize * 0.32f),
                            size = Size(particleSize * 1.3f, particleSize * 0.64f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                    ConfettiShape.CIRCLE -> {
                        drawCircle(
                            color = color,
                            radius = particleSize * 0.42f,
                            center = Offset.Zero
                        )
                    }
                    ConfettiShape.STAR -> {
                        val r = particleSize * 0.7f
                        val inner = r * 0.36f
                        val starPath = Path().apply {
                            moveTo(0f, -r)
                            lineTo(inner, -inner)
                            lineTo(r, 0f)
                            lineTo(inner, inner)
                            lineTo(0f, r)
                            lineTo(-inner, inner)
                            lineTo(-r, 0f)
                            lineTo(-inner, -inner)
                            close()
                        }
                        drawPath(path = starPath, color = color)
                    }
                }
            }
        }
    }
}

/**
 * Celebratory banner pill displayed on high-scoring mock test scorecards; tapping replays confetti.
 */
@Composable
fun HighScoreCelebrationBanner(
    accuracyPercent: Double,
    onReplayConfetti: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tierTitle = when {
        accuracyPercent >= 90.0 -> "Outstanding Top-Tier Score!"
        accuracyPercent >= 80.0 -> "High Score Distinction!"
        else -> "Strong High-Score Finish!"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GoldStreak.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, GoldStreak.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onReplayConfetti() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = GoldStreak,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = tierTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldStreak,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Tap to celebrate again with confetti",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Replay celebration",
                tint = GoldStreak,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
