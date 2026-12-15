package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.audio.MockSoundEffects
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

enum class TimerAlertSeverity {
    INFO,
    WARNING,
    CRITICAL
}

data class TimerWarningEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val severity: TimerAlertSeverity,
    val remainingSeconds: Long
)

data class MockTimerConfig(
    val durationMinutes: Int = 10,
    val warningThresholdsSeconds: Set<Long> = setOf(300L, 60L, 30L),
    val warnAtHalfway: Boolean = true,
    val enableHapticAlerts: Boolean = true,
    val enableSoundAlerts: Boolean = true,
    val enableAnswerSuccessSound: Boolean = true,
    val autoSubmitOnTimeout: Boolean = true
) {
    val durationSeconds: Long get() = durationMinutes.coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES) * 60L

    fun activeAlertCountFor(totalSeconds: Long): Int {
        val thresholdMatches = warningThresholdsSeconds.count { it < totalSeconds }
        val halfwayMatch = if (warnAtHalfway && totalSeconds >= 120L) 1 else 0
        return thresholdMatches + halfwayMatch
    }

    companion object {
        const val MIN_TIMER_MINUTES = 1
        const val MAX_TIMER_MINUTES = 180

        val PRESET_MINUTES = listOf(5, 10, 15, 20, 30, 60)

        val WARNING_THRESHOLD_OPTIONS: List<Pair<Long, String>> = listOf(
            600L to "10m",
            300L to "5m",
            120L to "2m",
            60L to "1m",
            30L to "30s",
            10L to "10s"
        )
    }
}

