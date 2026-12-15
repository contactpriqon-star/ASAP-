package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.onGoogleSignInClicked
import com.example.data.AsapRepository
import com.example.data.BillingCycle
import com.example.data.CloudPdfDocument
import com.example.data.GeminiApiConfig
import com.example.data.PdfVaultCategory
import com.example.data.PreferencesRepository
import com.example.data.SubscriptionPlanTier
import com.example.data.UserSubscription
import com.example.export.PdfAndReportExporter
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.AsapTheme
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class SubscriptionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferencesRepository = PreferencesRepository(applicationContext)
        val cloudRepository = AsapRepository(applicationContext)

        setContent {
            val themeMode by preferencesRepository.themeModeFlow
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val colorTheme by preferencesRepository.colorThemeFlow
                .collectAsStateWithLifecycle(initialValue = AppColorTheme.COBALT)
            val geminiConfig by preferencesRepository.geminiApiConfigFlow
                .collectAsStateWithLifecycle(initialValue = GeminiApiConfig())

            val authUserFlow = remember {
                callbackFlow<FirebaseUser?> {
                    val auth = Firebase.auth
                    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
                    auth.addAuthStateListener(listener)
                    trySend(auth.currentUser)
                    awaitClose { auth.removeAuthStateListener(listener) }
                }
            }
            val currentUser by authUserFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            val subscriptionFlow = remember(currentUser?.uid) {
                val uid = currentUser?.uid
                if (uid == null) flowOf(null)
                else cloudRepository.observeSubscription(uid).catch { emit(null) }
            }
            val subscription by subscriptionFlow.collectAsStateWithLifecycle(initialValue = null)

            val pdfVaultFlow = remember(currentUser?.uid) {
                val uid = currentUser?.uid
                if (uid == null) flowOf(emptyList())
                else cloudRepository.observeCloudPdfVault(uid).catch { emit(emptyList()) }
            }
            val pdfVaultDocs by pdfVaultFlow.collectAsStateWithLifecycle(initialValue = emptyList())

            AsapTheme(themeMode = themeMode, colorTheme = colorTheme) {
                SubscriptionAndVaultScreen(
                    currentUser = currentUser,
                    subscription = subscription,
                    pdfVaultDocs = pdfVaultDocs,
                    geminiConfig = geminiConfig,
                    cloudRepository = cloudRepository,
                    preferencesRepository = preferencesRepository,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, SubscriptionActivity::class.java)
    }
}

