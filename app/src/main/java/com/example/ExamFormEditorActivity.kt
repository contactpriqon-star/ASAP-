package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ApplicationStatus
import com.example.data.ExamApplication
import com.example.data.ExamCategory
import com.example.data.PreferencesRepository
import com.example.security.CredentialVaultCrypto
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.AsapTheme
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ThemeMode

class ExamFormEditorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialApp = parseIntentExtras(intent)

        setContent {
            val prefsRepo = remember { PreferencesRepository(applicationContext) }
            val themeMode by prefsRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val colorTheme by prefsRepo.colorThemeFlow.collectAsStateWithLifecycle(initialValue = AppColorTheme.COBALT)

            AsapTheme(themeMode = themeMode, colorTheme = colorTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ExamFormEditorScreen(
                        initial = initialApp,
                        onBack = {
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        },
                        onSave = { updated ->
                            val resultIntent = Intent().apply {
                                writeApplicationExtras(this, updated)
                            }
                            setResult(Activity.RESULT_OK, resultIntent)
                            finish()
                        }
                    )
                }
            }
        }
    }

    companion object {
        private const val EXTRA_IS_EDIT = "extra_is_edit"
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_EXAM_NAME = "extra_exam_name"
        private const val EXTRA_CONDUCTING_BODY = "extra_conducting_body"
        private const val EXTRA_CATEGORY = "extra_category"
        private const val EXTRA_APP_NUMBER = "extra_app_number"
        private const val EXTRA_LOGIN_PASSWORD_ENC = "extra_login_password_enc"
        private const val EXTRA_PORTAL_URL = "extra_portal_url"
        private const val EXTRA_STATUS = "extra_status"
        private const val EXTRA_LAST_DATE_MS = "extra_last_date_ms"
        private const val EXTRA_ADMIT_DATE_MS = "extra_admit_date_ms"
        private const val EXTRA_EXAM_DATE_MS = "extra_exam_date_ms"
        private const val EXTRA_RESULT_DATE_MS = "extra_result_date_ms"
        private const val EXTRA_ANSWER_KEY_NOTES = "extra_answer_key_notes"
        private const val EXTRA_RESULT_SUMMARY = "extra_result_summary"
        private const val EXTRA_SCORE_OBTAINED = "extra_score_obtained"
        private const val EXTRA_TOTAL_MARKS = "extra_total_marks"
        private const val EXTRA_PERCENTILE = "extra_percentile"
        private const val EXTRA_Q_PAPER_TITLE = "extra_q_paper_title"
        private const val EXTRA_Q_PAPER_URI = "extra_q_paper_uri"
        private const val EXTRA_ADMIT_TITLE = "extra_admit_title"
        private const val EXTRA_ADMIT_URI = "extra_admit_uri"
        private const val EXTRA_NOTES = "extra_notes"
        private const val EXTRA_ALERTS_ENABLED = "extra_alerts_enabled"
        private const val EXTRA_CALENDAR_SYNCED = "extra_calendar_synced"

        fun createIntent(context: Context, initial: ExamApplication?): Intent {
            return Intent(context, ExamFormEditorActivity::class.java).apply {
                putExtra(EXTRA_IS_EDIT, initial != null)
                if (initial != null) {
                    writeApplicationExtras(this, initial)
                }
            }
        }

        fun parseResult(data: Intent?): ExamApplication? {
            if (data == null) return null
            val examName = data.getStringExtra(EXTRA_EXAM_NAME).orEmpty()
            if (examName.isBlank()) return null
            return readApplicationExtras(data)
        }

        private fun parseIntentExtras(intent: Intent?): ExamApplication? {
            if (intent == null || !intent.getBooleanExtra(EXTRA_IS_EDIT, false)) return null
            return readApplicationExtras(intent)
        }

        private fun writeApplicationExtras(intent: Intent, app: ExamApplication) {
            val encryptedPassword = CredentialVaultCrypto.encryptSecret(app.loginPassword).take(512)
            intent.putExtra(EXTRA_ID, app.id)
            intent.putExtra(EXTRA_EXAM_NAME, app.examName)
            intent.putExtra(EXTRA_CONDUCTING_BODY, app.conductingBody)
            intent.putExtra(EXTRA_CATEGORY, app.category)
            intent.putExtra(EXTRA_APP_NUMBER, app.applicationNumber)
            intent.putExtra(EXTRA_LOGIN_PASSWORD_ENC, encryptedPassword)
            intent.putExtra(EXTRA_PORTAL_URL, app.portalUrl)
            intent.putExtra(EXTRA_STATUS, app.status)
            intent.putExtra(EXTRA_LAST_DATE_MS, app.lastDateEpochMs)
            intent.putExtra(EXTRA_ADMIT_DATE_MS, app.admitCardDateEpochMs)
            intent.putExtra(EXTRA_EXAM_DATE_MS, app.examDateEpochMs)
            intent.putExtra(EXTRA_RESULT_DATE_MS, app.resultDateEpochMs)
            intent.putExtra(EXTRA_ANSWER_KEY_NOTES, app.answerKeyNotes)
            intent.putExtra(EXTRA_RESULT_SUMMARY, app.resultSummary)
            intent.putExtra(EXTRA_SCORE_OBTAINED, app.scoreObtained)
            intent.putExtra(EXTRA_TOTAL_MARKS, app.totalMarks)
            intent.putExtra(EXTRA_PERCENTILE, app.percentile)
            intent.putExtra(EXTRA_Q_PAPER_TITLE, app.questionPaperTitle)
            intent.putExtra(EXTRA_Q_PAPER_URI, app.questionPaperUri)
            intent.putExtra(EXTRA_ADMIT_TITLE, app.admitCardTitle)
            intent.putExtra(EXTRA_ADMIT_URI, app.admitCardUri)
            intent.putExtra(EXTRA_NOTES, app.notes)
            intent.putExtra(EXTRA_ALERTS_ENABLED, app.alertsEnabled)
            intent.putExtra(EXTRA_CALENDAR_SYNCED, app.calendarSynced)
        }

        private fun readApplicationExtras(intent: Intent): ExamApplication {
            return ExamApplication(
                id = intent.getStringExtra(EXTRA_ID).orEmpty(),
                examName = intent.getStringExtra(EXTRA_EXAM_NAME).orEmpty(),
                conductingBody = intent.getStringExtra(EXTRA_CONDUCTING_BODY).orEmpty(),
                category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty().ifBlank { ExamCategory.UPSC.name },
                applicationNumber = intent.getStringExtra(EXTRA_APP_NUMBER).orEmpty(),
                loginPassword = intent.getStringExtra(EXTRA_LOGIN_PASSWORD_ENC).orEmpty(),
                portalUrl = intent.getStringExtra(EXTRA_PORTAL_URL).orEmpty(),
                status = intent.getStringExtra(EXTRA_STATUS).orEmpty().ifBlank { ApplicationStatus.APPLIED.name },
                lastDateEpochMs = intent.getLongExtra(EXTRA_LAST_DATE_MS, 0L),
                admitCardDateEpochMs = intent.getLongExtra(EXTRA_ADMIT_DATE_MS, 0L),
                examDateEpochMs = intent.getLongExtra(EXTRA_EXAM_DATE_MS, 0L),
                resultDateEpochMs = intent.getLongExtra(EXTRA_RESULT_DATE_MS, 0L),
                answerKeyNotes = intent.getStringExtra(EXTRA_ANSWER_KEY_NOTES).orEmpty(),
                resultSummary = intent.getStringExtra(EXTRA_RESULT_SUMMARY).orEmpty(),
                scoreObtained = intent.getDoubleExtra(EXTRA_SCORE_OBTAINED, 0.0),
                totalMarks = intent.getDoubleExtra(EXTRA_TOTAL_MARKS, 100.0),
                percentile = intent.getDoubleExtra(EXTRA_PERCENTILE, 0.0),
                questionPaperTitle = intent.getStringExtra(EXTRA_Q_PAPER_TITLE).orEmpty(),
                questionPaperUri = intent.getStringExtra(EXTRA_Q_PAPER_URI).orEmpty(),
                admitCardTitle = intent.getStringExtra(EXTRA_ADMIT_TITLE).orEmpty(),
                admitCardUri = intent.getStringExtra(EXTRA_ADMIT_URI).orEmpty(),
                notes = intent.getStringExtra(EXTRA_NOTES).orEmpty(),
                alertsEnabled = intent.getBooleanExtra(EXTRA_ALERTS_ENABLED, true),
                calendarSynced = intent.getBooleanExtra(EXTRA_CALENDAR_SYNCED, false)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamFormEditorScreen(
    initial: ExamApplication?,
    onBack: () -> Unit,
    onSave: (ExamApplication) -> Unit
) {
    val context = LocalContext.current

    var examName by remember { mutableStateOf(initial?.examName ?: "") }
    var conductingBody by remember { mutableStateOf(initial?.conductingBody ?: "") }
    var category by remember { mutableStateOf(initial?.categoryEnum ?: ExamCategory.UPSC) }
    var applicationNumber by remember { mutableStateOf(initial?.applicationNumber ?: "") }
    var loginPassword by remember {
        mutableStateOf(
            CredentialVaultCrypto.decryptSecret(initial?.loginPassword ?: "")
                .takeIf { it != "[Locked on another device]" } ?: ""
        )
    }
    var showPassword by remember { mutableStateOf(false) }
    var portalUrl by remember { mutableStateOf(initial?.portalUrl ?: "") }
    var status by remember { mutableStateOf(initial?.statusEnum ?: ApplicationStatus.APPLIED) }
    var lastDateMs by remember { mutableLongStateOf(initial?.lastDateEpochMs ?: 0L) }
    var admitCardDateMs by remember { mutableLongStateOf(initial?.admitCardDateEpochMs ?: 0L) }
    var examDateMs by remember { mutableLongStateOf(initial?.examDateEpochMs ?: 0L) }
    var resultDateMs by remember { mutableLongStateOf(initial?.resultDateEpochMs ?: 0L) }
    var answerKeyNotes by remember { mutableStateOf(initial?.answerKeyNotes ?: "") }
    var resultSummary by remember { mutableStateOf(initial?.resultSummary ?: "") }
    var scoreText by remember { mutableStateOf(if ((initial?.scoreObtained ?: 0.0) != 0.0) initial?.scoreObtained.toString() else "") }
    var totalMarksText by remember { mutableStateOf(if ((initial?.totalMarks ?: 100.0) > 0) (initial?.totalMarks ?: 100.0).toString() else "100") }
    var percentileText by remember { mutableStateOf(if ((initial?.percentile ?: 0.0) > 0) initial?.percentile.toString() else "") }
    var questionPaperTitle by remember { mutableStateOf(initial?.questionPaperTitle ?: "") }
    var questionPaperUri by remember { mutableStateOf(initial?.questionPaperUri ?: "") }
    var admitCardTitle by remember { mutableStateOf(initial?.admitCardTitle ?: "") }
    var admitCardUri by remember { mutableStateOf(initial?.admitCardUri ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var alertsEnabled by remember { mutableStateOf(initial?.alertsEnabled ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var activeDatePickerTarget by remember { mutableStateOf<String?>(null) }

    val questionPdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) { }
            questionPaperUri = uri.toString()
            questionPaperTitle = uri.lastPathSegment?.substringAfterLast('/') ?: "Question_Paper.pdf"
        }
    }

    val admitPdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) { }
            admitCardUri = uri.toString()
            admitCardTitle = uri.lastPathSegment?.substringAfterLast('/') ?: "Admit_Card.pdf"
        }
    }

    val attemptSave: () -> Unit = {
        if (examName.trim().isEmpty()) {
            validationError = "Please enter the exam name."
        } else {
            val trimmedPortal = portalUrl.trim()
            val safePortal = if (trimmedPortal.isNotEmpty()) {
                val normalized = if (!trimmedPortal.contains("://") && trimmedPortal.contains(".")) {
                    "https://$trimmedPortal"
                } else {
                    trimmedPortal
                }
                if (!CredentialVaultCrypto.isSafeWebUrl(normalized)) {
                    validationError = "Portal URL must be a valid public https:// or http:// address."
                    null
                } else {
                    normalized
                }
            } else {
                ""
            }

            if (safePortal != null) {
                onSave(
                    ExamApplication(
                        id = initial?.id ?: "",
                        examName = examName.trim(),
                        conductingBody = conductingBody.trim(),
                        category = category.name,
                        applicationNumber = applicationNumber.trim(),
                        loginPassword = loginPassword.trim(),
                        portalUrl = safePortal,
                        status = status.name,
                        lastDateEpochMs = lastDateMs,
                        admitCardDateEpochMs = admitCardDateMs,
                        examDateEpochMs = examDateMs,
                        resultDateEpochMs = resultDateMs,
                        answerKeyNotes = answerKeyNotes.trim(),
                        resultSummary = resultSummary.trim(),
                        scoreObtained = scoreText.toDoubleOrNull() ?: 0.0,
                        totalMarks = totalMarksText.toDoubleOrNull() ?: 100.0,
                        percentile = percentileText.toDoubleOrNull() ?: 0.0,
                        questionPaperTitle = questionPaperTitle,
                        questionPaperUri = questionPaperUri,
                        admitCardTitle = admitCardTitle,
                        admitCardUri = admitCardUri,
                        notes = notes.trim(),
                        alertsEnabled = alertsEnabled,
                        calendarSynced = initial?.calendarSynced ?: false
                    )
                )
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("exam_form_back_button")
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
                            text = if (initial == null) "Save Applied Exam Form" else "Edit Exam Form",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (initial != null && initial.examName.isNotBlank()) {
                            Text(
                                text = initial.examName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = attemptSave,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("top_save_application_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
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
                .imePadding()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                // Section 1: Exam Details & Pipeline Status
                EditorSectionCard(
                    icon = Icons.Rounded.School,
                    title = "Exam Details"
                ) {
                    OutlinedTextField(
                        value = examName,
                        onValueChange = { examName = it; validationError = null },
                        label = { Text("Exam Name *") },
                        placeholder = { Text("e.g., GATE CS 2027, UPSC CSE, SSC CGL") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("form_exam_name_input")
                    )

                    OutlinedTextField(
                        value = conductingBody,
                        onValueChange = { conductingBody = it },
                        label = { Text("Conducting Body") },
                        placeholder = { Text("e.g., NTA, UPSC, SSC, IBPS") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        ExamCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }

                    Text("Application Status", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        ApplicationStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }

                // Section 2: Encrypted Credential Vault
                EditorSectionCard(
                    icon = Icons.Rounded.Lock,
                    title = "Credentials & Official Portal"
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldSuccess.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Passwords are encrypted with AES-256-GCM before saving so you never forget your login details.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = applicationNumber,
                        onValueChange = { applicationNumber = it },
                        label = { Text("Application / Registration ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("form_app_id_input")
                    )

                    OutlinedTextField(
                        value = loginPassword,
                        onValueChange = { loginPassword = it },
                        label = { Text("Portal Password (AES-256 Encrypted)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("form_password_input")
                    )

                    OutlinedTextField(
                        value = portalUrl,
                        onValueChange = { portalUrl = it; validationError = null },
                        label = { Text("Official Portal URL (https://...)") },
                        leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Section 3: Key Dates & Automatic Push Alerts
                EditorSectionCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Deadlines & Automatic Alerts"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        DatePickerFieldTile(
                            label = "Last Date",
                            epochMs = lastDateMs,
                            onPick = { activeDatePickerTarget = "LAST" },
                            onClear = { lastDateMs = 0L },
                            modifier = Modifier.weight(1f)
                        )
                        DatePickerFieldTile(
                            label = "Admit Card",
                            epochMs = admitCardDateMs,
                            onPick = { activeDatePickerTarget = "ADMIT" },
                            onClear = { admitCardDateMs = 0L },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        DatePickerFieldTile(
                            label = "Exam Day",
                            epochMs = examDateMs,
                            onPick = { activeDatePickerTarget = "EXAM" },
                            onClear = { examDateMs = 0L },
                            modifier = Modifier.weight(1f)
                        )
                        DatePickerFieldTile(
                            label = "Result Date",
                            epochMs = resultDateMs,
                            onPick = { activeDatePickerTarget = "RESULT" },
                            onClear = { resultDateMs = 0L },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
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
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Automatic Deadline Alerts",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Schedules 7-day, 24-hour & 2-hour alerts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(checked = alertsEnabled, onCheckedChange = { alertsEnabled = it })
                        }
                    }
                }

                // Section 4: PDF Attachments
                EditorSectionCard(
                    icon = Icons.Rounded.AttachFile,
                    title = "Question Paper & Admit Card PDFs"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { questionPdfPicker.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (questionPaperTitle.isBlank()) "Questions PDF" else questionPaperTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = { admitPdfPicker.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (admitCardTitle.isBlank()) "Admit PDF" else admitCardTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Section 5: Scores, Answer Key & Notes
                EditorSectionCard(
                    icon = Icons.Rounded.Grade,
                    title = "Scores, Answer Key & Prep Notes"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = scoreText,
                            onValueChange = { scoreText = it },
                            label = { Text("Score") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = totalMarksText,
                            onValueChange = { totalMarksText = it },
                            label = { Text("Total") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = percentileText,
                            onValueChange = { percentileText = it },
                            label = { Text("%ile") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = answerKeyNotes,
                        onValueChange = { answerKeyNotes = it },
                        label = { Text("Saved Answer Key / Link") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = resultSummary,
                        onValueChange = { resultSummary = it },
                        label = { Text("Result Summary / Rank") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Prep Notes") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Bottom Save CTA
                Button(
                    onClick = attemptSave,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_application_confirm_button")
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (initial == null) "Save Exam Form" else "Update Exam Form",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (activeDatePickerTarget != null) {
        val initialSelection = when (activeDatePickerTarget) {
            "LAST" -> lastDateMs.takeIf { it > 0 }
            "ADMIT" -> admitCardDateMs.takeIf { it > 0 }
            "EXAM" -> examDateMs.takeIf { it > 0 }
            else -> resultDateMs.takeIf { it > 0 }
        } ?: System.currentTimeMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialSelection)

        DatePickerDialog(
            onDismissRequest = { activeDatePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = pickerState.selectedDateMillis ?: 0L
                        when (activeDatePickerTarget) {
                            "LAST" -> lastDateMs = chosen
                            "ADMIT" -> admitCardDateMs = chosen
                            "EXAM" -> examDateMs = chosen
                            "RESULT" -> resultDateMs = chosen
                        }
                        activeDatePickerTarget = null
                    }
                ) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePickerTarget = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun EditorSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun DatePickerFieldTile(
    label: String,
    epochMs: Long,
    onPick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onPick,
        shape = RoundedCornerShape(14.dp),
        color = if (epochMs > 0L) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (epochMs > 0L) formatShortDate(epochMs) else "Tap to pick",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (epochMs > 0L) FontWeight.Bold else FontWeight.Medium,
                    color = if (epochMs > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (epochMs > 0L) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear $label",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
