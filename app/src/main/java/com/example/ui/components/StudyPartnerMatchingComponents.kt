package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AvailabilityStatus
import com.example.data.StudyMode
import com.example.data.StudyProfile
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

data class PartnerMatchCandidate(
    val profile: StudyProfile,
    val compatibilityPercent: Int,
    val examTokenOverlap: Int,
    val matchReasons: List<String>
)

private val POPULAR_EXAM_HUBS = listOf(
    "UPSC CSE",
    "SSC CGL",
    "GATE",
    "NEET",
    "JEE",
    "Banking / IBPS",
    "CAT",
    "State PSC"
)

fun tokenizeExamString(text: String): Set<String> {
    val stopWords = setOf(
        "exam", "test", "2024", "2025", "2026", "2027", "2028",
        "prep", "general", "competitive", "other", "and", "the", "for"
    )
    return text.lowercase(Locale.US)
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 2 && it !in stopWords }
        .toSet()
}

fun rankStudyPartnerCandidates(
    candidates: List<StudyProfile>,
    currentUserId: String,
    targetExamQuery: String,
    myExamTokens: Set<String>,
    preferredMode: StudyMode?
): List<PartnerMatchCandidate> {
    val queryTokens = tokenizeExamString(targetExamQuery)
    val effectiveTokens = if (queryTokens.isNotEmpty()) queryTokens else myExamTokens

    return candidates
        .filter { it.userId != currentUserId }
        .map { partner ->
            val partnerTokens = tokenizeExamString("${partner.targetExam} ${partner.currentSubject}")
            val overlap = partnerTokens.intersect(effectiveTokens).size
            val exactExamHit = targetExamQuery.isNotBlank() &&
                partner.targetExam.contains(targetExamQuery, ignoreCase = true)

            var score = 42
            val reasons = mutableListOf<String>()

            if (exactExamHit || overlap > 0) {
                score += if (exactExamHit) 34 else (overlap * 18).coerceAtMost(32)
                reasons += "Same Exam"
            }
            if (partner.availabilityEnum == AvailabilityStatus.ONLINE) {
                score += 14
                reasons += "Online Now"
            } else if (partner.availabilityEnum == AvailabilityStatus.IN_SESSION) {
                score += 6
                reasons += "In Session"
            }
            if (preferredMode != null && partner.studyModeEnum == preferredMode) {
                score += 10
                reasons += partner.studyModeEnum.label
            }
            if (partner.streakDays >= 5L) {
                score += 4
                reasons += "${partner.streakDays}d Streak"
            }

            PartnerMatchCandidate(
                profile = partner,
                compatibilityPercent = score.coerceIn(40, 99),
                examTokenOverlap = if (exactExamHit) maxOf(overlap, 1) else overlap,
                matchReasons = reasons.ifEmpty { listOf(partner.studyModeEnum.label) }
            )
        }
        .sortedWith(
            compareByDescending<PartnerMatchCandidate> { it.examTokenOverlap > 0 }
                .thenByDescending { it.compatibilityPercent }
                .thenByDescending { it.profile.availabilityEnum == AvailabilityStatus.ONLINE }
                .thenByDescending { it.profile.streakDays }
        )
}

