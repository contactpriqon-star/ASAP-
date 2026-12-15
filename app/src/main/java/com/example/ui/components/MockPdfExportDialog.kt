package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MockTestAttempt
import com.example.data.PracticeQuestionItem
import com.example.export.MockPdfFormat
import com.example.export.PdfAndReportExporter

/**
 * Interactive Multi-Format PDF & Report Export dialog for Timed Mock Test scorecards and breakdowns.
 */
@Composable
fun MockPdfExportDialog(
    attempt: MockTestAttempt,
    questions: List<PracticeQuestionItem> = emptyList(),
    selectedOptionIndices: Map<Int, Int> = emptyMap(),
    onDismiss: () -> Unit,
    onExportFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val availableFormats = remember(questions) {
        if (questions.isNotEmpty()) {
            MockPdfFormat.entries
        } else {
            listOf(MockPdfFormat.EXECUTIVE_SCORECARD, MockPdfFormat.MISTAKE_REVISION_SHEET)
        }
    }
    var selectedFormat by remember(availableFormats) {
        mutableStateOf(
            if (questions.isNotEmpty()) MockPdfFormat.DETAILED_REPORT
            else MockPdfFormat.EXECUTIVE_SCORECARD
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Export Mock Score Report",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose a PDF document layout for \"${attempt.examTitle}\":",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                availableFormats.forEach { format ->
                    val isSelected = selectedFormat == format
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedFormat = format }
                            .testTag("pdf_format_${format.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedFormat = format }
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = format.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = format.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Quick alternate formats (Markdown & CSV)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AssistChip(
                        onClick = {
                            val file = PdfAndReportExporter.exportMockAttemptMarkdown(
                                context = context,
                                attempt = attempt,
                                questions = questions,
                                selectedOptionIndices = selectedOptionIndices
                            )
                            PdfAndReportExporter.shareFile(context, file, "text/markdown", "Share Markdown Report")
                            onExportFeedback("Exported Markdown report!")
                            onDismiss()
                        },
                        label = { Text("Markdown") },
                        leadingIcon = { Icon(Icons.Rounded.Description, null, Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    AssistChip(
                        onClick = {
                            val file = PdfAndReportExporter.exportMockAttemptCsv(context, attempt)
                            PdfAndReportExporter.shareFile(context, file, "text/csv", "Share Topic CSV")
                            onExportFeedback("Exported Topic CSV!")
                            onDismiss()
                        },
                        label = { Text("Topic CSV") },
                        leadingIcon = { Icon(Icons.Rounded.TableChart, null, Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val file = PdfAndReportExporter.generateMockTestPdf(
                            context = context,
                            attempt = attempt,
                            questions = questions,
                            selectedOptionIndices = selectedOptionIndices,
                            format = selectedFormat
                        )
                        PdfAndReportExporter.shareFile(
                            context = context,
                            file = file,
                            mimeType = "application/pdf",
                            chooserTitle = "Share ${selectedFormat.title}"
                        )
                        onExportFeedback("Shared ${selectedFormat.title}!")
                        onDismiss()
                    },
                    modifier = Modifier.testTag("share_mock_pdf_button")
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                Button(
                    onClick = {
                        val file = PdfAndReportExporter.generateMockTestPdf(
                            context = context,
                            attempt = attempt,
                            questions = questions,
                            selectedOptionIndices = selectedOptionIndices,
                            format = selectedFormat
                        )
                        PdfAndReportExporter.openPdfFile(context, file)
                        onExportFeedback("Opened ${selectedFormat.title}!")
                        onDismiss()
                    },
                    modifier = Modifier.testTag("open_mock_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open PDF")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