fun formatCountdownClock(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun evaluateTimerWarning(
    remainingSeconds: Long,
    totalSeconds: Long,
    config: MockTimerConfig,
    triggeredIds: Set<String>
): TimerWarningEvent? {
    if (totalSeconds <= 0L) return null

    // Fixed threshold warnings (prioritize most urgent)
    val thresholdEvents = listOf(
        Triple(10L, "Final 10 Seconds!", "Lock in your answer right now before time runs out.") to TimerAlertSeverity.CRITICAL,
        Triple(30L, "30 Seconds Remaining!", "Wrap up your active question and verify selections.") to TimerAlertSeverity.CRITICAL,
        Triple(60L, "Final Minute Alert", "60 seconds left — review flagged or unattempted questions.") to TimerAlertSeverity.CRITICAL,
        Triple(120L, "2 Minutes Left", "Start finishing up your remaining questions.") to TimerAlertSeverity.WARNING,
        Triple(300L, "5 Minutes Remaining", "Good milestone to check questions marked for review.") to TimerAlertSeverity.WARNING,
        Triple(600L, "10 Minutes Remaining", "Maintain steady pacing through the final stretch.") to TimerAlertSeverity.INFO
    )

    for ((meta, severity) in thresholdEvents) {
        val (thresholdSec, title, subtitle) = meta
        val eventId = "threshold_$thresholdSec"
        if (
            thresholdSec in config.warningThresholdsSeconds &&
            totalSeconds > thresholdSec &&
            remainingSeconds == thresholdSec &&
            eventId !in triggeredIds
        ) {
            return TimerWarningEvent(
                id = eventId,
                title = title,
                subtitle = subtitle,
                severity = severity,
                remainingSeconds = remainingSeconds
            )
        }
    }

    // Halfway alert
    val halfwaySeconds = totalSeconds / 2L
    val halfwayId = "halfway_$halfwaySeconds"
    if (
        config.warnAtHalfway &&
        totalSeconds >= 120L &&
        remainingSeconds == halfwaySeconds &&
        halfwayId !in triggeredIds
    ) {
        return TimerWarningEvent(
            id = halfwayId,
            title = "Halfway Point Reached",
            subtitle = "50% of your ${formatCountdownClock(totalSeconds)} timer has elapsed.",
            severity = TimerAlertSeverity.INFO,
            remainingSeconds = remainingSeconds
        )
    }

    return null
}

fun playTimerWarningTone(severity: TimerAlertSeverity) {
    MockSoundEffects.playCountdownWarning(severity)
}

@Composable
fun MockTimerSetupSection(
    config: MockTimerConfig,
    onConfigChange: (MockTimerConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedAlerts by rememberSaveable { mutableStateOf(false) }
    var customInputText by remember(config.durationMinutes) { mutableStateOf(config.durationMinutes.toString()) }
    val activeAlertCount = remember(config) { config.activeAlertCountFor(config.durationSeconds) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Countdown Timer & Alerts",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${config.durationMinutes}m • $activeAlertCount alerts",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Preset duration chips
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                MockTimerConfig.PRESET_MINUTES.forEach { mins ->
                    FilterChip(
                        selected = config.durationMinutes == mins,
                        onClick = {
                            onConfigChange(config.copy(durationMinutes = mins))
                        },
                        label = { Text("${mins}m") },
                        modifier = Modifier.testTag("timer_preset_${mins}m")
                    )
                }
            }

            // Custom minutes stepper + direct numeric entry
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val next = (config.durationMinutes - 1).coerceAtLeast(MockTimerConfig.MIN_TIMER_MINUTES)
                        onConfigChange(config.copy(durationMinutes = next))
                    },
                    enabled = config.durationMinutes > MockTimerConfig.MIN_TIMER_MINUTES,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("timer_decrement_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease timer by 1 minute")
                }

                OutlinedTextField(
                    value = customInputText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        customInputText = digits
                        val parsed = digits.toIntOrNull()
                        if (parsed != null && parsed in MockTimerConfig.MIN_TIMER_MINUTES..MockTimerConfig.MAX_TIMER_MINUTES) {
                            onConfigChange(config.copy(durationMinutes = parsed))
                        }
                    },
                    label = { Text("Custom (1-180 min)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_timer_minutes_input")
                )

                FilledTonalIconButton(
                    onClick = {
                        val next = (config.durationMinutes + 1).coerceAtMost(MockTimerConfig.MAX_TIMER_MINUTES)
                        onConfigChange(config.copy(durationMinutes = next))
                    },
                    enabled = config.durationMinutes < MockTimerConfig.MAX_TIMER_MINUTES,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("timer_increment_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase timer by 1 minute")
                }
            }

            // Expandable warning alert customization toggle
            Surface(
                onClick = { expandedAlerts = !expandedAlerts },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("toggle_timer_alerts_config")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = GoldStreak,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Warning Alerts & Timeout Rules",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append(if (config.enableSoundAlerts) "Sound ON" else "Sound OFF")
                                    append(" • ")
                                    append(if (config.enableHapticAlerts) "Haptics ON" else "Haptics OFF")
                                    append(" • ")
                                    append(if (config.autoSubmitOnTimeout) "Auto-submit" else "Manual submit")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (expandedAlerts) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expandedAlerts) "Collapse warning alerts" else "Expand warning alerts",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = expandedAlerts,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Alert me when remaining time hits:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = config.warnAtHalfway,
                            onClick = { onConfigChange(config.copy(warnAtHalfway = !config.warnAtHalfway)) },
                            label = { Text("50% Mark") },
                            modifier = Modifier.testTag("timer_alert_halfway_chip")
                        )
                        MockTimerConfig.WARNING_THRESHOLD_OPTIONS.forEach { (sec, label) ->
                            val selected = sec in config.warningThresholdsSeconds
                            val applicable = sec < config.durationSeconds
                            FilterChip(
                                selected = selected,
                                enabled = applicable || selected,
                                onClick = {
                                    val updated = if (selected) {
                                        config.warningThresholdsSeconds - sec
                                    } else {
                                        config.warningThresholdsSeconds + sec
                                    }
                                    onConfigChange(config.copy(warningThresholdsSeconds = updated))
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("timer_alert_${sec}s_chip")
                            )
                        }
                    }

                    TimerToggleRow(
                        icon = if (config.enableSoundAlerts) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        title = "Audio Warning & Answer Chimes",
                        subtitle = "Play subtle tones for countdown warnings & successful answers",
                        checked = config.enableSoundAlerts,
                        onCheckedChange = {
                            onConfigChange(config.copy(enableSoundAlerts = it, enableAnswerSuccessSound = it))
                        },
                        tag = "timer_sound_toggle"
                    )

                    TimerToggleRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic Pulse Alerts",
                        subtitle = "Tactile pulse at each countdown warning milestone",
                        checked = config.enableHapticAlerts,
                        onCheckedChange = { onConfigChange(config.copy(enableHapticAlerts = it)) },
                        tag = "timer_haptic_toggle"
                    )

                    TimerToggleRow(
                        icon = Icons.Rounded.Timer,
                        title = "Auto-Submit at 00:00",
                        subtitle = "Automatically score & finish when timer reaches zero",
                        checked = config.autoSubmitOnTimeout,
                        onCheckedChange = { onConfigChange(config.copy(autoSubmitOnTimeout = it)) },
                        tag = "timer_autosubmit_toggle"
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
fun MockCountdownBadge(
    remainingSeconds: Long,
    totalSeconds: Long,
    isPaused: Boolean,
    hasActiveWarning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCritical = remainingSeconds <= 60L
    val isCaution = !isCritical && (hasActiveWarning || (totalSeconds > 120L && remainingSeconds <= (totalSeconds / 4L)))

    val infiniteTransition = rememberInfiniteTransition(label = "timer_critical_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isCritical && !isPaused && remainingSeconds > 0L) 1.06f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "timer_pulse_scale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isPaused -> GoldStreak.copy(alpha = 0.2f)
            isCritical -> CrimsonUrgent.copy(alpha = 0.16f)
            isCaution -> GoldStreak.copy(alpha = 0.18f)
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        label = "timer_badge_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isPaused -> GoldStreak
            isCritical -> CrimsonUrgent
            isCaution -> GoldStreak
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        label = "timer_badge_fg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f)),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .testTag("mock_timer_settings_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.Pause else Icons.Rounded.Timer,
                contentDescription = "Customize countdown timer and warning alerts",
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isPaused) "PAUSED" else formatCountdownClock(remainingSeconds),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.ExtraBold,
                color = contentColor
            )
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.78f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun MockTimerCountdownProgressBar(
    remainingSeconds: Long,
    totalSeconds: Long,
    modifier: Modifier = Modifier
) {
    val ratio = if (totalSeconds > 0L) {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "countdown_bar_progress"
    )
    val barColor by animateColorAsState(
        targetValue = when {
            remainingSeconds <= 60L -> CrimsonUrgent
            ratio <= 0.25f -> GoldStreak
            else -> MaterialTheme.colorScheme.primary
        },
        label = "countdown_bar_color"
    )

    LinearProgressIndicator(
        progress = { animatedRatio },
        strokeCap = StrokeCap.Round,
        color = barColor,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(999.dp))
    )
}

