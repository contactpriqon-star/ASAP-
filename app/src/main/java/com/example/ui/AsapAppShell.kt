package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.StudyPartnersActivity
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.calendar.GoogleCalendarHelper
import com.example.firebase.UiState
import com.example.ui.components.SyncStatusBadge
import com.example.ui.screens.AiAnalyzerScreen
import com.example.ui.screens.ApplicationsScreen
import com.example.ui.screens.PrepHubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TestSeriesScreen
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.AsapViewModel

enum class AsapDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FORMS("forms", "Forms", Icons.Rounded.Description, Icons.Outlined.Description),
    PREP("prep", "Prep", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    TEST_SERIES("test_series", "Tests", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents),
    AI_KEY("ai_key", "AI Key", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AsapAppShell(
    viewModel: AsapViewModel,
    themeMode: ThemeMode,
    colorTheme: AppColorTheme = AppColorTheme.COBALT,
    userEmail: String,
    userName: String,
    isGuestMode: Boolean = false,
    onExitGuestMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val triggerGoogleUpgrade: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                viewModel.postMessage("Signed in with Google! Syncing your data...")
            },
            onAuthError = { msg ->
                viewModel.postMessage(msg)
            },
            scope = scope,
            onAuthCancelled = { }
        )
    }

    var currentDestination by rememberSaveable { mutableStateOf(AsapDestination.FORMS) }
    val snackbarHostState = remember { SnackbarHostState() }

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val applicationsState by viewModel.applicationsState.collectAsStateWithLifecycle()
    val analysesState by viewModel.analysesState.collectAsStateWithLifecycle()
    val studyProfilesState by viewModel.studyProfilesState.collectAsStateWithLifecycle()
    val studyRoomsState by viewModel.studyRoomsState.collectAsStateWithLifecycle()
    val syllabusChaptersState by viewModel.syllabusChaptersState.collectAsStateWithLifecycle()
    val flashcardDecksState by viewModel.flashcardDecksState.collectAsStateWithLifecycle()
    val mockAttemptsState by viewModel.mockAttemptsState.collectAsStateWithLifecycle()
    val subscriptionState by viewModel.subscriptionState.collectAsStateWithLifecycle()
    val communityMockTestsState by viewModel.communityMockTestsState.collectAsStateWithLifecycle()
    val selectedLeaderboardTestId by viewModel.selectedLeaderboardTestId.collectAsStateWithLifecycle()
    val selectedLeaderboardState by viewModel.selectedLeaderboardState.collectAsStateWithLifecycle()
    val isPublishingCommunityTest by viewModel.isPublishingCommunityTest.collectAsStateWithLifecycle()
    val aiTaskState by viewModel.aiTaskState.collectAsStateWithLifecycle()
    val generatingFlashcardsForAnalysisKey by viewModel.generatingFlashcardsForAnalysisKey.collectAsStateWithLifecycle()
    val prepAiState by viewModel.prepAiState.collectAsStateWithLifecycle()
    val geminiApiConfig by viewModel.geminiApiConfig.collectAsStateWithLifecycle()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsStateWithLifecycle()
    val dailyQuizStats by viewModel.dailyQuizStats.collectAsStateWithLifecycle()
    val cachedDailyQuizQuestions by viewModel.cachedDailyQuizQuestions.collectAsStateWithLifecycle()
    val cachedDailyQuizAttempts by viewModel.cachedDailyQuizAttempts.collectAsStateWithLifecycle()
    val allCachedDailyQuizAttempts by viewModel.allCachedDailyQuizAttempts.collectAsStateWithLifecycle()
    val pendingDailyQuizSyncCount by viewModel.pendingDailyQuizSyncCount.collectAsStateWithLifecycle()
    val isSyncingDailyQuiz by viewModel.isSyncingDailyQuiz.collectAsStateWithLifecycle()
    val lastDailyQuizSyncEpochMs by viewModel.lastDailyQuizSyncEpochMs.collectAsStateWithLifecycle()
    val isGeneratingDailyQuiz by viewModel.isGeneratingDailyQuiz.collectAsStateWithLifecycle()
    val isOnline by viewModel.isNetworkOnline.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Return to primary Forms destination on system back from secondary tabs
    BackHandler(enabled = currentDestination != AsapDestination.FORMS) {
        currentDestination = AsapDestination.FORMS
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val isWideScreen = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = "ASAP",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "ASAP",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        if (isGuestMode) {
                            Surface(
                                onClick = triggerGoogleUpgrade,
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.testTag("guest_upgrade_chip")
                            ) {
                                Text(
                                    text = "Guest • Sign In",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            SyncStatusBadge(isOnline = isOnline)
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                context.startActivity(StudyPartnersActivity.createIntent(context))
                            },
                            modifier = Modifier.testTag("quick_study_partners_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Instant Study Partner Matching Hub",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = when (themeMode) {
                                    ThemeMode.DARK -> ThemeMode.LIGHT
                                    ThemeMode.LIGHT -> ThemeMode.DARK
                                    ThemeMode.SYSTEM -> ThemeMode.DARK
                                }
                                viewModel.setThemeMode(next)
                            },
                            modifier = Modifier.testTag("quick_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (themeMode == ThemeMode.DARK) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle Dark Mode"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AsapDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AsapDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxSize()) {
                        when (currentDestination) {
                            AsapDestination.FORMS -> ApplicationsScreen(
                                applicationsState = applicationsState,
                                isWideScreen = isWideScreen,
                                isGuestMode = isGuestMode,
                                onUpgradeToFirestore = triggerGoogleUpgrade,
                                onSaveApplication = { app, onSaved -> viewModel.saveApplication(app, onSaved) },
                                onUpdateStatus = viewModel::updateApplicationStatus,
                                onMarkCalendarSynced = viewModel::markCalendarSynced,
                                onDeleteApplication = viewModel::deleteApplication,
                                onShowMessage = viewModel::postMessage
                            )

                            AsapDestination.PREP -> PrepHubScreen(
                                applicationsState = applicationsState,
                                analysesState = analysesState,
                                syllabusChaptersState = syllabusChaptersState,
                                flashcardDecksState = flashcardDecksState,
                                mockAttemptsState = mockAttemptsState,
                                prepAiState = prepAiState,
                                onSaveChapter = viewModel::saveSyllabusChapter,
                                onSeedSyllabusTemplate = viewModel::seedSyllabusTemplate,
                                onUpdateChapterStatus = viewModel::updateSyllabusStatus,
                                onDeleteChapter = viewModel::deleteSyllabusChapter,
                                onGenerateFlashcards = viewModel::generateAiFlashcards,
                                onGenerateFlashcardsFromAnalysis = { analysis ->
                                    viewModel.generateFlashcardsFromWeakTopics(
                                        analysis = analysis,
                                        openInPrepHub = true
                                    )
                                },
                                onToggleFlashcardMastered = viewModel::toggleFlashcardMastered,
                                onDeleteFlashcardDeck = viewModel::deleteFlashcardDeck,
                                onGenerateMockTest = viewModel::generateTimedMockTest,
                                onSaveMockAttempt = viewModel::saveMockTestAttempt,
                                onDeleteMockAttempt = viewModel::deleteMockTestAttempt,
                                onResetPrepAiState = viewModel::resetPrepAiState,
                                onShowMessage = viewModel::postMessage,
                                dailyQuizStats = dailyQuizStats,
                                cachedDailyQuizQuestions = cachedDailyQuizQuestions,
                                cachedDailyQuizAttempts = cachedDailyQuizAttempts,
                                allCachedDailyQuizAttempts = allCachedDailyQuizAttempts,
                                pendingDailyQuizSyncCount = pendingDailyQuizSyncCount,
                                aspirantName = userName,
                                isSyncingDailyQuiz = isSyncingDailyQuiz,
                                lastDailyQuizSyncEpochMs = lastDailyQuizSyncEpochMs,
                                isOnline = isOnline,
                                isGuestMode = isGuestMode,
                                isGeneratingDailyQuiz = isGeneratingDailyQuiz,
                                soundEffectsEnabled = soundEffectsEnabled,
                                onToggleSoundEffects = viewModel::setSoundEffectsEnabled,
                                onSubmitDailyQuizAttempt = viewModel::submitDailyQuizAttempt,
                                onSyncDailyQuizNow = { viewModel.syncPendingDailyQuizAttempts(silentIfEmpty = false) },
                                onRetryDailyQuizSet = viewModel::clearDailyQuizSetForRetry,
                                onGenerateAiDailyQuiz = viewModel::generateAiDailyQuiz
                            )

                            AsapDestination.TEST_SERIES -> TestSeriesScreen(
                                currentUserId = viewModel.currentUserId,
                                isGuestMode = isGuestMode,
                                subscriptionState = subscriptionState,
                                communityTestsState = communityMockTestsState,
                                selectedLeaderboardTestId = selectedLeaderboardTestId,
                                leaderboardState = selectedLeaderboardState,
                                isPublishingTest = isPublishingCommunityTest,
                                onSelectLeaderboardTest = viewModel::selectLeaderboardTest,
                                onGenerateAndPublishTest = viewModel::generateAndPublishCommunityTest,
                                onSubmitTestResult = viewModel::submitCommunityTestResult,
                                onDeletePublishedTest = viewModel::deleteCommunityMockTest,
                                onUpgradeToGoogle = triggerGoogleUpgrade,
                                soundEffectsEnabled = soundEffectsEnabled
                            )

                            AsapDestination.AI_KEY -> AiAnalyzerScreen(
                                applicationsState = applicationsState,
                                analysesState = analysesState,
                                flashcardDecksState = flashcardDecksState,
                                aiTaskState = aiTaskState,
                                generatingFlashcardsForAnalysisKey = generatingFlashcardsForAnalysisKey,
                                onRunAnalysis = viewModel::runAiAnswerKeyAnalysis,
                                onGeneratePractice = viewModel::generateAiPracticeQuestions,
                                onGenerateWeakTopicFlashcards = { analysis ->
                                    viewModel.generateFlashcardsFromWeakTopics(
                                        analysis = analysis,
                                        openInPrepHub = false
                                    )
                                },
                                onToggleFlashcardMastered = viewModel::toggleFlashcardMastered,
                                onDeleteAnalysis = viewModel::deleteAnalysis,
                                onResetAiState = viewModel::resetAiTaskState,
                                onShowMessage = viewModel::postMessage
                            )

                            AsapDestination.SETTINGS -> SettingsScreen(
                                userProfileState = userProfileState,
                                applicationsState = applicationsState,
                                analysesState = analysesState,
                                syllabusChaptersState = syllabusChaptersState,
                                mockAttemptsState = mockAttemptsState,
                                subscriptionState = subscriptionState,
                                activeStudyRoomsCount = (studyRoomsState as? UiState.Success)?.data?.count { it.roomStatus != "ENDED" } ?: 0,
                                availablePartnersCount = (studyProfilesState as? UiState.Success)?.data?.size ?: 0,
                                geminiApiConfig = geminiApiConfig,
                                themeMode = themeMode,
                                colorTheme = colorTheme,
                                userEmail = userEmail,
                                userName = userName,
                                isGuestMode = isGuestMode,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetColorTheme = viewModel::setColorTheme,
                                onSyncBackupNow = {
                                    if (isGuestMode) {
                                        triggerGoogleUpgrade()
                                    } else {
                                        val profile = (userProfileState as? UiState.Success)?.data
                                        viewModel.updateProfileAndSyncBackup(
                                            displayName = profile?.displayName?.ifBlank { userName } ?: userName.ifBlank { "Aspirant" },
                                            targetExam = profile?.targetExam ?: "Competitive Exams",
                                            dailyGoalMinutes = profile?.dailyGoalMinutes ?: 120L,
                                            incrementStreak = false
                                        )
                                    }
                                },
                                onSignOut = {
                                    if (isGuestMode) {
                                        onExitGuestMode()
                                    } else {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                },
                                onUpgradeToGoogle = triggerGoogleUpgrade,
                                onShowMessage = viewModel::postMessage
                            )
                        }
                    }
                }
            }
        }
    }
}
