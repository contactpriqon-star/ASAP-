package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AvailabilityStatus
import com.example.data.ExamApplication
import com.example.data.StudyMessage
import com.example.data.StudyMode
import com.example.data.StudyProfile
import com.example.data.StudyResource
import com.example.data.StudyResourceType
import com.example.data.StudyRoom
import com.example.firebase.UiState
import com.example.security.CredentialVaultCrypto
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExamHubQuickFilterRow
import com.example.ui.components.InstantMatchmakingDialog
import com.example.ui.components.MatchCompatibilityBadge
import com.example.ui.components.PartnerMatchCandidate
import com.example.ui.components.QuickAvailabilityStatusBar
import com.example.ui.components.rankStudyPartnerCandidates
import com.example.ui.components.tokenizeExamString
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

private enum class RoomWorkspaceTab(val label: String) {
    CHAT("Live Chat"),
    RESOURCES("Resources"),
    FOCUS("Focus Sync")
}

@Composable
fun StudyPartnersScreen(
    currentUserId: String,
    defaultDisplayName: String,
    isGuestMode: Boolean = false,
    applicationsState: UiState<List<ExamApplication>>,
    studyProfilesState: UiState<List<StudyProfile>>,
    myStudyProfileState: UiState<StudyProfile?>,
    studyRoomsState: UiState<List<StudyRoom>>,
    activeRoomId: String?,
    activeRoomMessagesState: UiState<List<StudyMessage>>,
    activeRoomResourcesState: UiState<List<StudyResource>>,
    isWideScreen: Boolean,
    onUpsertMyProfile: (String, String, String, StudyMode, AvailabilityStatus, String, Boolean) -> Unit,
    onStartStudyRoom: (StudyProfile?, String, String) -> Unit,
    onSelectRoom: (String?) -> Unit,
    onSendMessage: (StudyRoom, String, String) -> Unit,
    onShareResource: (StudyRoom, String, StudyResourceType, String) -> Unit,
    onDeleteResource: (String, String) -> Unit,
    onUpdateRoomFocus: (String, String, Long) -> Unit,
    onEndRoom: (String) -> Unit,
    onUpgradeToGoogle: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val rooms = (studyRoomsState as? UiState.Success)?.data.orEmpty()
    val activeRoom = remember(rooms, activeRoomId) {
        rooms.firstOrNull { it.id == activeRoomId }
    }

    if (activeRoom != null) {
        StudyRoomView(
            room = activeRoom,
            currentUserId = currentUserId,
            messagesState = activeRoomMessagesState,
            resourcesState = activeRoomResourcesState,
            onBack = { onSelectRoom(null) },
            onSendMessage = { text, type -> onSendMessage(activeRoom, text, type) },
            onShareResource = { title, type, content -> onShareResource(activeRoom, title, type, content) },
            onDeleteResource = { resId -> onDeleteResource(activeRoom.id, resId) },
            onUpdateRoomFocus = { topic, minutes -> onUpdateRoomFocus(activeRoom.id, topic, minutes) },
            onEndRoom = { onEndRoom(activeRoom.id) },
            onShowMessage = onShowMessage
        )
        return
    }

    var selectedModeFilter by remember { mutableStateOf<StudyMode?>(null) }
    var sameExamOnly by remember { mutableStateOf(false) }
    var examFilterText by remember { mutableStateOf("") }
    var selectedExamHub by remember { mutableStateOf("") }
    var showMyProfileEditor by remember { mutableStateOf(false) }
    var showInstantMatchDialog by remember { mutableStateOf(false) }

    val myProfile = (myStudyProfileState as? UiState.Success)?.data
    val savedApps = (applicationsState as? UiState.Success)?.data.orEmpty()
    val allProfiles = (studyProfilesState as? UiState.Success)?.data.orEmpty()

    val myExamLabels = remember(myProfile, savedApps) {
        buildList {
            myProfile?.targetExam?.takeIf { it.isNotBlank() }?.let { add(it) }
            savedApps.forEach { app ->
                if (app.examName.isNotBlank()) add(app.examName)
                if (app.categoryEnum.label.isNotBlank()) add(app.categoryEnum.label)
            }
        }.distinct()
    }

    val myExamTokens = remember(myExamLabels) {
        myExamLabels.flatMap { tokenizeExamString(it) }.toSet()
    }

    val primaryTargetExam = remember(myProfile, savedApps) {
        myProfile?.targetExam?.takeIf { it.isNotBlank() }
            ?: savedApps.firstOrNull()?.examName?.takeIf { it.isNotBlank() }
            ?: "Competitive Exam"
    }

    val rankedCandidates = remember(
        allProfiles,
        currentUserId,
        selectedModeFilter,
        sameExamOnly,
        examFilterText,
        selectedExamHub,
        myExamTokens
    ) {
        val hubTokens = tokenizeExamString(selectedExamHub)
        rankStudyPartnerCandidates(
            candidates = allProfiles,
            currentUserId = currentUserId,
            targetExamQuery = selectedExamHub,
            myExamTokens = myExamTokens,
            preferredMode = selectedModeFilter
        ).filter { candidate ->
            val p = candidate.profile
            val matchesMode = selectedModeFilter == null || p.studyModeEnum == selectedModeFilter
            val matchesSameExam = !sameExamOnly || candidate.examTokenOverlap > 0
            val matchesHub = selectedExamHub.isBlank() ||
                p.targetExam.contains(selectedExamHub, ignoreCase = true) ||
                tokenizeExamString("${p.targetExam} ${p.currentSubject}").intersect(hubTokens).isNotEmpty()
            val matchesQuery = examFilterText.isBlank() ||
                p.targetExam.contains(examFilterText, ignoreCase = true) ||
                p.currentSubject.contains(examFilterText, ignoreCase = true) ||
                p.displayName.contains(examFilterText, ignoreCase = true)
            matchesMode && matchesSameExam && matchesHub && matchesQuery
        }
    }

    val sameExamCount = remember(allProfiles, currentUserId, myExamTokens) {
        rankStudyPartnerCandidates(
            candidates = allProfiles,
            currentUserId = currentUserId,
            targetExamQuery = "",
            myExamTokens = myExamTokens,
            preferredMode = null
        ).count { it.examTokenOverlap > 0 }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Hero Banner + Same-Exam Instant Match CTA
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(206.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_study_banner_1797319595672),
                        contentDescription = "Instant study partner hub banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x550B1120), Color(0xEC0B1120))
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize().padding(18.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = EmeraldSuccess.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${allProfiles.count { it.availabilityEnum == AvailabilityStatus.ONLINE }} Live",
                                        color = Color(0xFFA7F3D0),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (sameExamCount > 0) {
                                    Surface(
                                        color = GoldStreak.copy(alpha = 0.26f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "$sameExamCount Same Exam",
                                            color = Color(0xFFFDE68A),
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            FilledTonalButton(
                                onClick = { showMyProfileEditor = true },
                                modifier = Modifier.testTag("edit_study_card_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (myProfile == null) "Go Live" else "My Card")
                            }
                        }

                        Column {
                            Text(
                                text = "Instant Study Partner Match",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Auto-matched for $primaryTargetExam — chat, share notes & links, and run synced focus sprints live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { showInstantMatchDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("instant_match_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        sameExamCount > 0 -> "Instant Match ($sameExamCount Same Exam)"
                                        rankedCandidates.isNotEmpty() -> "Instant Match by Exam"
                                        else -> "Find Partner / Start Room"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Availability Status Beacon Bar
        if (!isGuestMode) {
            item {
                QuickAvailabilityStatusBar(
                    myProfile = myProfile,
                    primaryTargetExam = primaryTargetExam,
                    onQuickChangeStatus = { nextStatus ->
                        if (myProfile != null) {
                            onUpsertMyProfile(
                                myProfile.displayName,
                                myProfile.targetExam,
                                myProfile.currentSubject,
                                myProfile.studyModeEnum,
                                nextStatus,
                                myProfile.bio,
                                myProfile.publicVisible
                            )
                        }
                    },
                    onOpenFullEditor = { showMyProfileEditor = true }
                )
            }
        }

        // Guest Mode Upgrade Banner for Online Multi-User Partner Directory
        if (isGuestMode) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Guest Mode • Local Study Rooms Active",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "You can launch solo Focus Rooms, pin notes, and run Pomodoro timers right now. Sign in with Google to match live with other aspirants preparing for the same exam.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = onUpgradeToGoogle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("partners_guest_sign_in_button")
                        ) {
                            Text("Sign in with Google to Match Online")
                        }
                    }
                }
            }
        }

        // Active Study Rooms Strip
        val activeRooms = rooms.filter { it.roomStatus == "ACTIVE" }
        if (activeRooms.isNotEmpty()) {
            item {
                Text(
                    text = "Your Live Study Rooms (${activeRooms.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    activeRooms.forEach { room ->
                        Surface(
                            onClick = { onSelectRoom(room.id) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.width(240.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(EmeraldSuccess))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = room.targetExam,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = room.roomTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Topic: ${room.currentTopic.ifBlank { "General" }} • ${room.focusMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Exam Hub Quick Filter + Search + Mode Filter Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Browse by Exam Hub",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ExamHubQuickFilterRow(
                    userExams = myExamLabels,
                    selectedExam = selectedExamHub,
                    allProfiles = allProfiles,
                    currentUserId = currentUserId,
                    onSelectExam = { selectedExamHub = it }
                )
                OutlinedTextField(
                    value = examFilterText,
                    onValueChange = { examFilterText = it },
                    placeholder = { Text("Search partners by exam, topic, or name...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("partner_search_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = sameExamOnly,
                        onClick = { sameExamOnly = !sameExamOnly },
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("My Exams ($sameExamCount)") },
                        modifier = Modifier.testTag("same_exam_filter_chip")
                    )
                    FilterChip(
                        selected = selectedModeFilter == null,
                        onClick = { selectedModeFilter = null },
                        label = { Text("All Modes") }
                    )
                    StudyMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedModeFilter == mode,
                            onClick = { selectedModeFilter = if (selectedModeFilter == mode) null else mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // Partner Cards
        when (studyProfilesState) {
            UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "Unable to load study directory",
                        subtitle = studyProfilesState.message
                    )
                }
            }
            is UiState.Success -> {
                if (rankedCandidates.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = if (myProfile == null) "Publish your Study Card to go live" else "No partners match this filter yet",
                            subtitle = "Other aspirants preparing for ${selectedExamHub.ifBlank { primaryTargetExam }} can instantly match with you to chat, share study resources, and study together live.",
                            action = {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { showMyProfileEditor = true }) {
                                        Text(if (myProfile == null) "Publish My Card" else "Update Card")
                                    }
                                    Button(
                                        onClick = {
                                            onStartStudyRoom(
                                                null,
                                                selectedExamHub.ifBlank { primaryTargetExam },
                                                myProfile?.currentSubject ?: "Deep Focus"
                                            )
                                        }
                                    ) {
                                        Text("Start Study Room")
                                    }
                                }
                            }
                        )
                    }
                } else {
                    val rows = if (isWideScreen) rankedCandidates.chunked(2) else rankedCandidates.map { listOf(it) }
                    items(rows, key = { r -> r.joinToString("_") { it.profile.id } }) { rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowItems.forEach { candidate ->
                                PartnerProfileCard(
                                    candidate = candidate,
                                    onConnect = {
                                        onStartStudyRoom(
                                            candidate.profile,
                                            candidate.profile.targetExam,
                                            candidate.profile.currentSubject
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (isWideScreen && rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showInstantMatchDialog) {
        InstantMatchmakingDialog(
            initialExam = selectedExamHub.ifBlank { primaryTargetExam },
            userExams = myExamLabels,
            allProfiles = allProfiles,
            currentUserId = currentUserId,
            defaultSubject = myProfile?.currentSubject?.ifBlank { "Focused Revision" } ?: "Focused Revision",
            hasPublishedCard = myProfile != null,
            onConnectPartner = { partner, exam, subject ->
                showInstantMatchDialog = false
                onStartStudyRoom(partner, exam, subject)
            },
            onLaunchSoloOrOpenRoom = { exam, subject ->
                showInstantMatchDialog = false
                onStartStudyRoom(null, exam, subject)
            },
            onPublishCardFirst = {
                showInstantMatchDialog = false
                showMyProfileEditor = true
            },
            onDismiss = { showInstantMatchDialog = false }
        )
    }

    if (showMyProfileEditor) {
        StudyProfileEditorDialog(
            initial = myProfile,
            defaultDisplayName = defaultDisplayName,
            suggestedExam = primaryTargetExam,
            onDismiss = { showMyProfileEditor = false },
            onSave = { name, exam, subject, mode, status, bio, visible ->
                showMyProfileEditor = false
                onUpsertMyProfile(name, exam, subject, mode, status, bio, visible)
            }
        )
    }
}

@Composable
private fun PartnerProfileCard(
    candidate: PartnerMatchCandidate,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val partner = candidate.profile
    val isSameExamMatch = candidate.examTokenOverlap > 0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                MatchCompatibilityBadge(
                    compatibilityPercent = candidate.compatibilityPercent,
                    isSameExam = isSameExamMatch
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (partner.availabilityEnum == AvailabilityStatus.ONLINE) {
                        EmeraldSuccess.copy(alpha = 0.16f)
                    } else {
                        GoldStreak.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = partner.availabilityEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (partner.availabilityEnum == AvailabilityStatus.ONLINE) EmeraldSuccess else GoldStreak,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Text(
                        text = partner.displayName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = partner.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${partner.targetExam} • ${partner.currentSubject}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (partner.bio.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = partner.bio,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = GoldStreak,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${partner.streakDays}d streak • ${partner.studyModeEnum.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onConnect,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("connect_partner_${partner.id}")
                ) {
                    Text("Connect")
                }
            }
        }
    }
}

@Composable
private fun StudyRoomView(
    room: StudyRoom,
    currentUserId: String,
    messagesState: UiState<List<StudyMessage>>,
    resourcesState: UiState<List<StudyResource>>,
    onBack: () -> Unit,
    onSendMessage: (String, String) -> Unit,
    onShareResource: (String, StudyResourceType, String) -> Unit,
    onDeleteResource: (String) -> Unit,
    onUpdateRoomFocus: (String, Long) -> Unit,
    onEndRoom: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var activeTab by remember(room.id) { mutableStateOf(RoomWorkspaceTab.CHAT) }
    var remainingSeconds by remember(room.id, room.focusMinutes) {
        mutableIntStateOf((room.focusMinutes.toInt() * 60).coerceAtLeast(300))
    }
    var timerRunning by remember(room.id) { mutableStateOf(false) }
    var messageInput by remember { mutableStateOf("") }
    var showShareDialog by remember { mutableStateOf(false) }

    var editableTopic by remember(room.id, room.currentTopic) { mutableStateOf(room.currentTopic) }
    var editableMinutes by remember(room.id, room.focusMinutes) { mutableLongStateOf(room.focusMinutes) }

    LaunchedEffect(timerRunning, remainingSeconds) {
        if (timerRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        } else if (remainingSeconds == 0 && timerRunning) {
            timerRunning = false
            onSendMessage("Completed our ${room.focusMinutes}m study sprint! Time for a short break.", "CHECKPOINT")
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formattedTimer = String.format(Locale.US, "%02d:%02d", mins, secs)
    val resourceCount = (resourcesState as? UiState.Success)?.data?.size ?: 0

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        // Room Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("room_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to partners")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.roomTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${room.targetExam} • ${room.currentTopic.ifBlank { "Live Study" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (room.roomStatus == "ACTIVE") {
                TextButton(onClick = onEndRoom, modifier = Modifier.testTag("end_study_room_button")) {
                    Icon(Icons.Rounded.StopCircle, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("End", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Compact Persistent Live Timer Banner
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = formattedTimer,
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = room.memberNames.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row {
                    IconButton(onClick = { timerRunning = !timerRunning }) {
                        Icon(
                            imageVector = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (timerRunning) "Pause timer" else "Start timer",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    IconButton(onClick = {
                        timerRunning = false
                        remainingSeconds = (room.focusMinutes.toInt() * 60).coerceAtLeast(300)
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset timer",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 3-Tab Workspace Switcher (Chat | Resources | Focus Sync)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            RoomWorkspaceTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val label = if (tab == RoomWorkspaceTab.RESOURCES && resourceCount > 0) {
                    "${tab.label} ($resourceCount)"
                } else {
                    tab.label
                }
                val icon = when (tab) {
                    RoomWorkspaceTab.CHAT -> Icons.Rounded.Forum
                    RoomWorkspaceTab.RESOURCES -> Icons.Rounded.LibraryBooks
                    RoomWorkspaceTab.FOCUS -> Icons.Rounded.Timer
                }
                FilterChip(
                    selected = selected,
                    onClick = { activeTab = tab },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("room_tab_${tab.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (activeTab) {
            RoomWorkspaceTab.CHAT -> {
                // Quick Checkpoints
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    AssistChip(
                        onClick = { onSendMessage("Starting ${room.focusMinutes}m Pomodoro sprint! Stay focused.", "CHECKPOINT") },
                        label = { Text("Start Sprint") }
                    )
                    AssistChip(
                        onClick = { onSendMessage("Completed 1 topic! Ready for quick revision Q&A.", "CHECKPOINT") },
                        label = { Text("Topic Done ✓") }
                    )
                    AssistChip(
                        onClick = { onSendMessage("Drop your toughest MCQ from today's mock!", "QUIZ_PROMPT") },
                        label = { Text("Quiz Exchange") }
                    )
                    AssistChip(
                        onClick = { onSendMessage("Let's swap our top weak topics from recent answer key analyses and revise together.", "CHECKPOINT") },
                        label = { Text("Swap Weak Topics") }
                    )
                    AssistChip(
                        onClick = { onSendMessage("Want to attempt the same ${room.targetExam} mock test and compare accuracy?", "QUIZ_PROMPT") },
                        label = { Text("Compare Mocks") }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Live Messages List
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (messagesState) {
                        UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> Text(messagesState.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            val msgs = messagesState.data
                            if (msgs.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Say hello or post a study checkpoint to begin!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(msgs, key = { it.id }) { msg ->
                                        val isMine = msg.senderId == currentUserId
                                        Row(
                                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = when {
                                                    msg.messageType == "CHECKPOINT" -> EmeraldSuccess.copy(alpha = 0.16f)
                                                    msg.messageType == "QUIZ_PROMPT" -> GoldStreak.copy(alpha = 0.18f)
                                                    isMine -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                    Text(
                                                        text = if (msg.messageType == "CHAT") msg.senderName
                                                        else "${msg.senderName} • ${msg.messageType.replace('_', ' ')}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = when {
                                                            msg.messageType != "CHAT" -> MaterialTheme.colorScheme.primary
                                                            isMine -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                            else -> MaterialTheme.colorScheme.primary
                                                        }
                                                    )
                                                    Text(
                                                        text = msg.text,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = when {
                                                            msg.messageType != "CHAT" -> MaterialTheme.colorScheme.onSurface
                                                            isMine -> MaterialTheme.colorScheme.onPrimary
                                                            else -> MaterialTheme.colorScheme.onSurface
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

                Spacer(Modifier.height(8.dp))

                // Message Composer
                if (room.roomStatus == "ACTIVE") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            placeholder = { Text("Share doubt, target, or note...") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("room_chat_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (messageInput.isNotBlank()) {
                                    onSendMessage(messageInput, "CHAT")
                                    messageInput = ""
                                }
                            },
                            modifier = Modifier.testTag("room_chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send study message",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            RoomWorkspaceTab.RESOURCES -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Shared Notes, Formulas & Links",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (room.roomStatus == "ACTIVE") {
                        FilledTonalButton(
                            onClick = { showShareDialog = true },
                            modifier = Modifier.testTag("open_share_resource_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (resourcesState) {
                        UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> Text(resourcesState.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            val itemsList = resourcesState.data
                            if (itemsList.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Rounded.LibraryBooks,
                                    title = "No shared study resources yet",
                                    subtitle = "Pin revision notes, key formulas, mock tips, or helpful PDF links here so everyone in this room stays synced in real time.",
                                    action = if (room.roomStatus == "ACTIVE") {
                                        {
                                            Button(onClick = { showShareDialog = true }) {
                                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Share First Resource")
                                            }
                                        }
                                    } else null
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(itemsList, key = { it.id }) { res ->
                                        StudyResourceCard(
                                            resource = res,
                                            isMine = res.senderId == currentUserId,
                                            onOpenLink = { url ->
                                                val ok = CredentialVaultCrypto.openSafeWebUrl(context, url)
                                                if (!ok) onShowMessage("Could not open link safely")
                                            },
                                            onCopy = {
                                                CredentialVaultCrypto.copyToClipboardSafe(
                                                    context = context,
                                                    label = res.title,
                                                    value = res.contentOrUrl,
                                                    isSensitive = false
                                                )
                                                onShowMessage("Copied ${res.title}")
                                            },
                                            onDelete = { onDeleteResource(res.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            RoomWorkspaceTab.FOCUS -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Sync Room Focus Target",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Updates sync live via Firestore for every member in this study room.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = editableTopic,
                                onValueChange = { editableTopic = it },
                                label = { Text("Current Study Topic / Chapter") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("room_focus_topic_input")
                            )
                            Text("Sprint Duration", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(25L, 50L, 90L).forEach { minsOption ->
                                    FilterChip(
                                        selected = editableMinutes == minsOption,
                                        onClick = { editableMinutes = minsOption },
                                        label = { Text("${minsOption}m") }
                                    )
                                }
                            }
                            if (room.roomStatus == "ACTIVE") {
                                Button(
                                    onClick = {
                                        onUpdateRoomFocus(editableTopic.ifBlank { "Focused Revision" }, editableMinutes)
                                        remainingSeconds = (editableMinutes.toInt() * 60).coerceAtLeast(300)
                                        timerRunning = false
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("sync_room_focus_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync Focus Topic & Timer")
                                }
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Room Members (${room.memberNames.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            room.memberNames.forEach { member ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(EmeraldSuccess))
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = member, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareDialog) {
        ShareResourceDialog(
            onDismiss = { showShareDialog = false },
            onShare = { title, type, content ->
                showShareDialog = false
                onShareResource(title, type, content)
            }
        )
    }
}

@Composable
private fun StudyResourceCard(
    resource: StudyResource,
    isMine: Boolean,
    onOpenLink: (String) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val isLink = resource.resourceTypeEnum == StudyResourceType.LINK ||
        resource.resourceTypeEnum == StudyResourceType.PDF_LINK

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (isLink) Icons.Rounded.Link else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = resource.resourceTypeEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Text(
                    text = "by ${resource.senderName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = resource.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = resource.contentOrUrl,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isLink) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isLink) {
                        TextButton(onClick = { onOpenLink(resource.contentOrUrl) }) {
                            Icon(Icons.Rounded.OpenInNew, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Link")
                        }
                    }
                    TextButton(onClick = onCopy) {
                        Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                }
                if (isMine) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete shared resource",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareResourceDialog(
    onDismiss: () -> Unit,
    onShare: (String, StudyResourceType, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var resourceType by remember { mutableStateOf(StudyResourceType.NOTE) }
    var content by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val isLink = resourceType == StudyResourceType.LINK || resourceType == StudyResourceType.PDF_LINK

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Study Resource") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("Resource Type", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    StudyResourceType.entries.forEach { t ->
                        FilterChip(
                            selected = resourceType == t,
                            onClick = { resourceType = t; errorText = null },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Title *") },
                    placeholder = { Text("e.g., OS Deadlock Formula Sheet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("share_resource_title_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it; errorText = null },
                    label = { Text(if (isLink) "Public HTTPS Link *" else "Note / Formula / Tip *") },
                    placeholder = { Text(if (isLink) "https://..." else "Key revision summary, shortcut, or trick...") },
                    minLines = if (isLink) 1 else 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("share_resource_content_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanContent = content.trim()
                    if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
                        errorText = "Please enter both a title and content."
                        return@Button
                    }
                    if (isLink) {
                        val normalized = if (!cleanContent.contains("://") && cleanContent.contains(".")) {
                            "https://$cleanContent"
                        } else {
                            cleanContent
                        }
                        if (!CredentialVaultCrypto.isSafeWebUrl(normalized)) {
                            errorText = "Please enter a valid public https:// or http:// link."
                            return@Button
                        }
                    }
                    onShare(cleanTitle, resourceType, cleanContent)
                },
                modifier = Modifier.testTag("confirm_share_resource_button")
            ) {
                Text("Share to Room")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StudyProfileEditorDialog(
    initial: StudyProfile?,
    defaultDisplayName: String,
    suggestedExam: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, StudyMode, AvailabilityStatus, String, Boolean) -> Unit
) {
    var displayName by remember { mutableStateOf(initial?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName) }
    var targetExam by remember { mutableStateOf(initial?.targetExam?.ifBlank { suggestedExam } ?: suggestedExam) }
    var currentSubject by remember { mutableStateOf(initial?.currentSubject ?: "Polity & Mock Analysis") }
    var studyMode by remember { mutableStateOf(initial?.studyModeEnum ?: StudyMode.POMODORO) }
    var availability by remember { mutableStateOf(initial?.availabilityEnum ?: AvailabilityStatus.ONLINE) }
    var bio by remember { mutableStateOf(initial?.bio ?: "Looking for focused 50/10 study sprints and daily accountability.") }
    var publicVisible by remember { mutableStateOf(initial?.publicVisible ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your Study Partner Card") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Zero PII shared — only your study handle, exam, and topic appear publicly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name / Handle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetExam,
                    onValueChange = { targetExam = it },
                    label = { Text("Target Exam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currentSubject,
                    onValueChange = { currentSubject = it },
                    label = { Text("Studying Right Now") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Study Mode", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    StudyMode.entries.forEach { m ->
                        FilterChip(
                            selected = studyMode == m,
                            onClick = { studyMode = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Text("Availability", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    AvailabilityStatus.entries.forEach { st ->
                        FilterChip(
                            selected = availability == st,
                            onClick = { availability = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Study Goal Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Visible for Instant Match")
                    Switch(checked = publicVisible, onCheckedChange = { publicVisible = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(displayName, targetExam, currentSubject, studyMode, availability, bio, publicVisible)
                }
            ) {
                Text("Publish Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
