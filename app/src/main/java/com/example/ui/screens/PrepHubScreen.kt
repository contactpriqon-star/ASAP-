package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnswerKeyAnalysis
import com.example.data.CachedQuizAttemptUi
import com.example.data.ChapterPriority
import com.example.data.ChapterStatus
import com.example.data.DailyQuizQuestion
import com.example.data.DailyQuizStats
import com.example.data.ExamApplication
import com.example.data.FlashcardDeck
import com.example.data.MockTestAttempt
import com.example.data.SyllabusChapter
import com.example.firebase.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricBadge
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PrepAiTaskState

enum class PrepSection(val label: String) {
    DAILY_QUIZ("Daily"),
    SYLLABUS("Syllabus"),
    FLASHCARDS("Cards"),
    MOCK_TEST("Mocks")
}

private val SYLLABUS_TEMPLATES: Map<String, List<Pair<String, String>>> = linkedMapOf(
    "UPSC CSE" to listOf(
        "Polity" to "Constitutional Framework & Fundamental Rights",
        "Polity" to "Parliament, Judiciary & Federalism",
        "History" to "Modern Indian National Movement (1857–1947)",
        "History" to "Ancient & Medieval Art and Culture",
        "Economy" to "Monetary Policy, Banking & Inflation",
        "Economy" to "Union Budget, Fiscal Policy & Balance of Payments",
        "Geography" to "Indian Monsoon, Rivers & Physical Geography",
        "Environment" to "Biodiversity, Climate Conventions & Protected Areas"
    ),
    "GATE CS" to listOf(
        "Algorithms" to "Asymptotic Analysis, Divide & Conquer, Greedy",
        "Algorithms" to "Dynamic Programming & Graph Shortest Paths",
        "Data Structures" to "Trees, Heaps, AVL & Hashing",
        "Operating Systems" to "Process Synchronization, Deadlocks & CPU Scheduling",
        "Operating Systems" to "Virtual Memory, Paging & File Systems",
        "DBMS" to "Normalization (1NF–BCNF), Transactions & Concurrency",
        "Computer Networks" to "TCP/IP, Routing Protocols & Subnetting",
        "Theory of Computation" to "DFA/NFA, CFG, Turing Machines & Decidability"
    ),
    "SSC CGL" to listOf(
        "Quantitative Aptitude" to "Percentage, Profit & Loss, Ratio & Proportion",
        "Quantitative Aptitude" to "Geometry, Mensuration & Trigonometry",
        "Reasoning" to "Syllogism, Coding-Decoding & Number Series",
        "English" to "Error Spotting, Cloze Test & Reading Comprehension",
        "General Awareness" to "Indian Polity, Static GK & Current Affairs",
        "General Science" to "Physics Laws, Human Biology & Periodic Table"
    ),
    "NEET UG" to listOf(
        "Biology" to "Human Physiology & Neural Control",
        "Biology" to "Genetics, Molecular Basis of Inheritance & Biotech",
        "Biology" to "Plant Physiology & Ecology",
        "Chemistry" to "Organic Reaction Mechanisms & Biomolecules",
        "Chemistry" to "Chemical Bonding, Equilibrium & Thermodynamics",
        "Physics" to "Electrostatics, Current Electricity & Magnetism",
        "Physics" to "Optics, Modern Physics & Semiconductors"
    )
)