@Composable
fun QuickAvailabilityStatusBar(
    myProfile: StudyProfile?,
    primaryTargetExam: String,
    onQuickChangeStatus: (AvailabilityStatus) -> Unit,
    onOpenFullEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    val statusColor = when (myProfile?.availabilityEnum) {
                        AvailabilityStatus.ONLINE -> EmeraldSuccess
                        AvailabilityStatus.IN_SESSION -> GoldStreak
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (myProfile == null) "Publish Study Beacon" else "Your Live Match Status",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (myProfile == null) {
                                "Go live for $primaryTargetExam so peers can match with you"
                            } else {
                                "${myProfile.targetExam} • ${myProfile.currentSubject} • ${myProfile.studyModeEnum.label}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onOpenFullEditor,
                    modifier = Modifier.testTag("quick_edit_study_beacon_button")
                ) {
                    Text(if (myProfile == null) "Set Up" else "Edit")
                }
            }

            if (myProfile != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    AvailabilityStatus.entries.forEach { st ->
                        val selected = myProfile.availabilityEnum == st
                        FilterChip(
                            selected = selected,
                            onClick = { if (!selected) onQuickChangeStatus(st) },
                            label = { Text(st.label) },
                            modifier = Modifier.testTag("availability_chip_${st.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExamHubQuickFilterRow(
    userExams: List<String>,
    selectedExam: String,
    allProfiles: List<StudyProfile>,
    currentUserId: String,
    onSelectExam: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hubChips = remember(userExams) {
        (userExams + POPULAR_EXAM_HUBS)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.US) }
            .take(10)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        FilterChip(
            selected = selectedExam.isBlank(),
            onClick = { onSelectExam("") },
            label = { Text("All Exams") },
            modifier = Modifier.testTag("exam_hub_chip_all")
        )
        hubChips.forEach { examLabel ->
            val tokens = tokenizeExamString(examLabel)
            val count = allProfiles.count { p ->
                p.userId != currentUserId &&
                    (p.targetExam.contains(examLabel, ignoreCase = true) ||
                        tokenizeExamString("${p.targetExam} ${p.currentSubject}").intersect(tokens).isNotEmpty())
            }
            val selected = selectedExam.equals(examLabel, ignoreCase = true)
            FilterChip(
                selected = selected,
                onClick = { onSelectExam(if (selected) "" else examLabel) },
                label = {
                    Text(if (count > 0) "$examLabel ($count)" else examLabel)
                },
                modifier = Modifier.testTag("exam_hub_chip_${examLabel.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "_")}")
            )
        }
    }
}

@Composable
fun InstantMatchmakingDialog(
    initialExam: String,
    userExams: List<String>,
    allProfiles: List<StudyProfile>,
    currentUserId: String,
    defaultSubject: String,
    hasPublishedCard: Boolean,
    onConnectPartner: (StudyProfile, String, String) -> Unit,
    onLaunchSoloOrOpenRoom: (String, String) -> Unit,
    onPublishCardFirst: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedExam by remember(initialExam) { mutableStateOf(initialExam.ifBlank { "UPSC CSE" }) }
    var selectedMode by remember { mutableStateOf<StudyMode?>(null) }
    var scanning by remember(selectedExam, selectedMode) { mutableStateOf(true) }

    LaunchedEffect(selectedExam, selectedMode) {
        scanning = true
        delay(650L)
        scanning = false
    }

    val examOptions = remember(userExams, initialExam) {
        (listOf(initialExam) + userExams + POPULAR_EXAM_HUBS)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.US) }
            .take(8)
    }

    val topCandidates = remember(allProfiles, currentUserId, selectedExam, selectedMode) {
        rankStudyPartnerCandidates(
            candidates = allProfiles,
            currentUserId = currentUserId,
            targetExamQuery = selectedExam,
            myExamTokens = tokenizeExamString(selectedExam),
            preferredMode = selectedMode
        ).take(3)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val radarWave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_wave_1"
    )
    val radarWave2 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_wave_2"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Instant Study Match", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Pick your target exam & study vibe to pair instantly with aspirants preparing for the same exam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Target exam chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    examOptions.forEach { exam ->
                        FilterChip(
                            selected = selectedExam.equals(exam, ignoreCase = true),
                            onClick = { selectedExam = exam },
                            label = { Text(exam) }
                        )
                    }
                }

                // Preferred study mode chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedMode == null,
                        onClick = { selectedMode = null },
                        label = { Text("Any Mode") }
                    )
                    StudyMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = if (selectedMode == mode) null else mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (scanning) {
                    // Animated Canvas Radar Scanner
                    val primaryColor = MaterialTheme.colorScheme.primary
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        Canvas(modifier = Modifier.size(100.dp)) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxR = size.minDimension / 2f
                            listOf(radarWave1, radarWave2 % 1f).forEach { w ->
                                drawCircle(
                                    color = primaryColor.copy(alpha = (1f - w) * 0.45f),
                                    radius = maxR * w,
                                    center = center,
                                    style = Stroke(width = 3.5f)
                                )
                            }
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.16f),
                                radius = maxR * 0.34f,
                                center = center
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "Scanning live $selectedExam aspirants...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                } else if (topCandidates.isNotEmpty()) {
                    Text(
                        text = "Top Instant Matches (${topCandidates.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    topCandidates.forEach { candidate ->
                        val p = candidate.profile
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (candidate.examTokenOverlap > 0) EmeraldSuccess.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                    ) {
                                        Text(
                                            text = p.displayName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = p.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${p.targetExam} • ${p.currentSubject}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = EmeraldSuccess.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${candidate.compatibilityPercent}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = EmeraldSuccess,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        candidate.matchReasons.take(2).forEach { reason ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = reason,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = { onConnectPartner(p, p.targetExam, p.currentSubject) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("instant_match_connect_${p.id}")
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Connect")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = CyanSpark,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "No online $selectedExam peers right now",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (hasPublishedCard) {
                                    "Your Study Beacon is live! Launch a focused $selectedExam study room now while peers come online."
                                } else {
                                    "Publish your Study Card so other $selectedExam aspirants can instantly find and match with you."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!hasPublishedCard) {
                                    OutlinedButton(onClick = onPublishCardFirst) {
                                        Text("Publish Card")
                                    }
                                }
                                FilledTonalButton(
                                    onClick = { onLaunchSoloOrOpenRoom(selectedExam, defaultSubject) },
                                    modifier = Modifier.testTag("instant_match_launch_room_button")
                                ) {
                                    Text("Start Room")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun MatchCompatibilityBadge(
    compatibilityPercent: Int,
    isSameExam: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isSameExam) EmeraldSuccess else CyanSpark
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (isSameExam) Icons.Rounded.AutoAwesome else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (isSameExam) "$compatibilityPercent% Same Exam" else "$compatibilityPercent% Match",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