@Composable
fun MockTimerWarningBanner(
    event: TimerWarningEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = event != null,
        enter = slideInVertically { -it } + fadeIn(tween(240)),
        exit = slideOutVertically { -it } + fadeOut(tween(180)),
        modifier = modifier
    ) {
        val current = event ?: return@AnimatedVisibility
        val accent = when (current.severity) {
            TimerAlertSeverity.CRITICAL -> CrimsonUrgent
            TimerAlertSeverity.WARNING -> GoldStreak
            TimerAlertSeverity.INFO -> CyanSpark
        }
        val icon = when (current.severity) {
            TimerAlertSeverity.CRITICAL -> Icons.Rounded.WarningAmber
            TimerAlertSeverity.WARNING -> Icons.Rounded.NotificationsActive
            TimerAlertSeverity.INFO -> Icons.Rounded.Alarm
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("mock_timer_warning_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent
                    )
                    Text(
                        text = current.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("dismiss_timer_warning_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss timer warning",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MockTimerSettingsDialog(
    config: MockTimerConfig,
    remainingSeconds: Long,
    totalSeconds: Long,
    isPaused: Boolean,
    allowTimeControls: Boolean,
    onUpdateConfig: (MockTimerConfig) -> Unit,
    onTogglePause: () -> Unit = {},
    onAddExtraMinutes: (Int) -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Timer & Warning Alerts", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Live clock readout
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column {
                            Text(
                                text = "TIME REMAINING",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatCountdownClock(remainingSeconds),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (remainingSeconds <= 60L) CrimsonUrgent else MaterialTheme.colorScheme.primary
                            )
                        }
                        if (allowTimeControls) {
                            FilledTonalButton(
                                onClick = onTogglePause,
                                modifier = Modifier.testTag("dialog_pause_resume_timer_button")
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPaused) "Resume" else "Pause")
                            }
                        }
                    }
                }

                if (allowTimeControls) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { onAddExtraMinutes(1) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("add_1_min_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+1 min")
                        }
                        OutlinedButton(
                            onClick = { onAddExtraMinutes(5) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("add_5_min_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+5 min")
                        }
                    }
                } else {
                    Text(
                        text = "Leaderboard exam timing is locked for fair ranking. You can freely customize warning alerts below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Warning Alert Thresholds",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = config.warnAtHalfway,
                        onClick = { onUpdateConfig(config.copy(warnAtHalfway = !config.warnAtHalfway)) },
                        label = { Text("50%") }
                    )
                    MockTimerConfig.WARNING_THRESHOLD_OPTIONS.forEach { (sec, label) ->
                        val selected = sec in config.warningThresholdsSeconds
                        FilterChip(
                            selected = selected,
                            enabled = sec < totalSeconds || selected,
                            onClick = {
                                val updated = if (selected) {
                                    config.warningThresholdsSeconds - sec
                                } else {
                                    config.warningThresholdsSeconds + sec
                                }
                                onUpdateConfig(config.copy(warningThresholdsSeconds = updated))
                            },
                            label = { Text(label) }
                        )
                    }
                }

                TimerToggleRow(
                    icon = if (config.enableSoundAlerts) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    title = "Sound Effects",
                    subtitle = "Subtle audio cues for warnings & correct answers",
                    checked = config.enableSoundAlerts,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(enableSoundAlerts = it, enableAnswerSuccessSound = it))
                    },
                    tag = "dialog_timer_sound_toggle"
                )

                TimerToggleRow(
                    icon = Icons.Rounded.Vibration,
                    title = "Haptic Pulse",
                    subtitle = "Vibrate subtly on warning alerts",
                    checked = config.enableHapticAlerts,
                    onCheckedChange = { onUpdateConfig(config.copy(enableHapticAlerts = it)) },
                    tag = "dialog_timer_haptic_toggle"
                )

                if (allowTimeControls) {
                    TimerToggleRow(
                        icon = Icons.Rounded.Timer,
                        title = "Auto-Submit at 00:00",
                        subtitle = "Submit test automatically on timeout",
                        checked = config.autoSubmitOnTimeout,
                        onCheckedChange = { onUpdateConfig(config.copy(autoSubmitOnTimeout = it)) },
                        tag = "dialog_timer_autosubmit_toggle"
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun MockTimeUpDialog(
    answeredCount: Int,
    totalQuestions: Int,
    onSubmitNow: () -> Unit,
    onAddGraceMinutes: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = CrimsonUrgent,
                modifier = Modifier.size(32.dp)
            )
        },
        title = { Text("Time's Up!", fontWeight = FontWeight.ExtraBold) },
        text = {
            Text(
                "Your custom countdown reached 00:00.\nAnswered: $answeredCount / $totalQuestions questions.\nSubmit now to view your breakdown, or add 2 minutes of practice grace time."
            )
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                onClick = onSubmitNow,
                modifier = Modifier.testTag("time_up_submit_button")
            ) {
                Text("Submit & Score")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { onAddGraceMinutes(2) },
                modifier = Modifier.testTag("time_up_add_grace_button")
            ) {
                Text("+2 Min Grace")
            }
        }
    )
}