@Composable
fun PrepHubScreen(
    applicationsState: UiState<List<ExamApplication>>,
    analysesState: UiState<List<AnswerKeyAnalysis>>,
    syllabusChaptersState: UiState<List<SyllabusChapter>>,
    flashcardDecksState: UiState<List<FlashcardDeck>>,
    mockAttemptsState: UiState<List<MockTestAttempt>>,
    prepAiState: PrepAiTaskState,
    onSaveChapter: (SyllabusChapter) -> Unit,
    onSeedSyllabusTemplate: (String, List<Pair<String, String>>) -> Unit,
    onUpdateChapterStatus: (String, ChapterStatus) -> Unit,
    onDeleteChapter: (String) -> Unit,
    onGenerateFlashcards: (String, String, String, Int) -> Unit,
    onGenerateFlashcardsFromAnalysis: (AnswerKeyAnalysis) -> Unit = {},
    onToggleFlashcardMastered: (FlashcardDeck, Int, Boolean) -> Unit,
    onDeleteFlashcardDeck: (String) -> Unit,
    onGenerateMockTest: (String, String, Int, Int, Double, Double) -> Unit,
    onSaveMockAttempt: (MockTestAttempt) -> Unit,
    onDeleteMockAttempt: (String) -> Unit,
    onResetPrepAiState: () -> Unit,
    onShowMessage: (String) -> Unit,
    dailyQuizStats: DailyQuizStats = DailyQuizStats(),
    cachedDailyQuizQuestions: List<DailyQuizQuestion> = emptyList(),
    cachedDailyQuizAttempts: Map<String, CachedQuizAttemptUi> = emptyMap(),
    allCachedDailyQuizAttempts: List<CachedQuizAttemptUi> = emptyList(),
    pendingDailyQuizSyncCount: Int = 0,
    aspirantName: String = "ASAP Aspirant",
    isSyncingDailyQuiz: Boolean = false,
    lastDailyQuizSyncEpochMs: Long = 0L,
    isOnline: Boolean = true,
    isGuestMode: Boolean = false,
    isGeneratingDailyQuiz: Boolean = false,
    soundEffectsEnabled: Boolean = true,
    onToggleSoundEffects: (Boolean) -> Unit = {},
    onSubmitDailyQuizAttempt: (DailyQuizQuestion, Int, Boolean) -> Unit = { _, _, _ -> },
    onSyncDailyQuizNow: () -> Unit = {},
    onRetryDailyQuizSet: (List<String>) -> Unit = {},
    onGenerateAiDailyQuiz: (String, String, Int) -> Unit = { _, _, _ -> }
) {
    var activeSection by rememberSaveable { mutableStateOf(PrepSection.DAILY_QUIZ) }
    val applications = (applicationsState as? UiState.Success)?.data.orEmpty()
    val analyses = (analysesState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky 3-segment switcher
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                PrepSection.entries.forEachIndexed { index, section ->
                    SegmentedButton(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = PrepSection.entries.size
                        ),
                        icon = {
                            Icon(
                                imageVector = when (section) {
                                    PrepSection.DAILY_QUIZ -> Icons.Rounded.Quiz
                                    PrepSection.SYLLABUS -> Icons.Rounded.Checklist
                                    PrepSection.FLASHCARDS -> Icons.Rounded.Style
                                    PrepSection.MOCK_TEST -> Icons.Rounded.Timer
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("prep_tab_${section.name.lowercase()}")
                    ) {
                        Text(
                            text = section.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSection) {
                PrepSection.DAILY_QUIZ -> DailyQuizTabContent(
                    dailyQuizStats = dailyQuizStats,
                    cachedQuestions = cachedDailyQuizQuestions,
                    cachedAttempts = cachedDailyQuizAttempts,
                    allCachedAttempts = allCachedDailyQuizAttempts,
                    pendingSyncCount = pendingDailyQuizSyncCount,
                    aspirantName = aspirantName,
                    isSyncing = isSyncingDailyQuiz,
                    lastSyncedEpochMs = lastDailyQuizSyncEpochMs,
                    isOnline = isOnline,
                    isGuestMode = isGuestMode,
                    isGeneratingDailyQuiz = isGeneratingDailyQuiz,
                    soundEffectsEnabled = soundEffectsEnabled,
                    applications = applications,
                    analyses = analyses,
                    onToggleSoundEffects = onToggleSoundEffects,
                    onSubmitAttempt = onSubmitDailyQuizAttempt,
                    onSyncNow = onSyncDailyQuizNow,
                    onRetrySet = onRetryDailyQuizSet,
                    onGenerateAiDailyQuiz = onGenerateAiDailyQuiz,
                    onShowMessage = onShowMessage
                )

                PrepSection.SYLLABUS -> SyllabusChecklistTab(
                    syllabusChaptersState = syllabusChaptersState,
                    applications = applications,
                    onSaveChapter = onSaveChapter,
                    onSeedSyllabusTemplate = onSeedSyllabusTemplate,
                    onUpdateChapterStatus = onUpdateChapterStatus,
                    onDeleteChapter = onDeleteChapter
                )

                PrepSection.FLASHCARDS -> FlashcardsTabContent(
                    flashcardDecksState = flashcardDecksState,
                    prepAiState = prepAiState,
                    applications = applications,
                    analyses = analyses,
                    onGenerateFlashcards = onGenerateFlashcards,
                    onGenerateFlashcardsFromAnalysis = onGenerateFlashcardsFromAnalysis,
                    onToggleFlashcardMastered = onToggleFlashcardMastered,
                    onDeleteDeck = onDeleteFlashcardDeck,
                    onResetPrepAiState = onResetPrepAiState,
                    onShowMessage = onShowMessage
                )

                PrepSection.MOCK_TEST -> MockTestTabContent(
                    mockAttemptsState = mockAttemptsState,
                    prepAiState = prepAiState,
                    applications = applications,
                    analyses = analyses,
                    onGenerateMockTest = onGenerateMockTest,
                    onSaveMockAttempt = onSaveMockAttempt,
                    onDeleteMockAttempt = onDeleteMockAttempt,
                    onResetPrepAiState = onResetPrepAiState,
                    onShowMessage = onShowMessage,
                    soundEffectsEnabled = soundEffectsEnabled
                )
            }
        }
    }
}

@Composable
private fun SyllabusChecklistTab(
    syllabusChaptersState: UiState<List<SyllabusChapter>>,
    applications: List<ExamApplication>,
    onSaveChapter: (SyllabusChapter) -> Unit,
    onSeedSyllabusTemplate: (String, List<Pair<String, String>>) -> Unit,
    onUpdateChapterStatus: (String, ChapterStatus) -> Unit,
    onDeleteChapter: (String) -> Unit
) {
    var selectedExamFilter by rememberSaveable { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val allChapters = (syllabusChaptersState as? UiState.Success)?.data.orEmpty()
    val examOptions = remember(allChapters, applications) {
        val names = linkedSetOf("All")
        allChapters.mapNotNull { it.examName.takeIf { n -> n.isNotBlank() } }.forEach { names.add(it) }
        applications.mapNotNull { it.examName.takeIf { n -> n.isNotBlank() } }.forEach { names.add(it) }
        names.toList()
    }
    if (selectedExamFilter !in examOptions) selectedExamFilter = "All"

    val filteredChapters = remember(allChapters, selectedExamFilter) {
        if (selectedExamFilter == "All") allChapters
        else allChapters.filter { it.examName.equals(selectedExamFilter, ignoreCase = true) }
    }

    val totalCount = filteredChapters.size
    val completedCount = filteredChapters.count { it.statusEnum.isDone }
    val inProgressCount = filteredChapters.count { it.statusEnum == ChapterStatus.IN_PROGRESS }
    val revisedCount = filteredChapters.count { it.statusEnum == ChapterStatus.REVISED }
    val completionFraction = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = completionFraction,
        label = "syllabus_progress"
    )
    val completionPercent = (completionFraction * 100f).toInt()

    val groupedBySubject = remember(filteredChapters) {
        filteredChapters.groupBy { it.subject.ifBlank { "General" } }.toSortedMap()
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Overall completion hero card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedExamFilter == "All") "Overall Syllabus Completion" else "$selectedExamFilter Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$completedCount of $totalCount chapters completed ($revisedCount revised)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldSuccess.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$completionPercent%",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        strokeCap = StrokeCap.Round,
                        color = EmeraldSuccess,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetricBadge(
                            label = "Done",
                            value = "$completedCount",
                            accent = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            label = "Studying",
                            value = "$inProgressCount",
                            accent = GoldStreak,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            label = "Left",
                            value = "${(totalCount - completedCount).coerceAtLeast(0)}",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_syllabus_chapter_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Chapter")
                        }
                    }
                }
            }
        }

        // Exam Filter Chips
        if (examOptions.size > 1) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    examOptions.forEach { exam ->
                        FilterChip(
                            selected = selectedExamFilter == exam,
                            onClick = { selectedExamFilter = exam },
                            label = { Text(exam) }
                        )
                    }
                }
            }
        }

        // Quick-load Syllabus Templates bar
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Quick-Load Exam Syllabus",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        SYLLABUS_TEMPLATES.forEach { (examName, templateChapters) ->
                            val alreadyLoaded = allChapters.any { it.examName.equals(examName, ignoreCase = true) }
                            FilledTonalButton(
                                onClick = {
                                    onSeedSyllabusTemplate(examName, templateChapters)
                                    selectedExamFilter = examName
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("template_${examName.lowercase().replace(" ", "_")}")
                            ) {
                                Text(
                                    text = if (alreadyLoaded) "+ $examName" else "Load $examName (${templateChapters.size})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        when (syllabusChaptersState) {
            is UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(36.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Checklist,
                        title = "Couldn't load syllabus",
                        subtitle = syllabusChaptersState.message
                    )
                }
            }

            is UiState.Success -> {
                if (filteredChapters.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Checklist,
                            title = "Start Your Chapter Checklist",
                            subtitle = "Load a ready-made syllabus above or add custom chapters to track your exam prep completion percentage.",
                            action = {
                                Button(onClick = { showAddDialog = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add First Chapter")
                                }
                            }
                        )
                    }
                } else {
                    // Subject-by-subject breakdown & chapter checklist
                    groupedBySubject.forEach { (subject, subjectChapters) ->
                        val subDone = subjectChapters.count { it.statusEnum.isDone }
                        val subFrac = subDone.toFloat() / subjectChapters.size.coerceAtLeast(1).toFloat()
                        val subPct = (subFrac * 100f).toInt()

                        item(key = "header_$subject") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = subject,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$subDone/${subjectChapters.size} • $subPct%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (subPct == 100) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { subFrac },
                                    strokeCap = StrokeCap.Round,
                                    color = if (subPct == 100) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }

                        items(subjectChapters, key = { it.id }) { chapter ->
                            SyllabusChapterCard(
                                chapter = chapter,
                                onToggleChecked = { checked ->
                                    val next = if (checked) ChapterStatus.COMPLETED else ChapterStatus.NOT_STARTED
                                    onUpdateChapterStatus(chapter.id, next)
                                },
                                onCycleStatus = {
                                    val entries = ChapterStatus.entries
                                    val nextIdx = (entries.indexOf(chapter.statusEnum) + 1) % entries.size
                                    onUpdateChapterStatus(chapter.id, entries[nextIdx])
                                },
                                onDelete = { onDeleteChapter(chapter.id) }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showAddDialog) {
        AddSyllabusChapterDialog(
            defaultExam = if (selectedExamFilter != "All") selectedExamFilter
            else applications.firstOrNull()?.examName.orEmpty(),
            onDismiss = { showAddDialog = false },
            onConfirm = { chapter ->
                onSaveChapter(chapter)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SyllabusChapterCard(
    chapter: SyllabusChapter,
    onToggleChecked: (Boolean) -> Unit,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val status = chapter.statusEnum
    val isDone = status.isDone
    val statusColor = when (status) {
        ChapterStatus.NOT_STARTED -> MaterialTheme.colorScheme.onSurfaceVariant
        ChapterStatus.IN_PROGRESS -> GoldStreak
        ChapterStatus.COMPLETED -> EmeraldSuccess
        ChapterStatus.REVISED -> CyanSpark
    }
    val priorityColor = when (chapter.priorityEnum) {
        ChapterPriority.HIGH -> CrimsonUrgent
        ChapterPriority.MEDIUM -> GoldStreak
        ChapterPriority.LOW -> CyanSpark
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) EmeraldSuccess.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Checkbox(
                checked = isDone,
                onCheckedChange = onToggleChecked,
                colors = CheckboxDefaults.colors(checkedColor = EmeraldSuccess),
                modifier = Modifier.testTag("chapter_checkbox_${chapter.id}")
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = chapter.chapterTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onCycleStatus)
                    ) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(priorityColor)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = chapter.priorityEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (chapter.examName.isNotBlank()) {
                        Text(
                            text = "• ${chapter.examName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (chapter.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = chapter.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete chapter",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddSyllabusChapterDialog(
    defaultExam: String,
    onDismiss: () -> Unit,
    onConfirm: (SyllabusChapter) -> Unit
) {
    var examName by remember { mutableStateOf(defaultExam) }
    var subject by remember { mutableStateOf("") }
    var chapterTitle by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(ChapterPriority.HIGH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Syllabus Chapter",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = examName,
                    onValueChange = { examName = it },
                    label = { Text("Target Exam (e.g. UPSC CSE, GATE CS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("syllabus_exam_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (e.g. Polity, Algorithms)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("syllabus_subject_input")
                )
                OutlinedTextField(
                    value = chapterTitle,
                    onValueChange = { chapterTitle = it },
                    label = { Text("Chapter Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("syllabus_chapter_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ChapterPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Study Notes / Target Resource (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = chapterTitle.trim().isNotEmpty(),
                onClick = {
                    onConfirm(
                        SyllabusChapter(
                            examName = examName.trim().ifBlank { "General Exam" },
                            subject = subject.trim().ifBlank { "Core Syllabus" },
                            chapterTitle = chapterTitle.trim(),
                            status = ChapterStatus.NOT_STARTED.name,
                            priority = priority.name,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_add_chapter_button")
            ) {
                Text("Save Chapter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
