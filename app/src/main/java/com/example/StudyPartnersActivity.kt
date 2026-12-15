package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AnswerKeyAiService
import com.example.auth.authStateFlow
import com.example.auth.onGoogleSignInClicked
import com.example.data.AsapRepository
import com.example.data.GuestLocalRepository
import com.example.data.PreferencesRepository
import com.example.ui.screens.StudyPartnersScreen
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.AsapTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.AsapViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class StudyPartnersActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(applicationContext)
        val guestLocalRepo = GuestLocalRepository(applicationContext)

        setContent {
            val themeMode by prefsRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val colorTheme by prefsRepo.colorThemeFlow.collectAsStateWithLifecycle(initialValue = AppColorTheme.COBALT)
            val guestDisplayName by prefsRepo.guestNameFlow.collectAsStateWithLifecycle(initialValue = "Guest Aspirant")

            val auth = Firebase.auth
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

            AsapTheme(themeMode = themeMode, colorTheme = colorTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val user = currentUser
                    val isGuest = user == null
                    val uid = user?.uid ?: GuestLocalRepository.GUEST_USER_ID
                    val displayName = if (isGuest) {
                        guestDisplayName
                    } else {
                        user?.displayName.orEmpty().ifBlank { "Aspirant" }
                    }
                    val email = user?.email.orEmpty()

                    key(if (isGuest) "partners_guest_$uid" else "partners_cloud_$uid") {
                        val viewModel: AsapViewModel = viewModel(
                            key = if (isGuest) "partners_guest_$uid" else "partners_cloud_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY]) {
                                        "APPLICATION_KEY missing from CreationExtras"
                                    }
                                    AsapViewModel(
                                        repository = if (isGuest) guestLocalRepo else AsapRepository(app),
                                        aiService = AnswerKeyAiService(),
                                        preferencesRepository = PreferencesRepository(app),
                                        currentUserId = uid,
                                        initialDisplayName = displayName,
                                        initialEmail = email,
                                        pendingGuestMigration = if (isGuest) null else guestLocalRepo
                                    )
                                }
                            }
                        )

                        StudyPartnersActivityContent(
                            viewModel = viewModel,
                            defaultDisplayName = displayName,
                            isGuestMode = isGuest,
                            onBack = { finish() }
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, StudyPartnersActivity::class.java)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyPartnersActivityContent(
    viewModel: AsapViewModel,
    defaultDisplayName: String,
    isGuestMode: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val applicationsState by viewModel.applicationsState.collectAsStateWithLifecycle()
    val studyProfilesState by viewModel.studyProfilesState.collectAsStateWithLifecycle()
    val myStudyProfileState by viewModel.myStudyProfileState.collectAsStateWithLifecycle()
    val studyRoomsState by viewModel.studyRoomsState.collectAsStateWithLifecycle()
    val activeRoomId by viewModel.activeRoomId.collectAsStateWithLifecycle()
    val activeRoomMessagesState by viewModel.activeRoomMessagesState.collectAsStateWithLifecycle()
    val activeRoomResourcesState by viewModel.activeRoomResourcesState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val triggerGoogleUpgrade: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                viewModel.postMessage("Signed in with Google! Live Study Partners unlocked.")
            },
            onAuthError = { msg ->
                viewModel.postMessage(msg)
            },
            scope = scope,
            onAuthCancelled = { }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (activeRoomId == null) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("study_partners_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Study Partners",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isGuestMode) {
                                    "Local solo focus rooms • Sign in for live matching"
                                } else {
                                    "Instant exam partner matching, chat & resources"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideScreen = maxWidth >= 840.dp
            Box(
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxSize()
            ) {
                StudyPartnersScreen(
                    currentUserId = viewModel.currentUserId,
                    defaultDisplayName = defaultDisplayName,
                    isGuestMode = isGuestMode,
                    applicationsState = applicationsState,
                    studyProfilesState = studyProfilesState,
                    myStudyProfileState = myStudyProfileState,
                    studyRoomsState = studyRoomsState,
                    activeRoomId = activeRoomId,
                    activeRoomMessagesState = activeRoomMessagesState,
                    activeRoomResourcesState = activeRoomResourcesState,
                    isWideScreen = isWideScreen,
                    onUpsertMyProfile = viewModel::upsertStudyProfile,
                    onStartStudyRoom = viewModel::startInstantStudyRoom,
                    onSelectRoom = viewModel::selectStudyRoom,
                    onSendMessage = viewModel::sendStudyMessage,
                    onShareResource = viewModel::shareStudyResource,
                    onDeleteResource = viewModel::deleteStudyResource,
                    onUpdateRoomFocus = viewModel::updateStudyRoomFocus,
                    onEndRoom = viewModel::endStudyRoom,
                    onUpgradeToGoogle = triggerGoogleUpgrade,
                    onShowMessage = viewModel::postMessage
                )
            }
        }
    }
}
