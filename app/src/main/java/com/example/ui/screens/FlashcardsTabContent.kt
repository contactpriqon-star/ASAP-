package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnswerKeyAnalysis
import com.example.data.ExamApplication
import com.example.data.FlashcardDeck
import com.example.firebase.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PrepAiTaskState

@Composable
fun FlashcardsTabContent(
    flashcardDecksState: UiState<List<FlashcardDeck>>,
    prepAiState: PrepAiTaskState,
    applications: List<ExamApplication>,
    analyses: List<AnswerKeyAnalysis> = emptyList(),
    onGenerateFlashcards: (String, String, String, Int) -> Unit,
    onGenerateFlashcardsFromAnalysis: (AnswerKeyAnalysis) -> Unit = {},
    onToggleFlashcardMastered: (FlashcardDeck, Int, Boolean) -> Unit,
    onDeleteDeck: (String) -> Unit,
    onResetPrepAiState: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val decks = (flashcardDecksState as? UiState.Success)?.data.orEmpty()
    var activeDeckId by rememberSaveable { mutableStateOf<String?>(null) }

    // Auto-open a freshly generated deck once AI completes
    LaunchedEffect(prepAiState) {
        if (prepAiState is PrepAiTaskState.FlashcardsGenerated && prepAiState.deck.id.isNotBlank()) {
            activeDeckId = prepAiState.deck.id
            onResetPrepAiState()
        }
    }

    val activeDeck = remember(decks, activeDeckId) {
        decks.firstOrNull { it.id == activeDeckId }
    }

    if (activeDeck != null && activeDeck.cards.isNotEmpty()) {
        BackHandler { activeDeckId = null }
        FlashcardStudyPlayer(
            deck = activeDeck,
            onBack = { activeDeckId = null },
            onToggleMastered = { originalIdx, mastered ->
                onToggleFlashcardMastered(activeDeck, originalIdx, mastered)
            }
        )
        return
    }

    var deckTitle by rememberSaveable { mutableStateOf("") }
    var subject by rememberSaveable { mutableStateOf(applications.firstOrNull()?.examName.orEmpty()) }
    var studyNotes by rememberSaveable { mutableStateOf("") }
    var cardCount by rememberSaveable { mutableIntStateOf(8) }

    val isGenerating = prepAiState is PrepAiTaskState.Loading
    val weakTopicAnalyses = remember(analyses) {
        analyses.filter { it.weakTopics.isNotEmpty() || it.wrongQuestions.isNotEmpty() }.take(6)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Quick-Build from AI Answer Key Weak Topics Strip
        if (weakTopicAnalyses.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "1-Tap Decks from AI Weak Topics",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pick an Answer Key report to synthesize targeted flip cards",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            weakTopicAnalyses.forEach { report ->
                                FilledTonalButton(
                                    enabled = !isGenerating,
                                    onClick = { onGenerateFlashcardsFromAnalysis(report) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("quick_weak_deck_${report.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Style,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${report.examTitle} (${report.weakTopics.size.coerceAtLeast(1)} weak)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // AI Flashcard Generator Studio Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "AI Flashcard Generator",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Paste notes, formulas, or key concepts — Gemini builds active-recall cards.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = deckTitle,
                            onValueChange = { deckTitle = it },
                            label = { Text("Deck Title") },
                            placeholder = { Text("e.g. Polity Articles") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("flashcard_deck_title_input")
                        )
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Subject / Exam") },
                            placeholder = { Text("e.g. UPSC") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("flashcard_subject_input")
                        )
                    }

                    OutlinedTextField(
                        value = studyNotes,
                        onValueChange = { studyNotes = it },
                        label = { Text("Paste Study Notes *") },
                        placeholder = {
                            Text("Paste textbook excerpts, revision bullet points, formulas, dates, or definitions here...")
                        },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("flashcard_notes_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cards:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(6, 8, 12, 16).forEach { count ->
                            FilterChip(
                                selected = cardCount == count,
                                onClick = { cardCount = count },
                                label = { Text("$count") }
                            )
                        }
                    }

                    if (prepAiState is PrepAiTaskState.Loading) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = prepAiState.statusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (prepAiState is PrepAiTaskState.Error) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = prepAiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onResetPrepAiState) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }

                    Button(
                        enabled = !isGenerating && studyNotes.trim().length >= 20,
                        onClick = {
                            if (studyNotes.trim().length < 20) {
                                onShowMessage("Please paste at least a couple sentences of study notes.")
                            } else {
                                onGenerateFlashcards(
                                    deckTitle.trim().ifBlank { subject.trim().ifBlank { "AI Study Deck" } },
                                    subject.trim().ifBlank { "Exam Prep" },
                                    studyNotes.trim(),
                                    cardCount
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("generate_flashcards_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isGenerating) "Generating Deck..." else "Generate $cardCount Interactive Flashcards")
                    }
                }
            }
        }

        // Saved Decks Library Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            ) {
                Text(
                    text = "Saved Flashcard Decks (${decks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (flashcardDecksState) {
            is UiState.Loading -> {
                item {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(28.dp)) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Style,
                        title = "Couldn't load decks",
                        subtitle = flashcardDecksState.message
                    )
                }
            }

            is UiState.Success -> {
                if (decks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Style,
                            title = "No Flashcard Decks Yet",
                            subtitle = "Paste your study notes above and tap Generate to create interactive flip cards with mastery tracking."
                        )
                    }
                } else {
                    items(decks, key = { it.id }) { deck ->
                        FlashcardDeckLibraryCard(
                            deck = deck,
                            onStudy = { activeDeckId = deck.id },
                            onDelete = { onDeleteDeck(deck.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
private fun FlashcardDeckLibraryCard(
    deck: FlashcardDeck,
    onStudy: () -> Unit,
    onDelete: () -> Unit
) {
    val total = deck.cards.size.coerceAtLeast(1)
    val mastered = deck.cards.count { it.mastered }
    val progress = mastered.toFloat() / total.toFloat()
    val pct = (progress * 100f).toInt()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (deck.sourceSnippet.startsWith("[analysis:")) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = "AI WEAK TOPICS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = deck.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${deck.subject.ifBlank { "Revision" }} • ${deck.cards.size} cards",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete flashcard deck",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Mastered $mastered / ${deck.cards.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = if (pct == 100) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                strokeCap = StrokeCap.Round,
                color = if (pct == 100) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onStudy,
                modifier = Modifier.fillMaxWidth().testTag("study_deck_${deck.id}")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Study Interactive Cards")
            }
        }
    }
}

@Composable
internal fun FlashcardStudyPlayer(
    deck: FlashcardDeck,
    onBack: () -> Unit,
    onToggleMastered: (Int, Boolean) -> Unit
) {
    val availableTopics = remember(deck.id, deck.cards) {
        deck.cards.mapNotNull { it.topic.trim().takeIf { t -> t.isNotBlank() } }.distinct()
    }
    var selectedTopicFilter by remember(deck.id) { mutableStateOf("All") }
    if (selectedTopicFilter != "All" && selectedTopicFilter !in availableTopics) {
        selectedTopicFilter = "All"
    }

    var cardOrder by remember(deck.id, deck.cards.size, selectedTopicFilter) {
        mutableStateOf(
            deck.cards.indices.filter { idx ->
                selectedTopicFilter == "All" ||
                    deck.cards[idx].topic.equals(selectedTopicFilter, ignoreCase = true)
            }
        )
    }
    var position by remember(deck.id, selectedTopicFilter) { mutableIntStateOf(0) }
    var isFlipped by remember(deck.id, selectedTopicFilter) { mutableStateOf(false) }

    val safePos = position.coerceIn(0, (cardOrder.size - 1).coerceAtLeast(0))
    val originalIndex = cardOrder.getOrElse(safePos) { 0 }
    val card = deck.cards.getOrNull(originalIndex) ?: return

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "flashcard_flip"
    )
    val density = LocalDensity.current.density
    val masteredCount = deck.cards.count { it.mastered }
    val masteryFraction = masteredCount.toFloat() / deck.cards.size.coerceAtLeast(1).toFloat()

    val difficultyColor = when (card.difficulty.uppercase()) {
        "HARD" -> CrimsonUrgent
        "EASY" -> EmeraldSuccess
        else -> GoldStreak
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Player top header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("flashcard_player_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to decks")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deck.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Card ${safePos + 1} of ${cardOrder.size} • $masteredCount/${deck.cards.size} mastered",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    cardOrder = cardOrder.shuffled()
                    position = 0
                    isFlipped = false
                },
                modifier = Modifier.testTag("flashcard_shuffle_button")
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle cards")
            }
        }

        LinearProgressIndicator(
            progress = { masteryFraction },
            strokeCap = StrokeCap.Round,
            color = EmeraldSuccess,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
        )

        if (availableTopics.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedTopicFilter == "All",
                    onClick = { selectedTopicFilter = "All" },
                    label = { Text("All Topics (${deck.cards.size})") }
                )
                availableTopics.forEach { topic ->
                    val count = deck.cards.count { it.topic.equals(topic, ignoreCase = true) }
                    FilterChip(
                        selected = selectedTopicFilter == topic,
                        onClick = { selectedTopicFilter = topic },
                        label = { Text("$topic ($count)", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        // Interactive 3D Flip Card
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = if (rotation <= 90f) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                tonalElevation = 2.dp,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = when {
                        card.mastered -> EmeraldSuccess
                        rotation > 90f -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 290.dp, max = 420.dp)
                    .graphicsLayer {
                        rotationY = rotation
                        cameraDistance = 14f * density
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .clickable { isFlipped = !isFlipped }
                    .testTag("flashcard_flip_surface")
            ) {
                val showBack = rotation > 90f
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (showBack) rotationY = 180f
                        }
                        .padding(24.dp)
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
                                text = if (showBack) "ANSWER & RECALL" else "QUESTION PROMPT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showBack) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = difficultyColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = card.difficulty,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = difficultyColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (card.mastered) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Mastered",
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(20.dp)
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
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(
                            text = if (showBack) card.back else card.front,
                            style = if (showBack) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineSmall,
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
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showBack) "Tap card to see prompt" else "Tap card to flip & reveal answer",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Mastery rating buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    onToggleMastered(originalIndex, false)
                    if (safePos < cardOrder.lastIndex) {
                        position = safePos + 1
                        isFlipped = false
                    }
                },
                modifier = Modifier.weight(1f).testTag("flashcard_needs_review_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Needs Review")
            }
            Button(
                onClick = {
                    onToggleMastered(originalIndex, true)
                    if (safePos < cardOrder.lastIndex) {
                        position = safePos + 1
                        isFlipped = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                modifier = Modifier.weight(1f).testTag("flashcard_mastered_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (card.mastered) "Mastered ✓" else "Mark Mastered")
            }
        }

        // Previous / Next navigation row
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
            TextButton(
                enabled = safePos > 0,
                onClick = {
                    position = (safePos - 1).coerceAtLeast(0)
                    isFlipped = false
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Previous")
            }
            TextButton(onClick = { isFlipped = !isFlipped }) {
                Text(if (isFlipped) "Show Front" else "Flip Card")
            }
            TextButton(
                enabled = safePos < cardOrder.lastIndex,
                onClick = {
                    position = (safePos + 1).coerceAtMost(cardOrder.lastIndex)
                    isFlipped = false
                }
            ) {
                Text("Next")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}
