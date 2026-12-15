package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CachedQuizAttemptUi
import com.example.data.DailyQuizQuestion
import com.example.data.DailyQuizStats
import com.example.export.DailyQuizPdfExporter
import com.example.export.DailyQuizPdfFormat
import com.example.export.PdfAndReportExporter
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Prominent visual sync status indicator chip on the Daily Practice Quiz screen.
 * Shows live Firestore upload queue count for pending offline items with a subtle pulsing badge.
 */
@Composable
fun DailyQuizSyncStatusChip(
    pendingSyncCount: Int,
    isSyncing: Boolean,
    isOnline: Boolean,
    isGuestMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "sync_chip_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sync_chip_pulse_alpha"
    )

    val accentColor = when {
        isSyncing -> CyanSpark
        pendingSyncCount > 0 && !isGuestMode -> GoldStreak
        !isOnline -> GoldStreak
        else -> EmeraldSuccess
    }
    val statusIcon = when {
        isSyncing -> Icons.Rounded.Sync
        pendingSyncCount > 0 && !isGuestMode -> Icons.Rounded.CloudUpload
        !isOnline -> Icons.Rounded.CloudOff
        else -> Icons.Rounded.CloudDone
    }
    val statusText = when {
        isSyncing -> "Uploading $pendingSyncCount…"
        isGuestMode && pendingSyncCount > 0 -> "$pendingSyncCount Local"
        pendingSyncCount > 0 && !isOnline -> "$pendingSyncCount Pending • Offline"
        pendingSyncCount > 0 -> "$pendingSyncCount Pending Sync"
        !isOnline -> "Offline Cache"
        else -> "Cloud Synced"
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(
            width = if (pendingSyncCount > 0 || isSyncing) 1.5.dp else 1.dp,
            color = accentColor.copy(alpha = if (pendingSyncCount > 0 || isSyncing) 0.65f else 0.35f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .testTag("daily_quiz_sync_status_chip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(if (pendingSyncCount > 0) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Icon(
                    imageVector = statusIcon,
                    contentDescription = statusText,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (pendingSyncCount > 0 && !isSyncing) {
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                    modifier = Modifier.size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (pendingSyncCount > 99) "99" else "$pendingSyncCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive dialog showing the exact offline items waiting in Room SQLite to upload to Firestore,
 * with one-tap Upload Now and Export Offline PDF actions.
 */
@Composable
fun DailyQuizSyncQueueDialog(
    pendingAttempts: List<CachedQuizAttemptUi>,
    totalCachedAttempts: Int,
    lastSyncedEpochMs: Long,
    isOnline: Boolean,
    isGuestMode: Boolean,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onExportPdf: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = when {
                    pendingAttempts.isNotEmpty() -> Icons.Rounded.CloudUpload
                    !isOnline -> Icons.Rounded.CloudOff
                    else -> Icons.Rounded.CloudDone
                },
                contentDescription = null,
                tint = if (pendingAttempts.isNotEmpty()) GoldStreak else EmeraldSuccess
            )
        },
        title = {
            Text(
                text = if (pendingAttempts.isNotEmpty()) {
                    "${pendingAttempts.size} Pending Firestore Upload(s)"
                } else {
                    "Firestore Sync Status"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                val statusSummary = when {
                    isGuestMode -> "Guest Mode stores all $totalCachedAttempts attempt(s) in Room SQLite locally. Sign in with Google to upload them to Cloud Firestore."
                    !isOnline && pendingAttempts.isNotEmpty() -> "You are currently offline. ${pendingAttempts.size} attempt(s) are safely cached in Room and will automatically upload to Firestore when reconnected."
                    pendingAttempts.isNotEmpty() -> "${pendingAttempts.size} offline attempt(s) are queued in Room SQLite and ready to upload to Cloud Firestore."
                    else -> "All $totalCachedAttempts cached daily quiz attempt(s) are up to date in Cloud Firestore."
                }
                Text(
                    text = statusSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (lastSyncedEpochMs > 0L) {
                    val timeStr = remember(lastSyncedEpochMs) {
                        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(lastSyncedEpochMs))
                    }
                    Text(
                        text = "Last Cloud Sync: $timeStr",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = EmeraldSuccess,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (pendingAttempts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pendingAttempts.take(8).forEach { item ->
                            val outcomeColor = if (item.answeredCorrectly) EmeraldSuccess else CrimsonUrgent
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.topic.ifBlank { "General" },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.dateKey} • ${item.questionId}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = outcomeColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (item.answeredCorrectly) "Correct" else "Wrong",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = outcomeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (pendingAttempts.size > 8) {
                            Text(
                                text = "+ ${pendingAttempts.size - 8} more queued offline item(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldSuccess.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Zero pending offline uploads",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldSuccess
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExportPdf()
                    },
                    modifier = Modifier.testTag("sync_dialog_export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export PDF")
                }
                if (!isGuestMode && pendingAttempts.isNotEmpty()) {
                    Button(
                        onClick = {
                            onSyncNow()
                            onDismiss()
                        },
                        enabled = isOnline && !isSyncing,
                        modifier = Modifier.testTag("sync_dialog_upload_now_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isOnline) "Upload Now" else "Offline")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Multi-format offline PDF export dialog for cached Daily Practice Quiz results & progress reports.
 * Supports opening immediately, sharing via FileProvider, or saving directly to device storage (SAF).
 */
@Composable
fun DailyQuizPdfExportDialog(
    aspirantName: String,
    stats: DailyQuizStats,
    cachedQuestions: List<DailyQuizQuestion>,
    todayAttempts: Map<String, CachedQuizAttemptUi>,
    allCachedAttempts: List<CachedQuizAttemptUi>,
    pendingSyncCount: Int,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onExportFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(DailyQuizPdfFormat.OFFLINE_PROGRESS_REPORT) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val source = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && source != null && source.exists()) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
                true
            }.getOrDefault(false)
            if (saved) {
                onExportFeedback("Saved ${selectedFormat.title} to your device!")
                onDismiss()
            } else {
                onExportFeedback("Could not write PDF to selected location.")
            }
        }
    }

    fun buildPdf(): File = DailyQuizPdfExporter.generateDailyQuizPdf(
        context = context,
        aspirantName = aspirantName,
        stats = stats,
        cachedQuestions = cachedQuestions,
        todayAttempts = todayAttempts,
        allCachedAttempts = allCachedAttempts,
        pendingSyncCount = pendingSyncCount,
        isOnline = isOnline,
        format = selectedFormat
    )

    val daysTracked = remember(allCachedAttempts) {
        allCachedAttempts.map { it.dateKey }.filter { it.isNotBlank() }.distinct().size
            .coerceAtLeast(if (todayAttempts.isNotEmpty()) 1 else 0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Export Daily Quiz PDF",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${allCachedAttempts.size.coerceAtLeast(todayAttempts.size)} cached attempt(s) • $daysTracked day(s) • $pendingSyncCount pending upload",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Text(
                    text = "Works 100% offline directly from your local Room cache. Choose a layout:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DailyQuizPdfFormat.entries.forEach { format ->
                    val isSelected = selectedFormat == format
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedFormat = format }
                            .testTag("daily_pdf_format_${format.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedFormat = format }
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = format.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = format.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Zero-permission SAF Save to Device button
                OutlinedButton(
                    onClick = {
                        val file = buildPdf()
                        pendingSaveFile = file
                        savePdfLauncher.launch(file.name)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_daily_quiz_pdf_button")
                ) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PDF to Device")
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val file = buildPdf()
                        PdfAndReportExporter.shareFile(
                            context = context,
                            file = file,
                            mimeType = "application/pdf",
                            chooserTitle = "Share ${selectedFormat.title}"
                        )
                        onExportFeedback("Shared ${selectedFormat.title}!")
                        onDismiss()
                    },
                    modifier = Modifier.testTag("share_daily_quiz_pdf_button")
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                Button(
                    onClick = {
                        val file = buildPdf()
                        PdfAndReportExporter.openPdfFile(context, file)
                        onExportFeedback("Opened ${selectedFormat.title}!")
                        onDismiss()
                    },
                    modifier = Modifier.testTag("open_daily_quiz_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open PDF")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
