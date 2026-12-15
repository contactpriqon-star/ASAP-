package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExamApplication
import com.example.notifications.DeadlineNotificationHelper
import com.example.notifications.ExamMilestoneType
import com.example.notifications.UpcomingExamMilestone
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun FirestoreVaultStatusBanner(
    isGuestMode: Boolean,
    hasNotificationPermission: Boolean,
    scheduledRemindersCount: Int,
    calendarSyncedFormsCount: Int,
    totalFormsCount: Int,
    onUpgradeToFirestore: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isGuestMode) {
                GoldStreak.copy(alpha = 0.55f)
            } else {
                EmeraldSuccess.copy(alpha = 0.45f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("firestore_vault_status_banner")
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
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isGuestMode) {
                            GoldStreak.copy(alpha = 0.14f)
                        } else {
                            EmeraldSuccess.copy(alpha = 0.14f)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGuestMode) Icons.Rounded.CloudUpload else Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = if (isGuestMode) GoldStreak else EmeraldSuccess,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isGuestMode) "Local Guest Vault" else "Firestore Cloud Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EmeraldSuccess.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "AES-256",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSuccess,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isGuestMode) {
                                "Sign in with Google to sync forms & encrypted passwords to Firestore."
                            } else {
                                "Forms, App IDs & encrypted passwords synced privately to Firestore."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Automation & Sync Status Strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hasNotificationPermission) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        CrimsonUrgent.copy(alpha = 0.14f)
                    },
                    onClick = {
                        if (!hasNotificationPermission) onRequestNotificationPermission()
                    },
                    modifier = Modifier.testTag("vault_push_status_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (hasNotificationPermission) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = null,
                            tint = if (hasNotificationPermission) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                CrimsonUrgent
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (hasNotificationPermission) {
                                "$scheduledRemindersCount Auto Push Alerts Armed"
                            } else {
                                "Tap to Enable Push Alerts"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasNotificationPermission) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                CrimsonUrgent
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Calendar Synced: $calendarSyncedFormsCount/$totalFormsCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (isGuestMode) {
                FilledTonalButton(
                    onClick = onUpgradeToFirestore,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upgrade_vault_to_firestore_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign In with Google to Backup to Firestore", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun UpcomingMilestonesTimelineCard(
    upcomingMilestones: List<UpcomingExamMilestone>,
    onSyncMilestoneToCalendar: (UpcomingExamMilestone) -> Unit,
    onSendMilestoneAlert: (UpcomingExamMilestone) -> Unit,
    onSyncAllAlerts: () -> Unit,
    onExportAllToCalendarIcs: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (upcomingMilestones.isEmpty()) return

    var selectedTypeFilter by remember { mutableStateOf<ExamMilestoneType?>(null) }
    val filtered = remember(upcomingMilestones, selectedTypeFilter) {
        if (selectedTypeFilter == null) upcomingMilestones
        else upcomingMilestones.filter { it.type == selectedTypeFilter }
    }

    val lastDateCount = upcomingMilestones.count { it.type == ExamMilestoneType.LAST_DATE }
    val admitCount = upcomingMilestones.count { it.type == ExamMilestoneType.ADMIT_CARD }
    val resultCount = upcomingMilestones.count { it.type == ExamMilestoneType.RESULT }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("upcoming_milestones_timeline_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Automated Deadlines & Calendar Hub",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Last dates, admit card releases & results with 7d / 24h / 2h push alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Milestone type filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedTypeFilter == null,
                    onClick = { selectedTypeFilter = null },
                    label = { Text("All (${upcomingMilestones.size})") }
                )
                FilterChip(
                    selected = selectedTypeFilter == ExamMilestoneType.LAST_DATE,
                    onClick = {
                        selectedTypeFilter = if (selectedTypeFilter == ExamMilestoneType.LAST_DATE) null else ExamMilestoneType.LAST_DATE
                    },
                    label = { Text("Last Dates ($lastDateCount)") }
                )
                FilterChip(
                    selected = selectedTypeFilter == ExamMilestoneType.ADMIT_CARD,
                    onClick = {
                        selectedTypeFilter = if (selectedTypeFilter == ExamMilestoneType.ADMIT_CARD) null else ExamMilestoneType.ADMIT_CARD
                    },
                    label = { Text("Admit Cards ($admitCount)") }
                )
                FilterChip(
                    selected = selectedTypeFilter == ExamMilestoneType.RESULT,
                    onClick = {
                        selectedTypeFilter = if (selectedTypeFilter == ExamMilestoneType.RESULT) null else ExamMilestoneType.RESULT
                    },
                    label = { Text("Results ($resultCount)") }
                )
            }

            if (filtered.isEmpty()) {
                Text(
                    text = "No upcoming dates scheduled in this category.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                filtered.take(5).forEach { milestone ->
                    val (countdown, isUrgent) = daysUntilLabel(milestone.epochMs)
                    val accent = when {
                        isUrgent -> CrimsonUrgent
                        milestone.type == ExamMilestoneType.ADMIT_CARD -> GoldStreak
                        milestone.type == ExamMilestoneType.RESULT -> EmeraldSuccess
                        else -> CyanSpark
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = milestone.type.shortLabel.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = countdown,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = milestone.app.examName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatShortDate(milestone.epochMs)} • ${
                                        if (milestone.app.alertsEnabled) "Auto alerts ON" else "Alerts paused"
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onSendMilestoneAlert(milestone) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "Schedule & test alert for ${milestone.type.fullLabel}",
                                    tint = accent
                                )
                            }
                            IconButton(
                                onClick = { onSyncMilestoneToCalendar(milestone) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Sync ${milestone.type.fullLabel} to Google Calendar",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Bottom batch automation actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onSyncAllAlerts,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sync_all_alerts_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync All Alerts", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportAllToCalendarIcs,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("banner_calendar_sync_button")
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync All (.ics)", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun ApplicationCalendarSyncDialog(
    app: ExamApplication,
    onSyncSingleMilestone: (ExamMilestoneType, Long) -> Unit,
    onExportAppIcs: () -> Unit,
    onDismiss: () -> Unit
) {
    val milestones = remember(app) { DeadlineNotificationHelper.extractAllMilestones(app) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Google Calendar Sync",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Add ${app.examName} milestones to Google Calendar. Your portal password is never included in calendar events.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (milestones.isEmpty()) {
                    Text(
                        text = "No deadline dates are saved for this exam yet. Edit the form to add Last Date, Admit Card, Exam Day, or Result dates.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    milestones.forEach { milestone ->
                        val (countdown, urgent) = daysUntilLabel(milestone.epochMs)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = milestone.type.fullLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${formatShortDate(milestone.epochMs)} • $countdown",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (urgent) CrimsonUrgent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onSyncSingleMilestone(milestone.type, milestone.epochMs) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Add")
                                }
                            }
                        }
                    }

                    if (milestones.size > 1) {
                        OutlinedButton(
                            onClick = onExportAppIcs,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_single_app_ics_button")
                        ) {
                            Icon(Icons.Rounded.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Import All ${milestones.size} Dates (.ics)")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun SecureApplicationsPdfDialog(
    title: String,
    applicationCount: Int,
    onExport: (includePasswords: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var includePasswords by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Exporting $applicationCount tracked application(s) with registration IDs, dates, and status summary.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (includePasswords) GoldStreak else EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Include Portal Passwords",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (includePasswords) {
                                        "Passwords will be printed in this PDF"
                                    } else {
                                        "Masked as •••••••• (recommended)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = includePasswords,
                            onCheckedChange = { includePasswords = it },
                            modifier = Modifier.testTag("pdf_include_passwords_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onExport(includePasswords) },
                modifier = Modifier.testTag("confirm_export_applications_pdf_button")
            ) {
                Text("Generate PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
