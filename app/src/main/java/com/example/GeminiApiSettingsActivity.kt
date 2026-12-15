package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AnswerKeyAiService
import com.example.data.DailyCreditPoint
import com.example.data.GeminiApiConfig
import com.example.data.PreferencesRepository
import com.example.notifications.DeadlineNotificationHelper
import com.example.ui.components.MetricBadge
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.AsapTheme
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

class GeminiApiSettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(applicationContext)
        val aiService = AnswerKeyAiService()

        setContent {
            val themeMode by prefsRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val colorTheme by prefsRepo.colorThemeFlow.collectAsStateWithLifecycle(initialValue = AppColorTheme.COBALT)
            val apiConfig by prefsRepo.geminiApiConfigFlow.collectAsStateWithLifecycle(initialValue = GeminiApiConfig())

            AsapTheme(themeMode = themeMode, colorTheme = colorTheme) {
                GeminiApiConsoleScreen(
                    config = apiConfig,
                    prefsRepo = prefsRepo,
                    aiService = aiService,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, GeminiApiSettingsActivity::class.java)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeminiApiConsoleScreen(
    config: GeminiApiConfig,
    prefsRepo: PreferencesRepository,
    aiService: AnswerKeyAiService,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var apiKeyInput by remember { mutableStateOf("") }
    var revealInput by remember { mutableStateOf(false) }
    var verifyingKey by remember { mutableStateOf(false) }
    var showInstructionsDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    // Editable limit controls synced with persisted config
    var dailyLimitText by remember(config.dailyCreditLimit) { mutableStateOf(config.dailyCreditLimit.toString()) }
    var monthlyLimitText by remember(config.monthlyCreditLimit) { mutableStateOf(config.monthlyCreditLimit.toString()) }
    var lowThresholdPct by remember(config.lowCreditThresholdPercent) { mutableIntStateOf(config.lowCreditThresholdPercent) }
    var lowAlertsEnabled by remember(config.lowCreditAlertsEnabled) { mutableStateOf(config.lowCreditAlertsEnabled) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            DeadlineNotificationHelper.showImmediateNotification(
                context = context,
                notificationId = PreferencesRepository.LOW_CREDIT_NOTIFICATION_ID,
                title = "Low Gemini AI Credits Alert",
                body = "Daily remaining: ${config.remainingDailyCredits}/${config.dailyCreditLimit} credits • Cycle remaining: ${config.remainingMonthlyCredits}/${config.monthlyCreditLimit}."
            )
            scope.launch { snackbarHostState.showSnackbar("Low-credit alert notification sent!") }
        } else {
            scope.launch { snackbarHostState.showSnackbar("Notification permission denied") }
        }
    }

    val dailySeries = remember(config.dailyUsageMap) { config.lastSevenDaysSeries() }
    val cycleUtilization = if (config.monthlyCreditLimit > 0) {
        (config.totalCreditsUsed.toFloat() / config.monthlyCreditLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedCycleUtilization by animateFloatAsState(
        targetValue = cycleUtilization,
        label = "cycle_utilization"
    )
    val utilizationColor = when {
        config.isLimitReached -> CrimsonUrgent
        config.isLowCredit -> GoldStreak
        else -> EmeraldSuccess
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("gemini_api_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Settings"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Gemini API Key & Credits",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Key Vault, Daily Usage & Quota Alerts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showInstructionsDialog = true },
                        modifier = Modifier.testTag("gemini_instructions_topbar_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = "Gemini API Key Setup Instructions",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 52.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
            ) {
                // 1. Low Credit Alert Banner (shown whenever credits are low or exhausted)
                if (config.isLowCredit || config.isLimitReached) {
                    item {
                        val isExhausted = config.isLimitReached
                        val alertColor = if (isExhausted) CrimsonUrgent else GoldStreak
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = alertColor.copy(alpha = 0.13f),
                            border = BorderStroke(1.dp, alertColor.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("low_credit_alert_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Low credit warning",
                                    tint = alertColor,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isExhausted) "Credit Limit Reached" else "Low Credit Alert Active",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = alertColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isExhausted) {
                                            "AI requests are paused until tomorrow or until you raise your credit limits below."
                                        } else {
                                            "Only ${config.remainingDailyCredits}/${config.dailyCreditLimit} daily credits and ${config.remainingMonthlyCredits}/${config.monthlyCreditLimit} cycle credits left."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Engine Status & Active Toggle Chip Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Custom Gemini Key Mode",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (config.customKeyActive && config.hasSavedKey) {
                                            "Routing AI requests through your personal Gemini key"
                                        } else {
                                            "Using built-in ASAP Cloud AI (Firebase AI Logic)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                // Active Toggle Chip
                                FilterChip(
                                    selected = config.customKeyActive && config.hasSavedKey,
                                    onClick = {
                                        if (!config.hasSavedKey) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Save your Gemini API key below first to activate.")
                                            }
                                        } else {
                                            val next = !config.customKeyActive
                                            scope.launch {
                                                prefsRepo.setCustomGeminiKeyActive(next)
                                                snackbarHostState.showSnackbar(
                                                    if (next) "Custom Gemini API key turned ACTIVE"
                                                    else "Switched back to built-in Cloud AI"
                                                )
                                            }
                                        }
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (config.customKeyActive && config.hasSavedKey) EmeraldSuccess
                                                    else MaterialTheme.colorScheme.outline
                                                )
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (config.customKeyActive && config.hasSavedKey) "Active" else "Inactive",
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldSuccess.copy(alpha = 0.16f),
                                        selectedLabelColor = EmeraldSuccess
                                    ),
                                    modifier = Modifier.testTag("gemini_active_toggle_chip")
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = if (config.hasSavedKey) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = if (config.hasSavedKey) "Stored Key (AES-256 Encrypted)" else "No Personal Key Saved",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = config.maskedKeyPreview,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (config.hasSavedKey) {
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    prefsRepo.clearGeminiApiKey()
                                                    apiKeyInput = ""
                                                    snackbarHostState.showSnackbar("Removed saved Gemini API key")
                                                }
                                            },
                                            modifier = Modifier.testTag("remove_gemini_key_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove saved API key",
                                                tint = CrimsonUrgent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Add / Verify Gemini API Key Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Key, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Configure Gemini API Key",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { showInstructionsDialog = true },
                                    modifier = Modifier.testTag("gemini_instructions_card_icon")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.HelpOutline,
                                        contentDescription = "Show setup instructions",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text("Gemini API Key (AIza...)") },
                                placeholder = { Text("Paste key from Google AI Studio") },
                                singleLine = true,
                                visualTransformation = if (revealInput) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { revealInput = !revealInput }) {
                                        Icon(
                                            imageVector = if (revealInput) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (revealInput) "Hide API key" else "Show API key"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input")
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    enabled = apiKeyInput.trim().length >= 16,
                                    onClick = {
                                        scope.launch {
                                            prefsRepo.saveGeminiApiKey(apiKeyInput.trim(), activateImmediately = true)
                                            apiKeyInput = ""
                                            snackbarHostState.showSnackbar("API key encrypted & activated!")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("save_gemini_key_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save & Activate")
                                }

                                FilledTonalButton(
                                    enabled = !verifyingKey && (apiKeyInput.trim().isNotEmpty() || config.hasSavedKey),
                                    onClick = {
                                        val keyToTest = apiKeyInput.trim().ifBlank { config.decryptedApiKey }
                                        verifyingKey = true
                                        scope.launch {
                                            val result = aiService.verifyCustomApiKey(keyToTest)
                                            verifyingKey = false
                                            snackbarHostState.showSnackbar(
                                                result.getOrElse { it.localizedMessage ?: "Verification failed" }
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("verify_gemini_key_button")
                                ) {
                                    if (verifyingKey) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                    } else {
                                        Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Verify")
                                }
                            }
                        }
                    }
                }

                // 4. Credits Used & 7-Day Daily Credits Column Graph
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.BarChart, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Daily Credits Analytics",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${config.totalRequestsCount} AI calls tracked this cycle",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { showResetConfirmDialog = true },
                                    modifier = Modifier.testTag("reset_credits_cycle_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset")
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MetricBadge(
                                    label = "Today Used",
                                    value = "${config.todayCreditsUsed}",
                                    accent = if (config.dailyRemainingPercent <= config.lowCreditThresholdPercent) CrimsonUrgent else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBadge(
                                    label = "Daily Left",
                                    value = "${config.remainingDailyCredits}",
                                    accent = EmeraldSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBadge(
                                    label = "Cycle Used",
                                    value = "${config.totalCreditsUsed}",
                                    accent = GoldStreak,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Monthly Cycle Quota",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${config.totalCreditsUsed} / ${config.monthlyCreditLimit} credits (${config.monthlyRemainingPercent}% left)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = utilizationColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedCycleUtilization },
                                    strokeCap = StrokeCap.Round,
                                    color = utilizationColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }

                            HorizontalDivider()

                            Text(
                                text = "Last 7 Days — Daily Credits Used (Column Graph)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )

                            DailyCreditsColumnChart(
                                points = dailySeries,
                                dailyLimit = config.dailyCreditLimit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_credits_column_chart")
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Credit weights: Answer Key Analysis = 5 cr  •  Timed Mock Test = 4 cr  •  AI Flashcards / Practice Set = 3 cr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // 5. Limits & Low Credit Alerts Controls Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Limits & Low-Credit Alerts",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Daily Limit Presets + Input
                            Text("Daily Credit Limit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                listOf(20, 50, 100, 250).forEach { preset ->
                                    FilterChip(
                                        selected = dailyLimitText.toIntOrNull() == preset,
                                        onClick = { dailyLimitText = preset.toString() },
                                        label = { Text("$preset/day") }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = dailyLimitText,
                                    onValueChange = { dailyLimitText = it.filter { ch -> ch.isDigit() }.take(5) },
                                    label = { Text("Daily Limit") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("daily_limit_input")
                                )
                                OutlinedTextField(
                                    value = monthlyLimitText,
                                    onValueChange = { monthlyLimitText = it.filter { ch -> ch.isDigit() }.take(6) },
                                    label = { Text("Cycle Limit") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("monthly_limit_input")
                                )
                            }

                            // Monthly Limit Presets
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                listOf(200, 500, 1000, 2500).forEach { preset ->
                                    FilterChip(
                                        selected = monthlyLimitText.toIntOrNull() == preset,
                                        onClick = { monthlyLimitText = preset.toString() },
                                        label = { Text("$preset/cycle") }
                                    )
                                }
                            }

                            HorizontalDivider()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Low Credit Push Alerts",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Alert automatically when remaining credits drop below $lowThresholdPct%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = lowAlertsEnabled,
                                    onCheckedChange = { lowAlertsEnabled = it },
                                    modifier = Modifier.testTag("low_credit_alert_switch")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Alert at:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                listOf(10, 20, 30, 40).forEach { pct ->
                                    FilterChip(
                                        selected = lowThresholdPct == pct,
                                        onClick = { lowThresholdPct = pct },
                                        label = { Text("≤ $pct%") }
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        val d = dailyLimitText.toIntOrNull() ?: 50
                                        val m = monthlyLimitText.toIntOrNull() ?: 500
                                        scope.launch {
                                            prefsRepo.updateGeminiCreditLimits(
                                                dailyLimit = d,
                                                monthlyLimit = m,
                                                lowThresholdPercent = lowThresholdPct,
                                                lowAlertsEnabled = lowAlertsEnabled
                                            )
                                            snackbarHostState.showSnackbar("Saved limits & low-credit alert settings!")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("save_credit_limits_button")
                                ) {
                                    Text("Save Limits")
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (!DeadlineNotificationHelper.hasNotificationPermission(context) &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            DeadlineNotificationHelper.showImmediateNotification(
                                                context = context,
                                                notificationId = PreferencesRepository.LOW_CREDIT_NOTIFICATION_ID,
                                                title = "Low Gemini AI Credits Alert",
                                                body = "Daily remaining: ${config.remainingDailyCredits}/${config.dailyCreditLimit} credits • Cycle remaining: ${config.remainingMonthlyCredits}/${config.monthlyCreditLimit}."
                                            )
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Test low-credit alert triggered!")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("test_low_credit_alert_button")
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test Alert")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Instructions Modal Dialog (triggered via ? icon in TopAppBar or Key card)
    if (showInstructionsDialog) {
        AlertDialog(
            onDismissRequest = { showInstructionsDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "How to Add Your Gemini API Key",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InstructionStep(
                        number = "1",
                        text = "Open Google AI Studio (aistudio.google.com/apikey) and sign in with your Google account."
                    )
                    InstructionStep(
                        number = "2",
                        text = "Tap \"Create API Key\", select or create a Google Cloud project, and copy your key starting with AIza..."
                    )
                    InstructionStep(
                        number = "3",
                        text = "Paste the key into ASAP and tap \"Save & Activate\". Your key is encrypted locally with AES-256-GCM."
                    )
                    InstructionStep(
                        number = "4",
                        text = "Use the Active chip at the top anytime to switch between your custom Gemini key and built-in ASAP Cloud AI."
                    )
                    InstructionStep(
                        number = "5",
                        text = "Set Daily and Cycle credit limits plus Low-Credit alerts to monitor daily usage on the column graph and protect your quota."
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showInstructionsDialog = false
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, "https://aistudio.google.com/apikey".toUri())
                            )
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Get API Key")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInstructionsDialog = false }) {
                    Text("Got It")
                }
            }
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset Credit Usage Counter?", fontWeight = FontWeight.Bold) },
            text = { Text("This resets the tracked daily column graph and cycle credit counter back to 0. Your saved API key and limits stay intact.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonUrgent),
                    onClick = {
                        showResetConfirmDialog = false
                        scope.launch {
                            prefsRepo.resetAiCreditUsage()
                            snackbarHostState.showSnackbar("Credit usage counter reset to 0")
                        }
                    }
                ) {
                    Text("Reset Counter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InstructionStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(22.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DailyCreditsColumnChart(
    points: List<DailyCreditPoint>,
    dailyLimit: Int,
    modifier: Modifier = Modifier
) {
    val maxData = points.maxOfOrNull { it.creditsUsed } ?: 0
    val scaleMax = maxOf(dailyLimit, maxData, 10).toFloat()

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = CyanSpark
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val limitLineColor = GoldStreak

    Column(modifier = modifier) {
        // Numeric credit values row directly above each column
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        ) {
            points.forEach { pt ->
                Text(
                    text = "${pt.creditsUsed}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = when {
                        pt.creditsUsed >= dailyLimit -> CrimsonUrgent
                        pt.isToday -> primaryColor
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (pt.isToday || pt.creditsUsed > 0) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Column Bar Chart Canvas with gridlines and Daily Limit dashed line
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .padding(horizontal = 4.dp)
        ) {
            val h = size.height
            val w = size.width

            // 4 subtle horizontal gridlines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.2f
                )
            }

            // Daily Limit dashed reference line
            val limitRatio = (dailyLimit.toFloat() / scaleMax).coerceIn(0f, 1f)
            val limitY = h - (limitRatio * h)
            drawLine(
                color = limitLineColor.copy(alpha = 0.85f),
                start = Offset(0f, limitY),
                end = Offset(w, limitY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            // Draw rounded vertical columns
            if (points.isNotEmpty()) {
                val slotWidth = w / points.size
                val barWidth = (slotWidth * 0.48f).coerceIn(14f, 44f)
                val corner = CornerRadius(10f, 10f)

                points.forEachIndexed { idx, pt ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val left = centerX - barWidth / 2f

                    // Track pillar background
                    drawRoundRect(
                        color = gridColor.copy(alpha = 0.35f),
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, h),
                        cornerRadius = corner
                    )

                    if (pt.creditsUsed > 0) {
                        val frac = (pt.creditsUsed.toFloat() / scaleMax).coerceIn(0.05f, 1f)
                        val barH = frac * h
                        val barColor = when {
                            pt.creditsUsed >= dailyLimit -> CrimsonUrgent
                            pt.creditsUsed >= (dailyLimit * 0.8f) -> GoldStreak
                            pt.isToday -> primaryColor
                            else -> secondaryColor
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, h - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Day labels row directly under each column
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pt.isToday) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (pt.isToday) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Compact legend row
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = primaryColor, label = "Today")
            ChartLegendDot(color = secondaryColor, label = "Past Days")
            ChartLegendDot(color = limitLineColor, label = "Limit ($dailyLimit/day)")
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
