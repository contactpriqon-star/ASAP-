package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AnswerKeyAiService
import com.example.auth.authStateFlow
import com.example.data.AsapRepository
import com.example.data.DailyQuizCacheRepository
import com.example.data.GuestLocalRepository
import com.example.data.NetworkConnectivityObserver
import com.example.data.PreferencesRepository
import com.example.firebase.configureAppCheck
import com.example.notifications.DeadlineNotificationHelper
import com.example.ui.AsapAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.AsapTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.AsapViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Ensure deadline notification channel & edge-to-edge display
        DeadlineNotificationHelper.ensureChannel(this)
        enableEdgeToEdge()

        setContent {
            AsapRoot()
        }
    }
}

@Composable
private fun AsapRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val guestLocalRepo = remember(context) { GuestLocalRepository(context.applicationContext) }

    val themeMode by prefsRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val colorTheme by prefsRepo.colorThemeFlow.collectAsStateWithLifecycle(initialValue = AppColorTheme.COBALT)
    val isGuestMode by prefsRepo.guestModeFlow.collectAsStateWithLifecycle(initialValue = false)
    val guestDisplayName by prefsRepo.guestNameFlow.collectAsStateWithLifecycle(initialValue = "Guest Aspirant")

    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    // Clear persisted guest flag once the user signs in with Google
    LaunchedEffect(currentUser) {
        if (currentUser != null && isGuestMode) {
            prefsRepo.exitGuestMode()
        }
    }

    AsapTheme(themeMode = themeMode, colorTheme = colorTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val user = currentUser
            when {
                user != null -> {
                    val uid = user.uid
                    val displayName = user.displayName.orEmpty().ifBlank { "Aspirant" }
                    val email = user.email.orEmpty()
                    key("cloud_$uid") {
                        val viewModel: AsapViewModel = viewModel(
                            key = "cloud_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY]) {
                                        "APPLICATION_KEY missing from CreationExtras"
                                    }
                                    AsapViewModel(
                                        repository = AsapRepository(app),
                                        aiService = AnswerKeyAiService(),
                                        preferencesRepository = PreferencesRepository(app),
                                        currentUserId = uid,
                                        initialDisplayName = displayName,
                                        initialEmail = email,
                                        pendingGuestMigration = guestLocalRepo,
                                        dailyQuizCacheRepository = DailyQuizCacheRepository(app),
                                        connectivityObserver = NetworkConnectivityObserver(app)
                                    )
                                }
                            }
                        )
                        AsapAppShell(
                            viewModel = viewModel,
                            themeMode = themeMode,
                            colorTheme = colorTheme,
                            userEmail = email,
                            userName = displayName,
                            isGuestMode = false,
                            onExitGuestMode = {}
                        )
                    }
                }

                isGuestMode -> {
                    val guestUid = GuestLocalRepository.GUEST_USER_ID
                    key("guest_$guestUid") {
                        val viewModel: AsapViewModel = viewModel(
                            key = "guest_$guestUid",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY]) {
                                        "APPLICATION_KEY missing from CreationExtras"
                                    }
                                    AsapViewModel(
                                        repository = guestLocalRepo,
                                        aiService = AnswerKeyAiService(),
                                        preferencesRepository = PreferencesRepository(app),
                                        currentUserId = guestUid,
                                        initialDisplayName = guestDisplayName,
                                        initialEmail = "",
                                        dailyQuizCacheRepository = DailyQuizCacheRepository(app),
                                        connectivityObserver = NetworkConnectivityObserver(app)
                                    )
                                }
                            }
                        )
                        AsapAppShell(
                            viewModel = viewModel,
                            themeMode = themeMode,
                            colorTheme = colorTheme,
                            userEmail = "",
                            userName = guestDisplayName,
                            isGuestMode = true,
                            onExitGuestMode = {
                                scope.launch { prefsRepo.exitGuestMode() }
                            }
                        )
                    }
                }

                else -> {
                    AuthScreen(
                        onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ },
                        onGuestJoin = { guestName ->
                            scope.launch {
                                prefsRepo.enterGuestMode(guestName)
                            }
                        }
                    )
                }
            }
        }
    }
}
