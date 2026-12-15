package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ExamFormEditorActivity
import com.example.calendar.GoogleCalendarHelper
import com.example.data.ApplicationStatus
import com.example.data.ExamApplication
import com.example.data.ExamCategory
import com.example.export.PdfAndReportExporter
import com.example.firebase.UiState
import com.example.notifications.DeadlineNotificationHelper
import com.example.notifications.ExamMilestoneType
import com.example.security.CredentialVaultCrypto
import com.example.ui.components.ApplicationCalendarSyncDialog
import com.example.ui.components.ApplicationPipelineStepper
import com.example.ui.components.CredentialVaultRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FirestoreVaultStatusBanner
import com.example.ui.components.MetricBadge
import com.example.ui.components.SecureApplicationsPdfDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.UpcomingMilestonesTimelineCard
import com.example.ui.components.daysUntilLabel
import com.example.ui.components.formatShortDate
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import java.util.Locale

@Composable
fun ApplicationsScreen(
    applicationsState: UiState<List<ExamApplication>>,
    isWideScreen: Boolean,
    isGuestMode: Boolean = false,
    onUpgradeToFirestore: () -> Unit = {},
    onSaveApplication: (ExamApplication, (String) -> Unit) -> Unit,
    onUpdateStatus: (String, ApplicationStatus) -> Unit,
    onMarkCalendarSynced: (String) -> Unit,
    onDeleteApplication: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<ApplicationStatus?>(null) }
    var hasNotifPermission by remember {
        mutableStateOf(DeadlineNotificationHelper.hasNotificationPermission(context))
    }
    var calendarSyncTargetApp by remember { mutableStateOf<ExamApplication?>(null) }
    var pdfExportRequest by remember { mutableStateOf<Pair<String, List<ExamApplication>>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || DeadlineNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            val apps = (applicationsState as? UiState.Success)?.data.orEmpty()
            val count = DeadlineNotificationHelper.rescheduleAllApplications(context, apps)
            onShowMessage("Push alerts enabled! Armed $count automated reminder(s).")
        } else {
            onShowMessage("Enable notifications in Android Settings to receive deadline alerts.")
        }
    }

    val formEditorLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val updated = ExamFormEditorActivity.parseResult(result.data)
            if (updated != null) {
                onSaveApplication(updated) { savedId ->
                    val withId = updated.copy(id = savedId)
                    if (withId.alertsEnabled) {
                        DeadlineNotificationHelper.scheduleApplicationReminders(context, withId)
                        if (!DeadlineNotificationHelper.hasNotificationPermission(context) &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        DeadlineNotificationHelper.cancelApplicationReminders(context, withId.id, withId.examName)
                    }
                }
            }
        }
    }

    val openFormEditor: (ExamApplication?) -> Unit = { initial ->
        formEditorLauncher.launch(ExamFormEditorActivity.createIntent(context, initial))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (applicationsState) {
            UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Description,
                        title = "Could not load saved forms",
                        subtitle = applicationsState.message
                    )
                }
            }

            is UiState.Success -> {
                val allApps = applicationsState.data
                val filteredApps = remember(allApps, searchQuery, selectedStatusFilter) {
                    allApps.filter { app ->
                        val matchesQuery = searchQuery.isBlank() ||
                            app.examName.contains(searchQuery, ignoreCase = true) ||
                            app.conductingBody.contains(searchQuery, ignoreCase = true) ||
                            app.applicationNumber.contains(searchQuery, ignoreCase = true)
                        val matchesFilter = selectedStatusFilter == null || app.statusEnum == selectedStatusFilter
                        matchesQuery && matchesFilter
                    }
                }

                val upcomingMilestones = remember(allApps) {
                    DeadlineNotificationHelper.extractUpcomingMilestones(allApps)
                }

                val pendingRemindersCount = remember(allApps) {
                    DeadlineNotificationHelper.countPendingAutomatedReminders(allApps)
                }

                val upcomingLastDatesCount = remember(upcomingMilestones) {
                    upcomingMilestones.count { it.type == ExamMilestoneType.LAST_DATE }
                }
                val upcomingAdmitCardsCount = remember(upcomingMilestones) {
                    upcomingMilestones.count { it.type == ExamMilestoneType.ADMIT_CARD }
                }
                val upcomingResultsCount = remember(upcomingMilestones) {
                    upcomingMilestones.count { it.type == ExamMilestoneType.RESULT }
                }
                val calendarSyncedCount = remember(allApps) {
                    allApps.count { it.calendarSynced }
                }

                LaunchedEffect(allApps, hasNotifPermission) {
                    if (allApps.isNotEmpty() && hasNotifPermission) {
                        DeadlineNotificationHelper.rescheduleAllApplications(context, allApps)
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Secure Firestore Cloud Vault & Automated Push Status Banner
                    item {
                        FirestoreVaultStatusBanner(
                            isGuestMode = isGuestMode,
                            hasNotificationPermission = hasNotifPermission,
                            scheduledRemindersCount = pendingRemindersCount,
                            calendarSyncedFormsCount = calendarSyncedCount,
                            totalFormsCount = allApps.size,
                            onUpgradeToFirestore = onUpgradeToFirestore,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    hasNotifPermission = true
                                }
                            }
                        )
                    }

                    // 4-Column Application & Milestone KPI Metrics
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MetricBadge(
                                label = "Forms",
                                value = allApps.size.toString(),
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBadge(
                                label = "Last Dates",
                                value = upcomingLastDatesCount.toString(),
                                accent = CrimsonUrgent,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBadge(
                                label = "Admit Cards",
                                value = upcomingAdmitCardsCount.toString(),
                                accent = GoldStreak,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBadge(
                                label = "Results",
                                value = (upcomingResultsCount + allApps.count { it.statusEnum == ApplicationStatus.RESULT_DECLARED }).toString(),
                                accent = EmeraldSuccess,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Automated Deadlines & Google Calendar Hub (Last Dates, Admit Cards, Results)
                    if (upcomingMilestones.isNotEmpty()) {
                        item {
                            UpcomingMilestonesTimelineCard(
                                upcomingMilestones = upcomingMilestones,
                                onSyncMilestoneToCalendar = { milestone ->
                                    val ok = GoogleCalendarHelper.openInsertCalendarEvent(
                                        context = context,
                                        app = milestone.app,
                                        milestoneLabel = milestone.type.fullLabel,
                                        eventEpochMs = milestone.epochMs
                                    )
                                    if (ok) {
                                        onMarkCalendarSynced(milestone.app.id)
                                        onShowMessage("Opening Google Calendar for ${milestone.type.fullLabel}")
                                    } else {
                                        onShowMessage("No calendar app or browser found on device")
                                    }
                                },
                                onSendMilestoneAlert = { milestone ->
                                    if (!DeadlineNotificationHelper.hasNotificationPermission(context) &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val count = DeadlineNotificationHelper.scheduleApplicationReminders(context, milestone.app)
                                        DeadlineNotificationHelper.showImmediateNotification(
                                            context = context,
                                            notificationId = (milestone.app.id.hashCode() * 31) + milestone.type.slot,
                                            title = "ASAP ${milestone.type.fullLabel}: ${milestone.app.examName}",
                                            body = "Scheduled for ${formatShortDate(milestone.epochMs)} • App ID: ${
                                                milestone.app.applicationNumber.ifBlank { "Saved in Vault" }
                                            }",
                                            channelId = milestone.type.channelId
                                        )
                                        onShowMessage("Alert sent & $count automated reminder(s) armed!")
                                    }
                                },
                                onSyncAllAlerts = {
                                    if (!DeadlineNotificationHelper.hasNotificationPermission(context) &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val count = DeadlineNotificationHelper.rescheduleAllApplications(context, allApps)
                                        onShowMessage("Synced $count multi-stage push alert(s) (7d, 24h & 2h before)!")
                                    }
                                },
                                onExportAllToCalendarIcs = {
                                    val file = PdfAndReportExporter.exportCalendarIcs(context, allApps)
                                    PdfAndReportExporter.shareFile(context, file, "text/calendar", "Import Deadlines to Google Calendar")
                                    allApps.filter { !it.calendarSynced }.forEach { onMarkCalendarSynced(it.id) }
                                }
                            )
                        }
                    }

                    // Quick Batch Export & Calendar Strip
                    if (allApps.isNotEmpty()) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                AssistChip(
                                    onClick = {
                                        pdfExportRequest = "Export Applications Vault PDF" to allApps
                                    },
                                    label = { Text("History PDF") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    modifier = Modifier.testTag("export_all_apps_pdf_chip")
                                )
                                AssistChip(
                                    onClick = {
                                        val file = PdfAndReportExporter.exportApplicationsCsv(context, allApps)
                                        PdfAndReportExporter.shareFile(context, file, "text/csv", "Export Applications CSV")
                                    },
                                    label = { Text("Export CSV") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                )
                                AssistChip(
                                    onClick = {
                                        val file = PdfAndReportExporter.exportCalendarIcs(context, allApps)
                                        PdfAndReportExporter.shareFile(context, file, "text/calendar", "Import to Google Calendar")
                                        allApps.filter { !it.calendarSynced }.forEach { onMarkCalendarSynced(it.id) }
                                    },
                                    label = { Text("Export All to Calendar (.ics)") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                )
                            }
                        }
                    }

                    // Search + Filter Chips
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search exam, board, or application ID...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_applications_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = selectedStatusFilter == null,
                                onClick = { selectedStatusFilter = null },
                                label = { Text("All (${allApps.size})") }
                            )
                            ApplicationStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = selectedStatusFilter == st,
                                    onClick = {
                                        selectedStatusFilter = if (selectedStatusFilter == st) null else st
                                    },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                    }

                    if (filteredApps.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Description,
                                title = if (allApps.isEmpty()) "No applied forms saved yet" else "No matching applications",
                                subtitle = "Save your exam application ID, portal password, admit card & result dates, and attached question PDFs in one secure cloud vault.",
                                action = {
                                    Button(
                                        onClick = { openFormEditor(null) },
                                        modifier = Modifier.testTag("empty_add_application_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save First Exam Form")
                                    }
                                }
                            )
                        }
                    } else {
                        val groupedRows = if (isWideScreen) filteredApps.chunked(2) else filteredApps.map { listOf(it) }
                        items(groupedRows, key = { row -> row.joinToString("_") { it.id } }) { rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowItems.forEach { app ->
                                    ApplicationCard(
                                        app = app,
                                        onEdit = { openFormEditor(app) },
                                        onDelete = {
                                            DeadlineNotificationHelper.cancelApplicationReminders(context, app.id, app.examName)
                                            onDeleteApplication(app.id)
                                        },
                                        onStatusChange = { status -> onUpdateStatus(app.id, status) },
                                        onTriggerAlert = {
                                            if (!DeadlineNotificationHelper.hasNotificationPermission(context) &&
                                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                            ) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                val scheduled = DeadlineNotificationHelper.scheduleApplicationReminders(context, app)
                                                val nextMilestone = DeadlineNotificationHelper.extractUpcomingMilestones(listOf(app)).firstOrNull()
                                                val body = if (nextMilestone != null) {
                                                    "Next milestone: ${nextMilestone.type.fullLabel} on ${formatShortDate(nextMilestone.epochMs)} (App ID: ${app.applicationNumber.ifBlank { "Saved" }})"
                                                } else {
                                                    "Status: ${app.statusEnum.label} • App ID: ${app.applicationNumber.ifBlank { "Saved" }}"
                                                }
                                                DeadlineNotificationHelper.showImmediateNotification(
                                                    context = context,
                                                    notificationId = app.id.hashCode(),
                                                    title = "ASAP Alert Active: ${app.examName}",
                                                    body = body,
                                                    channelId = nextMilestone?.type?.channelId ?: DeadlineNotificationHelper.CHANNEL_ID
                                                )
                                                onShowMessage("Alert sent & $scheduled reminder(s) scheduled!")
                                            }
                                        },
                                        onSyncCalendar = { label, epochMs ->
                                            val ok = GoogleCalendarHelper.openInsertCalendarEvent(
                                                context = context,
                                                app = app,
                                                milestoneLabel = label,
                                                eventEpochMs = epochMs
                                            )
                                            if (ok) {
                                                onMarkCalendarSynced(app.id)
                                                onShowMessage("Opening Google Calendar for $label")
                                            } else {
                                                onShowMessage("No calendar app or browser found on device")
                                            }
                                        },
                                        onOpenCalendarPicker = { calendarSyncTargetApp = app },
                                        onExportPdf = {
                                            pdfExportRequest = "ASAP Form — ${app.examName}" to listOf(app)
                                        },
                                        onOpenAttachedUri = { uriStr ->
                                            try {
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uriStr.toUri(), "application/pdf")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(intent)
                                            } catch (_: Exception) {
                                                onShowMessage("Unable to open attached PDF on this device")
                                            }
                                        },
                                        onCopied = onShowMessage,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (isWideScreen && rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { openFormEditor(null) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_application_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add Applied Form")
        }
    }

    val syncTarget = calendarSyncTargetApp
    if (syncTarget != null) {
        ApplicationCalendarSyncDialog(
            app = syncTarget,
            onSyncSingleMilestone = { type, epochMs ->
                val ok = GoogleCalendarHelper.openInsertCalendarEvent(
                    context = context,
                    app = syncTarget,
                    milestoneLabel = type.fullLabel,
                    eventEpochMs = epochMs
                )
                if (ok) {
                    onMarkCalendarSynced(syncTarget.id)
                    onShowMessage("Opening Google Calendar for ${type.fullLabel}")
                } else {
                    onShowMessage("No calendar app or browser found on device")
                }
            },
            onExportAppIcs = {
                val file = PdfAndReportExporter.exportCalendarIcs(context, listOf(syncTarget))
                PdfAndReportExporter.shareFile(context, file, "text/calendar", "Import ${syncTarget.examName} to Calendar")
                onMarkCalendarSynced(syncTarget.id)
                calendarSyncTargetApp = null
            },
            onDismiss = { calendarSyncTargetApp = null }
        )
    }

    val pendingPdf = pdfExportRequest
    if (pendingPdf != null) {
        val (reportTitle, targetApps) = pendingPdf
        SecureApplicationsPdfDialog(
            title = reportTitle,
            applicationCount = targetApps.size,
            onExport = { includePasswords ->
                val file = PdfAndReportExporter.generateApplicationsPdf(
                    context = context,
                    applications = targetApps,
                    includePasswords = includePasswords,
                    reportTitle = reportTitle
                )
                PdfAndReportExporter.openPdfFile(context, file)
                pdfExportRequest = null
                onShowMessage(
                    if (includePasswords) "Opened PDF with credentials" else "Opened PDF (passwords masked)"
                )
            },
            onDismiss = { pdfExportRequest = null }
        )
    }
}

@Composable
private fun ApplicationCard(
    app: ExamApplication,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onStatusChange: (ApplicationStatus) -> Unit,
    onTriggerAlert: () -> Unit,
    onSyncCalendar: (String, Long) -> Unit,
    onOpenCalendarPicker: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenAttachedUri: (String) -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.examName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = listOf(app.conductingBody, app.categoryEnum.label)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status = app.statusEnum)
            }

            Spacer(Modifier.height(12.dp))

            // Real-time interactive 6-step pipeline
            ApplicationPipelineStepper(
                currentStatus = app.statusEnum,
                onSelectStatus = onStatusChange
            )

            Spacer(Modifier.height(12.dp))

            // Saved Application ID & Password Vault
            CredentialVaultRow(
                label = "APPLICATION / REGISTRATION ID",
                value = app.applicationNumber,
                sensitive = false,
                onCopied = onCopied
            )
            Spacer(Modifier.height(8.dp))
            CredentialVaultRow(
                label = "PORTAL LOGIN PASSWORD",
                value = app.loginPassword,
                sensitive = true,
                onCopied = onCopied
            )

            Spacer(Modifier.height(12.dp))

            // Milestones & Deadlines Grid
            val milestones = listOf(
                Triple("Last Date", app.lastDateEpochMs, "Application Last Date"),
                Triple("Admit Card", app.admitCardDateEpochMs, "Admit Card Release"),
                Triple("Exam Day", app.examDateEpochMs, "Exam Date"),
                Triple("Result", app.resultDateEpochMs, "Result Announcement")
            ).filter { it.second > 0L }

            if (milestones.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    milestones.forEach { (shortLabel, epochMs, calTitle) ->
                        val (countdown, urgent) = daysUntilLabel(epochMs)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (urgent) CrimsonUrgent.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { onSyncCalendar(calTitle, epochMs) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (urgent) CrimsonUrgent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatShortDate(epochMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$countdown • Tap for Cal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (urgent) CrimsonUrgent else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Score / Answer Key / Attachments
            if (app.scoreObtained != 0.0 || app.resultSummary.isNotBlank() || app.answerKeyNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        if (app.scoreObtained != 0.0) {
                            Text(
                                text = "Score: ${String.format(Locale.US, "%.2f", app.scoreObtained)} / ${String.format(Locale.US, "%.0f", app.totalMarks)}  (${String.format(Locale.US, "%.1f", app.percentile)}%ile)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (app.resultSummary.isNotBlank()) {
                            Text(
                                text = "Result: ${app.resultSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (app.answerKeyNotes.isNotBlank()) {
                            Text(
                                text = "Answer Key: ${app.answerKeyNotes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Attached Question Paper / Admit Card PDFs
            if (app.questionPaperTitle.isNotBlank() || app.admitCardTitle.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    if (app.questionPaperTitle.isNotBlank()) {
                        AssistChip(
                            onClick = {
                                if (app.questionPaperUri.isNotBlank()) onOpenAttachedUri(app.questionPaperUri)
                            },
                            label = { Text("Q-Paper: ${app.questionPaperTitle.take(22)}") },
                            leadingIcon = { Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp)) }
                        )
                    }
                    if (app.admitCardTitle.isNotBlank()) {
                        AssistChip(
                            onClick = {
                                if (app.admitCardUri.isNotBlank()) onOpenAttachedUri(app.admitCardUri)
                            },
                            label = { Text("Admit: ${app.admitCardTitle.take(22)}") },
                            leadingIcon = { Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp)) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            // Card Actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onTriggerAlert) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Send & schedule deadline alerts",
                            tint = if (app.alertsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenCalendarPicker
                    ) {
                        Icon(
                            imageVector = if (app.calendarSynced) Icons.Rounded.EventAvailable else Icons.Rounded.CalendarMonth,
                            contentDescription = "Sync milestones with Google Calendar",
                            tint = if (app.calendarSynced) EmeraldSuccess else MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onExportPdf) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Generate Form PDF",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (app.portalUrl.isNotBlank()) {
                        val ctx = LocalContext.current
                        IconButton(
                            onClick = {
                                val opened = CredentialVaultCrypto.openSafeWebUrl(ctx, app.portalUrl)
                                if (!opened) {
                                    onCopied("Enter a valid public https:// portal URL to open")
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = "Open official exam portal",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit form")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete form",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${app.examName}?") },
            text = { Text("This permanently removes the saved credentials and dates.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
