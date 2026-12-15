package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.graphics.scale
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.UploadedAnswerKeyDocument
import com.example.data.AnswerKeyAnalysis
import com.example.data.ExamApplication
import com.example.data.FlashcardDeck
import com.example.export.PdfAndReportExporter
import com.example.firebase.UiState
import com.example.ui.components.AnimatedAccuracyRing
import com.example.ui.components.AnimatedOutcomeDistributionBar
import com.example.ui.components.AnimatedResultProgressBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricBadge
import com.example.ui.components.WeakTopicFlashcardsPanel
import com.example.ui.components.WeakTopicsProgressChartCard
import com.example.ui.components.analysisFlashcardTrackingKey
import com.example.ui.components.findLinkedWeakTopicDeck
import com.example.ui.components.formatShortDate
import com.example.ui.components.severityColor
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AiTaskState
import java.util.Locale

private const val MAX_UPLOAD_DOCUMENT_BYTES = 15 * 1024 * 1024 // 15 MB (safely under Gemini 20 MB inline limit)

@Composable
fun AiAnalyzerScreen(
    applicationsState: UiState<List<ExamApplication>>,
    analysesState: UiState<List<AnswerKeyAnalysis>>,
    flashcardDecksState: UiState<List<FlashcardDeck>>,
    aiTaskState: AiTaskState,
    generatingFlashcardsForAnalysisKey: String?,
    onRunAnalysis: (String, String, Double, Double, String, String, String, Bitmap?, UploadedAnswerKeyDocument?, Boolean) -> Unit,
    onGeneratePractice: (String, String, Int) -> Unit,
    onGenerateWeakTopicFlashcards: (AnswerKeyAnalysis) -> Unit,
    onToggleFlashcardMastered: (FlashcardDeck, Int, Boolean) -> Unit,
    onDeleteAnalysis: (String) -> Unit,
    onResetAiState: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val flashcardDecks = (flashcardDecksState as? UiState.Success)?.data.orEmpty()
    var activeStudyDeckId by remember { mutableStateOf<String?>(null) }

    val activeStudyDeck = remember(flashcardDecks, activeStudyDeckId) {
        flashcardDecks.firstOrNull { it.id == activeStudyDeckId }
    }
    if (activeStudyDeck != null && activeStudyDeck.cards.isNotEmpty()) {
        BackHandler { activeStudyDeckId = null }
        FlashcardStudyPlayer(
            deck = activeStudyDeck,
            onBack = { activeStudyDeckId = null },
            onToggleMastered = { idx, mastered ->
                onToggleFlashcardMastered(activeStudyDeck, idx, mastered)
            }
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Key Analyzer, 1 = Questions PDF, 2 = Saved Reports

    // Answer Key Analyzer form state
    val applications = (applicationsState as? UiState.Success)?.data.orEmpty()
    var linkedAppId by remember { mutableStateOf("") }
    var examTitle by remember { mutableStateOf("") }
    var positiveMarkText by remember { mutableStateOf("2.0") }
    var negativeMarkText by remember { mutableStateOf("0.5") }
    var questionContextText by remember { mutableStateOf("") }
    var userResponsesText by remember { mutableStateOf("") }
    var officialKeyText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedImageLabel by remember { mutableStateOf<String?>(null) }
    var attachedDocument by remember { mutableStateOf<UploadedAnswerKeyDocument?>(null) }
    var autoGenerateFlashcards by remember { mutableStateOf(true) }

    // Practice Questions PDF form state
    var practiceExamTitle by remember { mutableStateOf("UPSC / GATE Mock") }
    var practiceTopics by remember { mutableStateOf("Operating Systems, Polity Articles, Data Interpretation") }
    var practiceCount by remember { mutableIntStateOf(8) }

    // Selected Saved Report detail
    var selectedSavedReport by remember { mutableStateOf<AnswerKeyAnalysis?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.isMutableRequired = false
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                val scaled = if (bmp.width > 1280 || bmp.height > 1280) {
                    val ratio = 1280f / maxOf(bmp.width, bmp.height)
                    bmp.scale(
                        (bmp.width * ratio).toInt().coerceAtLeast(1),
                        (bmp.height * ratio).toInt().coerceAtLeast(1)
                    )
                } else bmp
                attachedBitmap = scaled
                attachedImageLabel = "OMR / Sheet Photo attached (${scaled.width}x${scaled.height})"
            } catch (_: Exception) {
                onShowMessage("Could not decode selected image")
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                var displayName = "AnswerKey"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            displayName = cursor.getString(idx) ?: displayName
                        }
                    }
                }

                when {
                    mime.startsWith("image/") -> {
                        val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            val src = ImageDecoder.createSource(context.contentResolver, uri)
                            ImageDecoder.decodeBitmap(src) { decoder, _, _ -> decoder.isMutableRequired = false }
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                        val scaled = if (bmp.width > 1280 || bmp.height > 1280) {
                            val ratio = 1280f / maxOf(bmp.width, bmp.height)
                            bmp.scale(
                                (bmp.width * ratio).toInt().coerceAtLeast(1),
                                (bmp.height * ratio).toInt().coerceAtLeast(1)
                            )
                        } else bmp
                        attachedBitmap = scaled
                        attachedImageLabel = "Key Image: $displayName (${scaled.width}x${scaled.height})"
                    }
                    mime.startsWith("text/") -> {
                        val contentText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                            it.readText()
                        }.orEmpty().trim()
                        if (contentText.isBlank()) {
                            onShowMessage("Selected text file is empty")
                        } else {
                            officialKeyText = if (officialKeyText.isBlank()) {
                                contentText.take(4000)
                            } else {
                                "$officialKeyText\n${contentText.take(4000)}"
                            }
                            if (examTitle.isBlank()) {
                                examTitle = displayName.substringBeforeLast('.').take(60)
                            }
                            onShowMessage("Loaded answer key text from $displayName")
                        }
                    }
                    else -> {
                        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        if (rawBytes == null || rawBytes.isEmpty()) {
                            onShowMessage("Could not read selected file")
                        } else if (rawBytes.size > MAX_UPLOAD_DOCUMENT_BYTES) {
                            onShowMessage("File exceeds 15 MB limit. Please upload a smaller PDF.")
                        } else {
                            attachedDocument = UploadedAnswerKeyDocument(
                                fileName = displayName,
                                mimeType = if (mime == "application/octet-stream") "application/pdf" else mime,
                                bytes = rawBytes
                            )
                            if (examTitle.isBlank()) {
                                examTitle = displayName.substringBeforeLast('.').take(60)
                            }
                            onShowMessage("Attached $displayName for Gemini AI scanning")
                        }
                    }
                }
            } catch (_: Exception) {
                onShowMessage("Unable to read selected answer key document")
            }
        }
    }

    fun pasteFromClipboard(onText: (String) -> Unit) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (text.isBlank()) {
            onShowMessage("Clipboard is empty")
        } else {
            onText(text)
            onShowMessage("Pasted from clipboard")
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Mode Switcher
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf("AI Key", "Quiz PDF", "Progress")
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = {
                            selectedTab = idx
                            selectedSavedReport = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("ai_tab_$idx")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        // Active AI Loading or Error banner
        when (aiTaskState) {
            is AiTaskState.Loading -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = aiTaskState.statusMessage,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            is AiTaskState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = aiTaskState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = onResetAiState) { Text("Dismiss") }
                        }
                    }
                }
            }
            else -> Unit
        }

        // TAB 0: AI ANSWER KEY ANALYZER
        if (selectedTab == 0) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Gemini Answer Key Analyzer",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Diagnose weak topics, wrong questions with solutions & generate PDF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (applications.isNotEmpty()) {
                            Text("Link to Saved Application (Optional)", style = MaterialTheme.typography.labelMedium)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                applications.forEach { app ->
                                    FilterChip(
                                        selected = linkedAppId == app.id,
                                        onClick = {
                                            if (linkedAppId == app.id) {
                                                linkedAppId = ""
                                            } else {
                                                linkedAppId = app.id
                                                if (examTitle.isBlank()) examTitle = app.examName
                                            }
                                        },
                                        label = { Text(app.examName.take(24)) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = examTitle,
                            onValueChange = { examTitle = it },
                            label = { Text("Exam / Mock Test Title *") },
                            placeholder = { Text("e.g., SSC CGL Tier-1 Shift 2 or GATE CS Mock 5") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ai_exam_title_input")
                        )

                        // Quick Marking Scheme Chips
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                "+2 / -0.5" to ("2.0" to "0.5"),
                                "+4 / -1" to ("4.0" to "1.0"),
                                "+1 / -0.25" to ("1.0" to "0.25"),
                                "+2 / -0.66" to ("2.0" to "0.66")
                            ).forEach { (label, pair) ->
                                FilterChip(
                                    selected = positiveMarkText == pair.first && negativeMarkText == pair.second,
                                    onClick = { positiveMarkText = pair.first; negativeMarkText = pair.second },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = positiveMarkText,
                                onValueChange = { positiveMarkText = it },
                                label = { Text("+ Correct") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = negativeMarkText,
                                onValueChange = { negativeMarkText = it },
                                label = { Text("- Wrong") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = questionContextText,
                            onValueChange = { questionContextText = it },
                            label = { Text("Questions / Topics Context (Optional)") },
                            placeholder = { Text("Paste questions or topic mapping, e.g. Q1(Polity): Art 356..., Q2(OS): Belady's anomaly...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = userResponsesText,
                            onValueChange = { userResponsesText = it },
                            label = { Text("Your Marked Answers (Paste or Scan)") },
                            placeholder = { Text("e.g. Q1:A, Q2:B, Q3:C, Q4:Skipped, Q5:D") },
                            trailingIcon = {
                                IconButton(onClick = { pasteFromClipboard { userResponsesText = it } }) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste marked answers")
                                }
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("ai_user_answers_input")
                        )

                        OutlinedTextField(
                            value = officialKeyText,
                            onValueChange = { officialKeyText = it },
                            label = { Text("Official Answer Key (Paste or Upload)") },
                            placeholder = { Text("e.g. Q1:A, Q2:D, Q3:C, Q4:B, Q5:A") },
                            trailingIcon = {
                                IconButton(onClick = { pasteFromClipboard { officialKeyText = it } }) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste official answer key")
                                }
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("ai_official_key_input")
                        )

                        // Upload Answer Key PDF/Text OR Scan OMR Photo
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    documentPickerLauncher.launch(
                                        arrayOf("application/pdf", "text/plain", "text/csv", "image/*")
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("upload_answer_key_file_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (attachedDocument == null) "Upload PDF / Key" else "Change File",
                                    maxLines = 1
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("scan_omr_photo_button")
                            ) {
                                Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (attachedBitmap == null) "Scan OMR Photo" else "Change Photo",
                                    maxLines = 1
                                )
                            }
                        }

                        val currentDoc = attachedDocument
                        if (currentDoc != null) {
                            val kb = (currentDoc.bytes.size / 1024).coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldSuccess.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Uploaded: ${currentDoc.fileName} (${kb} KB)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(
                                        onClick = { attachedDocument = null },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = "Remove uploaded file", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (attachedImageLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldSuccess.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Image, null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = attachedImageLabel ?: "",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(
                                        onClick = { attachedBitmap = null; attachedImageLabel = null },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = "Remove OMR photo", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                            border = BorderStroke(
                                1.dp,
                                if (autoGenerateFlashcards) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Style,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Auto-Generate Weak-Topic Flashcards",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Builds interactive 3D flip cards from mistakes automatically",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = autoGenerateFlashcards,
                                    onCheckedChange = { autoGenerateFlashcards = it },
                                    modifier = Modifier.testTag("auto_generate_flashcards_switch")
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (examTitle.isBlank()) {
                                    onShowMessage("Please enter an exam title first")
                                    return@Button
                                }
                                if (userResponsesText.isBlank() && officialKeyText.isBlank() && attachedBitmap == null && attachedDocument == null) {
                                    onShowMessage("Paste your answer key/responses, or upload a PDF/OMR photo to scan")
                                    return@Button
                                }
                                onRunAnalysis(
                                    examTitle.trim(),
                                    linkedAppId,
                                    positiveMarkText.toDoubleOrNull() ?: 2.0,
                                    negativeMarkText.toDoubleOrNull() ?: 0.5,
                                    userResponsesText.trim(),
                                    officialKeyText.trim(),
                                    questionContextText.trim(),
                                    attachedBitmap,
                                    attachedDocument,
                                    autoGenerateFlashcards
                                )
                            },
                            enabled = aiTaskState !is AiTaskState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("run_ai_analysis_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Scan & Highlight Weak Topics & Mistakes", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (aiTaskState is AiTaskState.AnalysisReady) {
                val linkedDeck = findLinkedWeakTopicDeck(
                    analysis = aiTaskState.analysis,
                    decks = flashcardDecks,
                    preferredDeckId = aiTaskState.autoGeneratedDeckId
                )
                val isGeneratingDeck = aiTaskState.isAutoGeneratingFlashcards ||
                    generatingFlashcardsForAnalysisKey == analysisFlashcardTrackingKey(aiTaskState.analysis)
                item {
                    AnalysisResultCard(
                        analysis = aiTaskState.analysis,
                        linkedFlashcardDeck = linkedDeck,
                        isGeneratingFlashcards = isGeneratingDeck,
                        flashcardError = aiTaskState.flashcardError,
                        onGenerateWeakTopicFlashcards = { onGenerateWeakTopicFlashcards(aiTaskState.analysis) },
                        onOpenFullStudyPlayer = { deck -> activeStudyDeckId = deck.id },
                        onToggleFlashcardMastered = onToggleFlashcardMastered,
                        onOpenAnalysisPdf = {
                            val file = PdfAndReportExporter.generateAnalysisPdf(context, aiTaskState.analysis)
                            PdfAndReportExporter.openPdfFile(context, file)
                            onShowMessage("Generated Wrong Questions & Weak Topics PDF!")
                        },
                        onOpenQuestionsPdf = {
                            val file = PdfAndReportExporter.generateQuestionsPdf(
                                context,
                                aiTaskState.analysis.examTitle,
                                aiTaskState.analysis.practiceQuestions
                            )
                            PdfAndReportExporter.openPdfFile(context, file)
                            onShowMessage("Generated Targeted Practice Questions PDF!")
                        },
                        onShareMarkdown = {
                            val file = PdfAndReportExporter.exportAnalysisMarkdown(context, aiTaskState.analysis)
                            PdfAndReportExporter.shareFile(context, file, "text/markdown", "Share Markdown Report")
                        }
                    )
                }
            }

            val savedAnalysesForChart = (analysesState as? UiState.Success)?.data.orEmpty()
            if (savedAnalysesForChart.isNotEmpty()) {
                item {
                    WeakTopicsProgressChartCard(analyses = savedAnalysesForChart)
                }
            }
        }

        // TAB 1: AI QUESTIONS PDF GENERATOR
        if (selectedTab == 1) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Practice Questions PDF Generator",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Generate exam-level MCQs with answer key & export printable PDF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = practiceExamTitle,
                            onValueChange = { practiceExamTitle = it },
                            label = { Text("Target Exam") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = practiceTopics,
                            onValueChange = { practiceTopics = it },
                            label = { Text("Weak Topics / Subjects to Drill") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 8, 12).forEach { cnt ->
                                FilterChip(
                                    selected = practiceCount == cnt,
                                    onClick = { practiceCount = cnt },
                                    label = { Text("$cnt Questions") }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (practiceExamTitle.isBlank() || practiceTopics.isBlank()) {
                                    onShowMessage("Enter both exam name and topics")
                                    return@Button
                                }
                                onGeneratePractice(practiceExamTitle.trim(), practiceTopics.trim(), practiceCount)
                            },
                            enabled = aiTaskState !is AiTaskState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_questions_pdf_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Practice Set with AI")
                        }
                    }
                }
            }

            if (aiTaskState is AiTaskState.PracticeReady) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = "${aiTaskState.questions.size} Questions Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Button(
                                    onClick = {
                                        val file = PdfAndReportExporter.generateQuestionsPdf(
                                            context,
                                            aiTaskState.title,
                                            aiTaskState.questions
                                        )
                                        PdfAndReportExporter.openPdfFile(context, file)
                                        onShowMessage("Questions PDF generated!")
                                    }
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export PDF")
                                }
                            }
                            aiTaskState.questions.forEachIndexed { idx, q ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Q${idx + 1} [${q.topic}]",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = q.questionText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        q.options.forEach { opt ->
                                            Text(text = opt, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Answer: ${q.correctAnswer} — ${q.explanation}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EmeraldSuccess
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TAB 2: SAVED ANALYSES HISTORY
        if (selectedTab == 2) {
            when (analysesState) {
                UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    EmptyStateCard(Icons.Rounded.Description, "Error loading reports", analysesState.message)
                }
                is UiState.Success -> {
                    val list = analysesState.data
                    val currentReport = selectedSavedReport
                    if (currentReport != null) {
                        item {
                            OutlinedButton(onClick = { selectedSavedReport = null }) {
                                Text("← All Saved Reports")
                            }
                        }
                        item {
                            val savedLinkedDeck = findLinkedWeakTopicDeck(
                                analysis = currentReport,
                                decks = flashcardDecks
                            )
                            val isGeneratingSaved =
                                generatingFlashcardsForAnalysisKey == analysisFlashcardTrackingKey(currentReport)
                            AnalysisResultCard(
                                analysis = currentReport,
                                linkedFlashcardDeck = savedLinkedDeck,
                                isGeneratingFlashcards = isGeneratingSaved,
                                flashcardError = null,
                                onGenerateWeakTopicFlashcards = { onGenerateWeakTopicFlashcards(currentReport) },
                                onOpenFullStudyPlayer = { deck -> activeStudyDeckId = deck.id },
                                onToggleFlashcardMastered = onToggleFlashcardMastered,
                                onOpenAnalysisPdf = {
                                    val file = PdfAndReportExporter.generateAnalysisPdf(context, currentReport)
                                    PdfAndReportExporter.openPdfFile(context, file)
                                },
                                onOpenQuestionsPdf = {
                                    val file = PdfAndReportExporter.generateQuestionsPdf(context, currentReport.examTitle, currentReport.practiceQuestions)
                                    PdfAndReportExporter.openPdfFile(context, file)
                                },
                                onShareMarkdown = {
                                    val file = PdfAndReportExporter.exportAnalysisMarkdown(context, currentReport)
                                    PdfAndReportExporter.shareFile(context, file, "text/markdown", "Share Markdown Report")
                                }
                            )
                        }
                    } else if (list.isEmpty()) {
                        item {
                            WeakTopicsProgressChartCard(analyses = emptyList())
                        }
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "No saved AI analyses yet",
                                subtitle = "Run an Answer Key Analysis to save your scorecard, weak topics, and wrong question explanations to Firestore."
                            )
                        }
                    } else {
                        item {
                            WeakTopicsProgressChartCard(analyses = list)
                        }
                        items(list, key = { it.id }) { report ->
                            Card(
                                onClick = { selectedSavedReport = report },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = report.examTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${formatShortDate(report.examDateEpochMs)} • Score ${String.format(Locale.US, "%.1f", report.scoreObtained)}/${String.format(Locale.US, "%.0f", report.maxScore)} • ${String.format(Locale.US, "%.1f%%", report.accuracyPercent)} accuracy",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${report.weakTopics.size} weak topics • ${report.wrongQuestions.size} wrong Qs",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val file = PdfAndReportExporter.generateAnalysisPdf(context, report)
                                            PdfAndReportExporter.openPdfFile(context, file)
                                        }
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF")
                                    }
                                    IconButton(onClick = { onDeleteAnalysis(report.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete report", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisResultCard(
    analysis: AnswerKeyAnalysis,
    linkedFlashcardDeck: FlashcardDeck?,
    isGeneratingFlashcards: Boolean,
    flashcardError: String?,
    onGenerateWeakTopicFlashcards: () -> Unit,
    onOpenFullStudyPlayer: (FlashcardDeck) -> Unit,
    onToggleFlashcardMastered: (FlashcardDeck, Int, Boolean) -> Unit,
    onOpenAnalysisPdf: () -> Unit,
    onOpenQuestionsPdf: () -> Unit,
    onShareMarkdown: () -> Unit
) {
    var highlightFilter by remember(analysis.id, analysis.examDateEpochMs) { mutableIntStateOf(0) } // 0=All, 1=Weak Topics, 2=Wrong Answers
    val accuracyColor = when {
        analysis.accuracyPercent >= 75.0 -> EmeraldSuccess
        analysis.accuracyPercent >= 45.0 -> GoldStreak
        else -> CrimsonUrgent
    }
    val highSeverityCount = analysis.weakTopics.count { it.severity.equals("HIGH", ignoreCase = true) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AI Answer Key Diagnostic",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = analysis.examTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Score: ${String.format(Locale.US, "%.2f / %.1f", analysis.scoreObtained, analysis.maxScore)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    AnimatedAccuracyRing(
                        accuracyPercent = analysis.accuracyPercent,
                        size = 82.dp,
                        strokeWidth = 7.dp,
                        accentColor = accuracyColor,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        animationKey = analysis.id.ifBlank { analysis.examDateEpochMs },
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }

            // Animated Correct / Wrong / Skipped distribution bar
            AnimatedOutcomeDistributionBar(
                correctCount = analysis.correctCount,
                wrongCount = analysis.wrongCount,
                skippedCount = analysis.unattemptedCount,
                height = 9.dp,
                animationKey = analysis.id.ifBlank { analysis.examDateEpochMs }
            )

            // Scorecard row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricBadge("Correct", analysis.correctCount.toString(), EmeraldSuccess, Modifier.weight(1f))
                MetricBadge("Incorrect", analysis.wrongCount.toString(), CrimsonUrgent, Modifier.weight(1f))
                MetricBadge("Weak Topics", analysis.weakTopics.size.toString(), GoldStreak, Modifier.weight(1f))
            }

            // Export Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                AssistChip(
                    onClick = onOpenAnalysisPdf,
                    label = { Text("Weak Topics & Mistakes PDF") },
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("export_analysis_pdf_chip")
                )
                if (analysis.practiceQuestions.isNotEmpty()) {
                    AssistChip(
                        onClick = onOpenQuestionsPdf,
                        label = { Text("Practice Sheet PDF") },
                        leadingIcon = { Icon(Icons.Rounded.Quiz, null, Modifier.size(16.dp)) }
                    )
                }
                AssistChip(
                    onClick = onShareMarkdown,
                    label = { Text("Share Markdown") },
                    leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(16.dp)) }
                )
            }

            Text(
                text = analysis.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Auto-Generated Interactive Weak-Topic Flashcards Panel
            WeakTopicFlashcardsPanel(
                analysis = analysis,
                linkedDeck = linkedFlashcardDeck,
                isGenerating = isGeneratingFlashcards,
                errorMessage = flashcardError,
                onGenerateOrRegenerate = onGenerateWeakTopicFlashcards,
                onOpenFullStudyPlayer = onOpenFullStudyPlayer,
                onToggleMastered = onToggleFlashcardMastered
            )

            // Spotlight filter chips for Weak Topics vs Incorrect Answers
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = highlightFilter == 0,
                    onClick = { highlightFilter = 0 },
                    label = { Text("All Highlights") }
                )
                FilterChip(
                    selected = highlightFilter == 1,
                    onClick = { highlightFilter = 1 },
                    label = { Text("Weak Topics (${analysis.weakTopics.size})") }
                )
                FilterChip(
                    selected = highlightFilter == 2,
                    onClick = { highlightFilter = 2 },
                    label = { Text("Incorrect Answers (${analysis.wrongQuestions.size})") }
                )
            }

            // Auto-Highlighted Weak Topics Diagnostic
            if (analysis.weakTopics.isNotEmpty() && highlightFilter != 2) {
                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Auto-Highlighted Weak Topics (${analysis.weakTopics.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (highSeverityCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = CrimsonUrgent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$highSeverityCount Critical",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonUrgent,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                analysis.weakTopics.forEachIndexed { idx, wt ->
                    val col = severityColor(wt.severity)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = col.copy(alpha = 0.09f),
                        border = BorderStroke(1.2.dp, col.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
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
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = col,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = wt.topic,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = col.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "${wt.severity} • ${String.format(Locale.US, "%.0f%%", wt.accuracyPercent)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = col,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            AnimatedResultProgressBar(
                                targetProgress = (wt.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f),
                                color = col,
                                height = 7.dp,
                                delayMs = 80 + idx * 65,
                                animationKey = "${analysis.id}_${wt.topic}_$idx"
                            )
                            if (wt.recommendation.isNotBlank()) {
                                Text(
                                    text = "Action Plan: ${wt.recommendation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Auto-Highlighted Incorrect Answers with Official Key Diff
            if (analysis.wrongQuestions.isNotEmpty() && highlightFilter != 1) {
                HorizontalDivider()
                Text(
                    text = "Highlighted Incorrect Answers (${analysis.wrongQuestions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                analysis.wrongQuestions.forEach { wq ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CrimsonUrgent.copy(alpha = 0.06f),
                        border = BorderStroke(1.2.dp, CrimsonUrgent.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "Q${wq.questionNumber} • ${wq.topic.ifBlank { "General" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = CrimsonUrgent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "INCORRECT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonUrgent,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (wq.questionText.isNotBlank()) {
                                Text(
                                    text = wq.questionText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CrimsonUrgent.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text(
                                            text = "YOUR ANSWER",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonUrgent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = wq.userAnswer.ifBlank { "Blank" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonUrgent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldSuccess.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text(
                                            text = "OFFICIAL KEY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = wq.correctAnswer,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (wq.explanation.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Solution: ${wq.explanation}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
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
