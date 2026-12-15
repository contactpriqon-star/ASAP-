package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ApplicationStatus
import com.example.security.CredentialVaultCrypto
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

fun formatShortDate(epochMs: Long): String =
    if (epochMs > 0L) SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMs)) else "Not set"

fun daysUntilLabel(epochMs: Long): Pair<String, Boolean> {
    if (epochMs <= 0L) return "No date" to false
    val diffMs = epochMs - System.currentTimeMillis()
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        days < 0 -> "Passed" to false
        days == 0L -> "Today!" to true
        days == 1L -> "Tomorrow!" to true
        days <= 7L -> "${days}d left" to true
        else -> "${days}d left" to false
    }
}

fun copyToClipboard(context: Context, label: String, text: String, isSensitive: Boolean = false) {
    CredentialVaultCrypto.copyToClipboardSafe(context, label, text, isSensitive)
}

@Composable
fun StatusPill(
    status: ApplicationStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        ApplicationStatus.DRAFT -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ApplicationStatus.APPLIED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ApplicationStatus.ADMIT_CARD_OUT -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        ApplicationStatus.EXAM_COMPLETED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ApplicationStatus.ANSWER_KEY_OUT -> Color(0xFFCFFAFE) to Color(0xFF155E75)
        ApplicationStatus.RESULT_DECLARED -> Color(0xFFD1FAE5) to Color(0xFF065F46)
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ApplicationPipelineStepper(
    currentStatus: ApplicationStatus,
    onSelectStatus: (ApplicationStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ApplicationStatus.entries.forEach { step ->
            val reached = step.stepIndex <= currentStatus.stepIndex
            val isCurrent = step == currentStatus
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectStatus(step) }
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (isCurrent) 24.dp else 20.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                reached -> EmeraldSuccess
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                        .border(
                            width = if (isCurrent) 2.dp else 0.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = CircleShape
                        )
                ) {
                    if (reached) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = step.label,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (step) {
                        ApplicationStatus.DRAFT -> "Draft"
                        ApplicationStatus.APPLIED -> "Applied"
                        ApplicationStatus.ADMIT_CARD_OUT -> "Admit"
                        ApplicationStatus.EXAM_COMPLETED -> "Exam"
                        ApplicationStatus.ANSWER_KEY_OUT -> "Key"
                        ApplicationStatus.RESULT_DECLARED -> "Result"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
fun CredentialVaultRow(
    label: String,
    value: String,
    sensitive: Boolean,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = if (sensitive) "vault_password" else "vault_app_id"
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isEncrypted = remember(value) { sensitive && CredentialVaultCrypto.isEncrypted(value) }
    val resolvedValue = remember(value, sensitive) {
        if (sensitive) CredentialVaultCrypto.decryptSecret(value) else value
    }
    var revealed by remember(value) { mutableStateOf(!sensitive) }
    var justCopied by remember(value) { mutableStateOf(false) }

    LaunchedEffect(revealed, sensitive) {
        if (sensitive && revealed) {
            delay(20_000L)
            revealed = false
        }
    }
    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(2_000L)
            justCopied = false
        }
    }

    val displayValue = when {
        resolvedValue.isBlank() -> "Not saved"
        revealed -> resolvedValue
        else -> "•".repeat(resolvedValue.length.coerceIn(6, 12))
    }

    val copyPillContainer by animateColorAsState(
        targetValue = if (justCopied) EmeraldSuccess.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer,
        label = "vault_copy_pill_bg"
    )
    val copyPillContent by animateColorAsState(
        targetValue = if (justCopied) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
        label = "vault_copy_pill_fg"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (justCopied) EmeraldSuccess.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isEncrypted) {
                        Text(
                            text = "AES-256",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (sensitive && revealed && resolvedValue.isNotBlank()) {
                        Text(
                            text = "• auto-hides",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldStreak,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = if (resolvedValue.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (sensitive && resolvedValue.isNotBlank()) {
                IconButton(
                    onClick = { revealed = !revealed },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("toggle_${testTagPrefix}_visibility_button")
                ) {
                    Icon(
                        imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (revealed) "Hide $label" else "Reveal $label",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (resolvedValue.isNotBlank()) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        copyToClipboard(context, label, resolvedValue, isSensitive = sensitive)
                        justCopied = true
                        onCopied(if (sensitive) "$label copied (hidden in clipboard)" else "$label copied")
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = copyPillContainer,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("copy_${testTagPrefix}_button")
                ) {
                    AnimatedContent(
                        targetState = justCopied,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "vault_copy_button_content"
                    ) { copied ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = if (copied) "$label copied" else "Copy $label",
                                tint = copyPillContent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (copied) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = copyPillContent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
fun MetricBadge(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SyncStatusBadge(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isOnline) EmeraldSuccess.copy(alpha = 0.14f) else GoldStreak.copy(alpha = 0.18f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) EmeraldSuccess else GoldStreak)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isOnline) "Cloud Synced" else "Offline Cache",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOnline) EmeraldSuccess else GoldStreak,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

fun severityColor(severity: String): Color = when (severity.uppercase()) {
    "HIGH" -> CrimsonUrgent
    "MEDIUM" -> GoldStreak
    else -> CyanSpark
}