private data class PendingPdfUpload(
    val fileName: String,
    val bytes: ByteArray
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionAndVaultScreen(
    currentUser: FirebaseUser?,
    subscription: UserSubscription?,
    pdfVaultDocs: List<CloudPdfDocument>,
    geminiConfig: GeminiApiConfig,
    cloudRepository: AsapRepository,
    preferencesRepository: PreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isSignedIn = currentUser != null
    val activeTier = subscription?.tierEnum ?: SubscriptionPlanTier.FREE
    val activeCycle = subscription?.billingCycleEnum ?: BillingCycle.MONTHLY

    var selectedCycle by remember { mutableStateOf(activeCycle) }
    LaunchedEffect(activeCycle) {
        selectedCycle = activeCycle
    }

    var pendingPlanUpgrade by remember { mutableStateOf<SubscriptionPlanTier?>(null) }
    var isUpdatingPlan by remember { mutableStateOf(false) }

    var pendingPdfUpload by remember { mutableStateOf<PendingPdfUpload?>(null) }
    var uploadTitle by remember { mutableStateOf("") }
    var uploadExamName by remember { mutableStateOf("") }
    var uploadCategory by remember { mutableStateOf(PdfVaultCategory.ADMIT_CARD) }
    var isUploadingPdf by remember { mutableStateOf(false) }

    val computedVaultBytes = remember(pdfVaultDocs, subscription) {
        val docsSum = pdfVaultDocs.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        maxOf(docsSum, subscription?.pdfStorageUsedBytes ?: 0L)
    }
    val activeQuotaMb = subscription?.pdfStorageQuotaMb ?: activeTier.pdfStorageQuotaMb.toLong()
    val activeDailyLimit = subscription?.dailyAiCredits?.toInt() ?: activeTier.dailyAiCredits
    val activeMonthlyLimit = subscription?.monthlyAiCredits?.toInt() ?: activeTier.monthlyAiCredits

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryFileName(context, uri) ?: "Exam_Document.pdf"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read selected PDF.")
                    PendingPdfUpload(fileName = name, bytes = bytes)
                }
            }
            readResult.onSuccess { pending ->
                if (pending.bytes.isEmpty()) {
                    snackbarHostState.showSnackbar("Selected PDF file is empty.")
                } else if (pending.bytes.size > AsapRepository.MAX_SINGLE_PDF_BYTES) {
                    val kb = pending.bytes.size / 1024
                    snackbarHostState.showSnackbar(
                        "PDF is ${kb} KB. Per-document cloud limit is 512 KB — choose a compressed PDF."
                    )
                } else {
                    uploadTitle = pending.fileName.removeSuffix(".pdf").take(120)
                    uploadExamName = ""
                    uploadCategory = PdfVaultCategory.ADMIT_CARD
                    pendingPdfUpload = pending
                }
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to read PDF file")
            }
        }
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
                        modifier = Modifier.testTag("subscription_back_button")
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
                            text = "Subscription & Cloud Plan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Preloaded App AI • Firestore • PDF Vault",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = when (activeTier) {
                            SubscriptionPlanTier.SCHOLAR -> GoldStreak.copy(alpha = 0.2f)
                            SubscriptionPlanTier.PRO -> EmeraldSuccess.copy(alpha = 0.18f)
                            SubscriptionPlanTier.FREE -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = activeTier.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (activeTier) {
                                SubscriptionPlanTier.SCHOLAR -> GoldStreak
                                SubscriptionPlanTier.PRO -> EmeraldSuccess
                                SubscriptionPlanTier.FREE -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                // 1. Guest Sign-In Gate Banner (when not signed in with Google)
                if (!isSignedIn) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Google Sign-In Required for Cloud Plans",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text(
                                    text = "Guest Mode saves data on-device in Room SQLite. Sign in with Google to activate Firestore Cloud Sync, Cloud PDF Vault storage, and Pro/Scholar preloaded AI credits.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Button(
                                    onClick = {
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Signed in! Cloud Subscription & PDF Vault unlocked.")
                                                }
                                            },
                                            onAuthError = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            },
                                            scope = scope,
                                            onAuthCancelled = { }
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("subscription_google_signin_button")
                                ) {
                                    Text("Sign in with Google")
                                }
                            }
                        }
                    }
                }

                // 2. Active Plan & Preloaded App AI Summary Hero Card
                item {
                    ActivePlanOverviewCard(
                        isSignedIn = isSignedIn,
                        activeTier = activeTier,
                        subscription = subscription,
                        geminiConfig = geminiConfig,
                        activeDailyLimit = activeDailyLimit,
                        activeMonthlyLimit = activeMonthlyLimit,
                        activeQuotaMb = activeQuotaMb,
                        usedPdfBytes = computedVaultBytes,
                        pdfCount = pdfVaultDocs.size,
                        onSwitchToPreloadedAi = {
                            scope.launch {
                                preferencesRepository.setCustomGeminiKeyActive(false)
                                snackbarHostState.showSnackbar("Switched to Preloaded App AI Engine!")
                            }
                        }
                    )
                }

                // 3. Billing Cycle Toggle & Plan Tiers Header
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Choose Your Plan",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "Every signed-in plan includes our preloaded App AI engine (Firebase AI Logic + App Check) — zero personal API key required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            BillingCycle.entries.forEachIndexed { idx, cycle ->
                                SegmentedButton(
                                    selected = selectedCycle == cycle,
                                    onClick = { selectedCycle = cycle },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = BillingCycle.entries.size
                                    ),
                                    modifier = Modifier.testTag("billing_cycle_${cycle.name.lowercase()}")
                                ) {
                                    Text(cycle.label)
                                }
                            }
                        }
                    }
                }

                // 4. Plan Cards (FREE, PRO, SCHOLAR)
                items(SubscriptionPlanTier.entries, key = { it.name }) { tier ->
                    val isCurrent = isSignedIn && activeTier == tier && (tier == SubscriptionPlanTier.FREE || activeCycle == selectedCycle)
                    SubscriptionTierCard(
                        tier = tier,
                        billingCycle = selectedCycle,
                        isCurrentPlan = isCurrent,
                        isSignedIn = isSignedIn,
                        isBusy = isUpdatingPlan,
                        onSelectTier = {
                            if (!isSignedIn) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Sign in with Google above to activate cloud plans.")
                                }
                            } else {
                                pendingPlanUpgrade = tier
                            }
                        }
                    )
                }

                // 5. Cloud PDF Storage Vault Section
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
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
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Cloud PDF Vault",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${pdfVaultDocs.size} PDF(s) • ${formatBytes(computedVaultBytes)} of ${formatQuotaMb(activeQuotaMb)} used",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Store admit cards, question papers, answer keys, and result reports in your private Firestore cloud vault so they sync across devices. (Up to 512 KB per PDF.)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = {
                                    if (!isSignedIn) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Sign in with Google to upload PDFs to Cloud Vault.")
                                        }
                                    } else {
                                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                    }
                                },
                                enabled = !isUploadingPdf,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upload_cloud_pdf_button")
                            ) {
                                if (isUploadingPdf) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.CloudUpload, null, Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(if (isUploadingPdf) "Uploading PDF..." else "Upload PDF to Cloud Vault")
                            }

                            if (pdfVaultDocs.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isSignedIn) {
                                            "No cloud PDFs uploaded yet. Tap above to back up your first admit card or answer key."
                                        } else {
                                            "Sign in with Google to view and upload PDFs in your private cloud vault."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    pdfVaultDocs.forEach { doc ->
                                        CloudPdfRow(
                                            doc = doc,
                                            onOpen = {
                                                scope.launch {
                                                    val openRes = withContext(Dispatchers.IO) {
                                                        runCatching {
                                                            val bytes = Base64.decode(doc.payloadBase64, Base64.DEFAULT)
                                                            val exportDir = File(context.cacheDir, "exports")
                                                            if (!exportDir.exists()) exportDir.mkdirs()
                                                            val safeName = doc.title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(50)
                                                            val outFile = File(exportDir, "cloud_${safeName}_${doc.id.take(6)}.pdf")
                                                            FileOutputStream(outFile).use { it.write(bytes) }
                                                            outFile
                                                        }
                                                    }
                                                    openRes.onSuccess { file ->
                                                        PdfAndReportExporter.openPdfFile(context, file)
                                                    }.onFailure { err ->
                                                        snackbarHostState.showSnackbar(
                                                            err.localizedMessage ?: "Unable to open PDF"
                                                        )
                                                    }
                                                }
                                            },
                                            onDelete = {
                                                scope.launch {
                                                    cloudRepository.deleteCloudPdfDocument(
                                                        pdfId = doc.id,
                                                        sizeBytes = doc.sizeBytes,
                                                        currentUsedBytes = computedVaultBytes
                                                    ).onSuccess {
                                                        snackbarHostState.showSnackbar("Removed \"${doc.title}\" from cloud vault")
                                                    }.onFailure { err ->
                                                        snackbarHostState.showSnackbar(
                                                            err.localizedMessage ?: "Failed to delete PDF"
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Plan Activation Confirmation Dialog
    val targetTier = pendingPlanUpgrade
    if (targetTier != null) {
        val priceText = if (selectedCycle == BillingCycle.YEARLY) {
            targetTier.yearlyPriceLabel
        } else {
            targetTier.monthlyPriceLabel
        }
        AlertDialog(
            onDismissRequest = { if (!isUpdatingPlan) pendingPlanUpgrade = null },
            icon = { Icon(Icons.Rounded.WorkspacePremium, contentDescription = null) },
            title = { Text("Activate ${targetTier.displayName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "$priceText (${selectedCycle.label})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• Preloaded App AI Engine: ${targetTier.dailyAiCredits} credits/day & ${targetTier.monthlyAiCredits} credits/month (zero API key setup)\n• Cloud PDF Vault Quota: ${formatQuotaMb(targetTier.pdfStorageQuotaMb.toLong())}\n• Cloud Firestore Sync: ${targetTier.maxCloudFormsLabel}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Your cloud subscription profile & preloaded AI quotas will sync immediately across your signed-in Google account.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUpdatingPlan,
                    onClick = {
                        isUpdatingPlan = true
                        scope.launch {
                            val result = cloudRepository.upsertSubscriptionPlan(
                                tier = targetTier,
                                billingCycle = selectedCycle,
                                pdfStorageUsedBytes = computedVaultBytes
                            )
                            result.onSuccess {
                                preferencesRepository.updateGeminiCreditLimits(
                                    dailyLimit = targetTier.dailyAiCredits,
                                    monthlyLimit = targetTier.monthlyAiCredits,
                                    lowThresholdPercent = geminiConfig.lowCreditThresholdPercent,
                                    lowAlertsEnabled = geminiConfig.lowCreditAlertsEnabled
                                )
                                preferencesRepository.setCustomGeminiKeyActive(false)
                                pendingPlanUpgrade = null
                                snackbarHostState.showSnackbar(
                                    "${targetTier.displayName} activated with Preloaded App AI (${targetTier.dailyAiCredits}/day)!"
                                )
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    err.localizedMessage ?: "Failed to update subscription plan"
                                )
                            }
                            isUpdatingPlan = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_activate_plan_button")
                ) {
                    Text(if (isUpdatingPlan) "Activating..." else "Confirm Plan")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUpdatingPlan,
                    onClick = { pendingPlanUpgrade = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // PDF Upload Metadata Dialog
    val uploadPending = pendingPdfUpload
    if (uploadPending != null) {
        AlertDialog(
            onDismissRequest = { if (!isUploadingPdf) pendingPdfUpload = null },
            icon = { Icon(Icons.Rounded.CloudUpload, contentDescription = null) },
            title = { Text("Save PDF to Cloud Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "File: ${uploadPending.fileName} (${formatBytes(uploadPending.bytes.size.toLong())})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = uploadTitle,
                        onValueChange = { uploadTitle = it.take(160) },
                        label = { Text("Document Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = uploadExamName,
                        onValueChange = { uploadExamName = it.take(120) },
                        label = { Text("Exam Name (Optional)") },
                        placeholder = { Text("e.g., UPSC CSE 2026 / GATE CS") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        PdfVaultCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = uploadCategory == cat,
                                onClick = { uploadCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUploadingPdf && uploadTitle.isNotBlank(),
                    onClick = {
                        isUploadingPdf = true
                        scope.launch {
                            val res = cloudRepository.uploadCloudPdfDocument(
                                title = uploadTitle.trim(),
                                category = uploadCategory,
                                examName = uploadExamName.trim(),
                                pdfBytes = uploadPending.bytes,
                                currentQuotaMb = activeQuotaMb,
                                currentUsedBytes = computedVaultBytes
                            )
                            res.onSuccess {
                                pendingPdfUpload = null
                                snackbarHostState.showSnackbar("Uploaded \"${uploadTitle.trim()}\" to Cloud PDF Vault!")
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    err.localizedMessage ?: "PDF upload failed"
                                )
                            }
                            isUploadingPdf = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_upload_pdf_button")
                ) {
                    Text(if (isUploadingPdf) "Uploading..." else "Save to Cloud")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUploadingPdf,
                    onClick = { pendingPdfUpload = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ActivePlanOverviewCard(
    isSignedIn: Boolean,
    activeTier: SubscriptionPlanTier,
    subscription: UserSubscription?,
    geminiConfig: GeminiApiConfig,
    activeDailyLimit: Int,
    activeMonthlyLimit: Int,
    activeQuotaMb: Long,
    usedPdfBytes: Long,
    pdfCount: Int,
    onSwitchToPreloadedAi: () -> Unit
) {
    val isPreloadedActive = !(geminiConfig.customKeyActive && geminiConfig.hasSavedKey)
    val dailyFraction = if (activeDailyLimit > 0) {
        (geminiConfig.todayCreditsUsed.toFloat() / activeDailyLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val quotaBytes = (activeQuotaMb.coerceAtLeast(10L) * 1024L * 1024L).toFloat()
    val storageFraction = (usedPdfBytes.toFloat() / quotaBytes).coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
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
                        text = if (isSignedIn) "CURRENT CLOUD PLAN" else "GUEST LOCAL PLAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                    Text(
                        text = activeTier.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (subscription != null && subscription.renewAtEpochMs > 0L) {
                        Text(
                            text = "${subscription.billingCycleEnum.label} • Renews ${formatShortDate(subscription.renewAtEpochMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    } else {
                        Text(
                            text = activeTier.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (activeTier == SubscriptionPlanTier.FREE) Icons.Rounded.CloudDone else Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            // Preloaded App AI Engine status banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isPreloadedActive) EmeraldSuccess else GoldStreak,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isPreloadedActive) {
                                    "Preloaded App AI Key: ACTIVE"
                                } else {
                                    "Custom Personal API Key Active"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isPreloadedActive) {
                                    "Powered by Firebase AI Logic • No manual key needed"
                                } else {
                                    "Tap switch to use your plan's preloaded App AI engine"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!isPreloadedActive) {
                        FilledTonalButton(
                            onClick = onSwitchToPreloadedAi,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Use App AI", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Usage Meters
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Preloaded AI Credits Today",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${geminiConfig.todayCreditsUsed} / $activeDailyLimit (Cycle: $activeMonthlyLimit)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                LinearProgressIndicator(
                    progress = { dailyFraction },
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Spacer(Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Cloud PDF Vault ($pdfCount file${if (pdfCount == 1) "" else "s"})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${formatBytes(usedPdfBytes)} / ${formatQuotaMb(activeQuotaMb)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                LinearProgressIndicator(
                    progress = { storageFraction },
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
private fun SubscriptionTierCard(
    tier: SubscriptionPlanTier,
    billingCycle: BillingCycle,
    isCurrentPlan: Boolean,
    isSignedIn: Boolean,
    isBusy: Boolean,
    onSelectTier: () -> Unit
) {
    val isPopular = tier == SubscriptionPlanTier.PRO
    val priceText = if (billingCycle == BillingCycle.YEARLY) tier.yearlyPriceLabel else tier.monthlyPriceLabel

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isCurrentPlan || isPopular) 2.dp else 1.dp,
            color = when {
                isCurrentPlan -> EmeraldSuccess
                isPopular -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isPopular) 4.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plan_card_${tier.name.lowercase()}")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tier.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (isPopular) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "POPULAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isCurrentPlan) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EmeraldSuccess.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = tier.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = priceText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            PlanPerkRow("Preloaded App AI: ${tier.dailyAiCredits} credits/day • ${tier.monthlyAiCredits} / month")
            PlanPerkRow("Cloud PDF Vault: ${formatQuotaMb(tier.pdfStorageQuotaMb.toLong())} secure Firestore storage")
            PlanPerkRow("Cloud Database: ${tier.maxCloudFormsLabel}")
            PlanPerkRow(
                if (tier == SubscriptionPlanTier.FREE) {
                    "Offline cache, deadline alerts & basic PDF export"
                } else {
                    "Multi-device Firestore sync, AI mock/flashcard boosts & priority PDF exports"
                }
            )

            Spacer(Modifier.height(2.dp))

            if (isCurrentPlan) {
                FilledTonalButton(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Current Active Plan")
                }
            } else if (isPopular || tier == SubscriptionPlanTier.SCHOLAR) {
                Button(
                    onClick = onSelectTier,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("select_plan_${tier.name.lowercase()}")
                ) {
                    Icon(Icons.Rounded.Bolt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (!isSignedIn) "Sign in to Activate ${tier.displayName}"
                        else "Activate ${tier.displayName}"
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onSelectTier,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("select_plan_${tier.name.lowercase()}")
                ) {
                    Text(if (!isSignedIn) "Included Free" else "Switch to Starter Free")
                }
            }
        }
    }
}

@Composable
private fun PlanPerkRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = EmeraldSuccess,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CloudPdfRow(
    doc: CloudPdfDocument,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(doc.categoryEnum.label)
                    if (doc.examName.isNotBlank()) {
                        append(" • ")
                        append(doc.examName)
                    }
                    append(" • ")
                    append(formatBytes(doc.sizeBytes))
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onOpen,
                modifier = Modifier.testTag("open_cloud_pdf_${doc.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open PDF",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_cloud_pdf_${doc.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete PDF",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun queryFileName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}

private fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
        safe >= 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
        else -> "$safe B"
    }
}

private fun formatQuotaMb(mb: Long): String {
    return if (mb >= 1024L) {
        val gb = mb / 1024.0
        if (mb % 1024L == 0L) "${mb / 1024L} GB" else String.format(Locale.US, "%.1f GB", gb)
    } else {
        "$mb MB"
    }
}
