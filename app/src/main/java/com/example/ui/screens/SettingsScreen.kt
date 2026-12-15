package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.AnalyticsActivity
import com.example.GeminiApiSettingsActivity
import com.example.StudyPartnersActivity
import com.example.SubscriptionActivity
import com.example.calendar.GoogleCalendarHelper
import com.example.data.AnswerKeyAnalysis
import com.example.data.ExamApplication
import com.example.data.GeminiApiConfig
import com.example.data.MockTestAttempt
import com.example.data.SubscriptionPlanTier
import com.example.data.SyllabusChapter
import com.example.data.UserProfile
import com.example.data.UserSubscription
import com.example.export.PdfAndReportExporter
import com.example.firebase.UiState
import com.example.notifications.DeadlineNotificationHelper
import com.example.ui.components.SyncStatusBadge
import com.example.ui.components.formatShortDate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    userProfileState: UiState<UserProfile?>,
    applicationsState: UiState<List<ExamApplication>>,
    analysesState: UiState<List<AnswerKeyAnalysis>>,
    syllabusChaptersState: UiState<List<SyllabusChapter>>,
    mockAttemptsState: UiState<List<MockTestAttempt>>,
    subscriptionState: UiState<UserSubscription?> = UiState.Success(null),
    activeStudyRoomsCount: Int = 0,
    availablePartnersCount: Int = 0,
    geminiApiConfig: GeminiApiConfig = GeminiApiConfig(),
    themeMode: ThemeMode,
    colorTheme: AppColorTheme = AppColorTheme.COBALT,
    userEmail: String,
    userName: String,
    isGuestMode: Boolean = false,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetColorTheme: (AppColorTheme) -> Unit = {},
    onSyncBackupNow: () -> Unit,
    onSignOut: () -> Unit,
    onUpgradeToGoogle: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isOnline = remember(context) { GoogleCalendarHelper.isNetworkOnline(context) }

    val applications = (applicationsState as? UiState.Success)?.data.orEmpty()
    val analyses = (analysesState as? UiState.Success)?.data.orEmpty()
    val syllabusChapters = (syllabusChaptersState as? UiState.Success)?.data.orEmpty()
    val mockAttempts = (mockAttemptsState as? UiState.Success)?.data.orEmpty()
    val userProfile = (userProfileState as? UiState.Success)?.data
    val activeSub = (subscriptionState as? UiState.Success)?.data
    val activePlanTier = activeSub?.tierEnum ?: SubscriptionPlanTier.FREE

    val syllabusPct = if (syllabusChapters.isNotEmpty()) {
        ((syllabusChapters.count { it.statusEnum.isDone } * 100.0) / syllabusChapters.size).roundToInt()
    } else 0

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            DeadlineNotificationHelper.showImmediateNotification(
                context = context,
                notificationId = 9001,
                title = "ASAP Notifications Enabled",
                body = "You'll automatically receive reminders for last dates, admit cards, and results."
            )
            onShowMessage("Test notification sent!")
        } else {
            onShowMessage("Notification permission denied")
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Account & Storage Engine Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userName.ifBlank { if (isGuestMode) "Guest Aspirant" else "ASAP Aspirant" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isGuestMode) "Guest Mode • Room SQLite Database"
                                else userEmail.ifBlank { "Google Account Connected" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isGuestMode) "Exit Guest" else "Sign Out")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (isGuestMode) Icons.Rounded.Storage else Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = if (isGuestMode) MaterialTheme.colorScheme.primary else EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isGuestMode) {
                                    "Active Engine: Local Room SQLite (auto-migrates to Firestore on Google Sign-In)"
                                } else {
                                    "Active Engine: Cloud Firestore with offline cache sync"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isGuestMode) {
                        Button(
                            onClick = onUpgradeToGoogle,
                            modifier = Modifier.fillMaxWidth().testTag("settings_guest_sign_in_button")
                        ) {
                            Text("Sign in with Google to Sync Cloud Vault")
                        }
                    }
                }
            }
        }

        // 2. Features Section -> Subscription Plan, Exam Analytics & Gemini API Key
        item {
            Text(
                text = "Features",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(6.dp))

            // Subscription & Cloud PDF Vault Plan Card
            val planQuotaLabel = activeSub?.pdfStorageQuotaMb?.let { mb ->
                if (mb >= 1024L) "${mb / 1024L} GB" else "$mb MB"
            } ?: if (activePlanTier.pdfStorageQuotaMb >= 1024) {
                "${activePlanTier.pdfStorageQuotaMb / 1024} GB"
            } else {
                "${activePlanTier.pdfStorageQuotaMb} MB"
            }
            val tierAccentColor = when (activePlanTier) {
                SubscriptionPlanTier.SCHOLAR -> GoldStreak
                SubscriptionPlanTier.PRO -> EmeraldSuccess
                SubscriptionPlanTier.FREE -> MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.5.dp, tierAccentColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        context.startActivity(SubscriptionActivity.createIntent(context))
                    }
                    .testTag("settings_open_subscription_feature")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tierAccentColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Subscription & Cloud Plan",
                                tint = tierAccentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Subscription & Cloud Plan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tierAccentColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = activePlanTier.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tierAccentColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${activePlanTier.displayName} • $planQuotaLabel Cloud PDF Vault • ${activePlanTier.dailyAiCredits} AI/day",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isGuestMode) {
                                "Sign in with Google to activate Firestore & PDF Vault plans"
                            } else {
                                "Preloaded App AI key active • Manage tier & cloud PDFs"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = tierAccentColor
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Subscription & Cloud Plan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Study Partners & Focus Rooms Feature Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        context.startActivity(StudyPartnersActivity.createIntent(context))
                    }
                    .testTag("settings_open_study_partners_feature")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Study Partners",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Study Partners & Focus Rooms",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isGuestMode) {
                                "$activeStudyRoomsCount solo focus room(s) • Sign in for live matching"
                            } else {
                                "$availablePartnersCount aspirant(s) online • $activeStudyRoomsCount active room(s)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Instant exam partner match, real-time chat & shared notes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Study Partners",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        context.startActivity(AnalyticsActivity.createIntent(context))
                    }
                    .testTag("settings_open_analytics_feature")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Analytics,
                                contentDescription = "Exam Analytics",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exam Analytics & Trends",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${analyses.size} AI reports • ${mockAttempts.size} mock tests • $syllabusPct% syllabus",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Score trend graph, exam comparison & PDF report",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Exam Analytics",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Gemini API Key & Credits Feature Card
            val isKeyActive = geminiApiConfig.customKeyActive && geminiApiConfig.hasSavedKey
            val creditStatusColor = when {
                geminiApiConfig.isLimitReached -> CrimsonUrgent
                geminiApiConfig.isLowCredit -> GoldStreak
                isKeyActive -> EmeraldSuccess
                else -> MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (geminiApiConfig.isLowCredit || geminiApiConfig.isLimitReached) {
                        creditStatusColor.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        context.startActivity(GeminiApiSettingsActivity.createIntent(context))
                    }
                    .testTag("settings_open_gemini_api_feature")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = "Gemini API Key & Credits",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Gemini API Key & Credits",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isKeyActive) EmeraldSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = if (isKeyActive) "ACTIVE" else "Built-in",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isKeyActive) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${geminiApiConfig.todayCreditsUsed}/${geminiApiConfig.dailyCreditLimit} credits today • ${geminiApiConfig.remainingMonthlyCredits} cycle left",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                geminiApiConfig.isLimitReached -> "Daily/cycle limit reached — tap to adjust"
                                geminiApiConfig.isLowCredit -> "Low credit alert — ${geminiApiConfig.monthlyRemainingPercent}% remaining"
                                else -> "Custom key vault, daily column chart & quota alerts"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = creditStatusColor
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Gemini API Key Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Appearance & Notifications
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Appearance & Alerts",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Theme Color",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = colorTheme.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val availableColorThemes = remember {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            AppColorTheme.entries
                        } else {
                            AppColorTheme.entries.filter { it != AppColorTheme.DYNAMIC }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        availableColorThemes.forEach { palette ->
                            val isSelected = colorTheme == palette
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .width(86.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSetColorTheme(palette) }
                                    .testTag("theme_color_${palette.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        ) {
                                            drawArc(
                                                color = palette.primarySwatch,
                                                startAngle = 180f,
                                                sweepAngle = 180f,
                                                useCenter = true
                                            )
                                            drawArc(
                                                color = palette.secondarySwatch,
                                                startAngle = 0f,
                                                sweepAngle = 90f,
                                                useCenter = true
                                            )
                                            drawArc(
                                                color = palette.accentSwatch,
                                                startAngle = 90f,
                                                sweepAngle = 90f,
                                                useCenter = true
                                            )
                                        }
                                        if (isSelected) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Black.copy(alpha = 0.42f),
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "${palette.label} selected",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = palette.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (!DeadlineNotificationHelper.hasNotificationPermission(context) &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                DeadlineNotificationHelper.showImmediateNotification(
                                    context = context,
                                    notificationId = 9001,
                                    title = "ASAP Deadline Alert Active",
                                    body = "Tracking ${applications.size} saved exam form(s) with automated deadline alerts."
                                )
                                onShowMessage("Test notification sent!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("test_notification_button")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Test Deadline Push Notification")
                    }
                }
            }
        }

        // 4. Multi-Format Export & Cloud Backup Center
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDone, null, tint = EmeraldSuccess)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Backup & Exports",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!isGuestMode) {
                            SyncStatusBadge(isOnline = isOnline)
                        }
                    }

                    Text(
                        text = if (isGuestMode) {
                            "All ${applications.size} forms & ${analyses.size} AI reports are saved in your on-device Room database."
                        } else {
                            "Firestore Offline Persistence is active. All ${applications.size} forms & ${analyses.size} AI reports stay accessible offline and sync automatically."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isGuestMode) {
                        Text(
                            text = "Last Cloud Snapshot: ${formatShortDate(userProfile?.lastBackupEpochMs ?: 0L)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = onSyncBackupNow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("cloud_backup_sync_button")
                    ) {
                        Icon(Icons.Rounded.Backup, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isGuestMode) "Sign In to Sync Cloud Backup" else "Sync Cloud Backup Now")
                    }

                    HorizontalDivider()
                    Text("Export Reports in Multiple Formats", style = MaterialTheme.typography.titleSmall)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                val file = PdfAndReportExporter.generateApplicationsPdf(context, applications, includePasswords = true)
                                PdfAndReportExporter.openPdfFile(context, file)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        FilledTonalButton(
                            onClick = {
                                val file = PdfAndReportExporter.exportApplicationsCsv(context, applications)
                                PdfAndReportExporter.shareFile(context, file, "text/csv", "Share CSV")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                val file = PdfAndReportExporter.exportFullJsonBackup(context, applications, analyses)
                                PdfAndReportExporter.shareFile(context, file, "application/json", "Share JSON Backup")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON Backup")
                        }
                        FilledTonalButton(
                            onClick = {
                                val file = PdfAndReportExporter.exportCalendarIcs(context, applications)
                                PdfAndReportExporter.shareFile(context, file, "text/calendar", "Import to Google Calendar")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Calendar .ics")
                        }
                    }
                }
            }
        }
    }
}
