package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnswerKeyAnalysis
import com.example.data.FlashcardDeck
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily

fun analysisFlashcardTrackingKey(analysis: AnswerKeyAnalysis): String =
    analysis.id.ifBlank { "${analysis.examTitle}_${analysis.examDateEpochMs}" }

fun findLinkedWeakTopicDeck(
    analysis: AnswerKeyAnalysis,
    decks: List<FlashcardDeck>,
    preferredDeckId: String? = null
): FlashcardDeck? {
    if (!preferredDeckId.isNullOrBlank()) {
        decks.firstOrNull { it.id == preferredDeckId }?.let { return it }
    }
    val refTag = "[analysis:${analysisFlashcardTrackingKey(analysis)}]"
    decks.firstOrNull { it.sourceSnippet.contains(refTag) }?.let { return it }
    val expectedTitle = "Weak Topics: ${analysis.examTitle}".take(120)
    return decks.firstOrNull { it.title.equals(expectedTitle, ignoreCase = true) }
}

@Composable
fun WeakTopicFlashcardsPanel(
    analysis: AnswerKeyAnalysis,
    linkedDeck: FlashcardDeck?,
    isGenerating: Boolean,
    errorMessage: String?,
    onGenerateOrRegenerate: () -> Unit,
    onOpenFullStudyPlayer: (FlashcardDeck) -> Unit,
    onToggleMastered: (FlashcardDeck, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasWeakSignals = analysis.weakTopics.isNotEmpty() || analysis.wrongQuestions.isNotEmpty()
    if (!hasWeakSignals && linkedDeck == null && !isGenerating) return

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (linkedDeck != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weak_topic_flashcards_panel")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Header row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Style,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Weak-Topic Interactive Flashcards",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                isGenerating -> "Synthesizing active-recall cards from mistakes..."
                                linkedDeck != null -> "Auto-saved to Prep Hub • Tap card to flip in 3D"
                                else -> "Turn ${analysis.weakTopics.size.coerceAtLeast(1)} weak topics into flip cards"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (linkedDeck != null && !isGenerating) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = EmeraldSuccess.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${linkedDeck.cards.size} cards",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            when {
                isGenerating -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "Building targeted flashcards with Gemini AI...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (analysis.weakTopics.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    analysis.weakTopics.take(5).forEach { wt ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = severityColor(wt.severity).copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = wt.topic,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = severityColor(wt.severity),
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                linkedDeck != null && linkedDeck.cards.isNotEmpty() -> {
                    InlineInteractiveFlashcardDeckPreview(
                        deck = linkedDeck,
                        onOpenFullStudyPlayer = { onOpenFullStudyPlayer(linkedDeck) },
                        onRegenerate = onGenerateOrRegenerate,
                        onToggleMastered = { idx, mastered -> onToggleMastered(linkedDeck, idx, mastered) }
                    )
                }

                else -> {
                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (analysis.weakTopics.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            analysis.weakTopics.take(6).forEach { wt ->
                                val col = severityColor(wt.severity)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = col.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = "${wt.topic} (${wt.accuracyPercent.toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = col,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onGenerateOrRegenerate,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_weak_topic_flashcards_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (!errorMessage.isNullOrBlank()) {
                                "Retry Weak-Topic Flashcards"
                            } else {
                                "Generate Interactive Flashcards from Weak Topics"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineInteractiveFlashcardDeckPreview(
    deck: FlashcardDeck,
    onOpenFullStudyPlayer: () -> Unit,
    onRegenerate: () -> Unit,
    onToggleMastered: (Int, Boolean) -> Unit
) {
    val topics = remember(deck.id, deck.cards) {
        deck.cards.mapNotNull { it.topic.trim().takeIf { t -> t.isNotBlank() } }.distinct()
    }
    var selectedTopic by remember(deck.id) { mutableStateOf("All") }
    if (selectedTopic != "All" && selectedTopic !in topics) {
        selectedTopic = "All"
    }

    val filteredIndices = remember(deck.cards, selectedTopic) {
        deck.cards.indices.filter { idx ->
            selectedTopic == "All" || deck.cards[idx].topic.equals(selectedTopic, ignoreCase = true)
        }
    }
    var position by remember(deck.id, selectedTopic) { mutableIntStateOf(0) }
    var isFlipped by remember(deck.id, selectedTopic) { mutableStateOf(false) }

    val safePos = position.coerceIn(0, (filteredIndices.size - 1).coerceAtLeast(0))
    val originalIndex = filteredIndices.getOrElse(safePos) { 0 }
    val card = deck.cards.getOrNull(originalIndex) ?: return

    val masteredCount = deck.cards.count { it.mastered }
    val masteryFraction = masteredCount.toFloat() / deck.cards.size.coerceAtLeast(1).toFloat()

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "inline_weak_flashcard_flip"
    )
    val density = LocalDensity.current.density
    val difficultyColor = when (card.difficulty.uppercase()) {
        "HARD" -> CrimsonUrgent
        "EASY" -> EmeraldSuccess
        else -> GoldStreak
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Mastery progress bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Card ${safePos + 1} of ${filteredIndices.size} • $masteredCount/${deck.cards.size} mastered",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(masteryFraction * 100f).toInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = if (masteredCount == deck.cards.size) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        AnimatedResultProgressBar(
            targetProgress = masteryFraction,
            color = EmeraldSuccess,
            height = 7.dp,
            delayMs = 40,
            durationMs = 420,
            animationKey = "${deck.id}_$masteredCount"
        )

        // Optional weak-topic filter strip when deck covers multiple weak topics
        if (topics.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedTopic == "All",
                    onClick = {
                        selectedTopic = "All"
                        position = 0
                        isFlipped = false
                    },
                    label = { Text("All (${deck.cards.size})") }
                )
                topics.forEach { topic ->
                    val count = deck.cards.count { it.topic.equals(topic, ignoreCase = true) }
                    FilterChip(
                        selected = selectedTopic == topic,
                        onClick = {
                            selectedTopic = topic
                            position = 0
                            isFlipped = false
                        },
                        label = {
                            Text(
                                text = "$topic ($count)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        // Interactive 3D Flip Card
        val showBack = rotation > 90f
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (!showBack) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp,
            border = BorderStroke(
                width = 1.5.dp,
                color = when {
                    card.mastered -> EmeraldSuccess
                    showBack -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                }
                .clip(RoundedCornerShape(20.dp))
                .clickable { isFlipped = !isFlipped }
                .testTag("inline_weak_flashcard_flip")
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 190.dp)
                    .graphicsLayer {
                        if (showBack) rotationY = 180f
                    }
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showBack) EmeraldSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (showBack) "RECALL & MEMORY CUE" else "WEAK-TOPIC PROMPT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showBack) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = difficultyColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = card.difficulty,
                                style = MaterialTheme.typography.labelSmall,
                                color = difficultyColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (card.mastered) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Mastered",
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    if (card.topic.isNotBlank()) {
                        Text(
                            text = card.topic,
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanSpark,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = if (showBack) card.back else card.front,
                        style = if (showBack) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                        fontWeight = if (showBack) FontWeight.Medium else FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlipCameraAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (showBack) "Tap card to see prompt" else "Tap card to flip & check recall",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Inline mastery & navigation strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                enabled = safePos > 0,
                onClick = {
                    position = (safePos - 1).coerceAtLeast(0)
                    isFlipped = false
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous flashcard")
            }

            OutlinedButton(
                onClick = {
                    onToggleMastered(originalIndex, false)
                    if (safePos < filteredIndices.lastIndex) {
                        position = safePos + 1
                        isFlipped = false
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Review", maxLines = 1)
            }

            Button(
                onClick = {
                    onToggleMastered(originalIndex, true)
                    if (safePos < filteredIndices.lastIndex) {
                        position = safePos + 1
                        isFlipped = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (card.mastered) "Mastered ✓" else "Got It", maxLines = 1)
            }

            IconButton(
                enabled = safePos < filteredIndices.lastIndex,
                onClick = {
                    position = (safePos + 1).coerceAtMost(filteredIndices.lastIndex)
                    isFlipped = false
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next flashcard")
            }
        }

        // Full-Screen Study + Regenerate row
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = onOpenFullStudyPlayer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_weak_topic_study_player")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Full-Screen Study", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onRegenerate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("regenerate_weak_topic_flashcards")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate flashcards", modifier = Modifier.size(18.dp))
            }
        }
    }
}
