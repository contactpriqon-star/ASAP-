package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ExamApplication
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExamMilestoneType(
    val slot: Int,
    val shortLabel: String,
    val fullLabel: String,
    val channelId: String
) {
    LAST_DATE(
        slot = 1,
        shortLabel = "Last Date",
        fullLabel = "Application Last Date",
        channelId = DeadlineNotificationHelper.CHANNEL_LAST_DATES
    ),
    ADMIT_CARD(
        slot = 2,
        shortLabel = "Admit Card",
        fullLabel = "Admit Card Release",
        channelId = DeadlineNotificationHelper.CHANNEL_ADMIT_CARDS
    ),
    EXAM_DAY(
        slot = 3,
        shortLabel = "Exam Day",
        fullLabel = "Exam Date",
        channelId = DeadlineNotificationHelper.CHANNEL_ID
    ),
    RESULT(
        slot = 4,
        shortLabel = "Result",
        fullLabel = "Result Announcement",
        channelId = DeadlineNotificationHelper.CHANNEL_RESULTS
    )
}

data class UpcomingExamMilestone(
    val app: ExamApplication,
    val type: ExamMilestoneType,
    val epochMs: Long
)

object DeadlineNotificationHelper {

    const val CHANNEL_ID = "asap_exam_deadlines"
    const val CHANNEL_LAST_DATES = "asap_last_dates"
    const val CHANNEL_ADMIT_CARDS = "asap_admit_cards"
    const val CHANNEL_RESULTS = "asap_results"

    private const val CHANNEL_NAME_GENERAL = "Exam Day & General Alerts"
    private const val CHANNEL_NAME_LAST_DATES = "Application Last Dates"
    private const val CHANNEL_NAME_ADMIT_CARDS = "Admit Card Releases"
    private const val CHANNEL_NAME_RESULTS = "Result Announcements"

    private val LEAD_STAGES = listOf(
        Triple("7 days away", 7L * 24L * 60L * 60L * 1000L, 1),
        Triple("Tomorrow", 24L * 60L * 60L * 1000L, 2),
        Triple("In 2 hours", 2L * 60L * 60L * 1000L, 3)
    )

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_LAST_DATES,
                    CHANNEL_NAME_LAST_DATES,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Automated reminders before exam application form closing dates"
                },
                NotificationChannel(
                    CHANNEL_ADMIT_CARDS,
                    CHANNEL_NAME_ADMIT_CARDS,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Automated alerts when exam admit cards are scheduled for release"
                },
                NotificationChannel(
                    CHANNEL_RESULTS,
                    CHANNEL_NAME_RESULTS,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Automated notifications for exam result announcements"
                },
                NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME_GENERAL,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Exam day countdowns and ASAP system alerts"
                }
            )
            manager.createNotificationChannels(channels)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun extractAllMilestones(app: ExamApplication): List<UpcomingExamMilestone> = listOf(
        UpcomingExamMilestone(app, ExamMilestoneType.LAST_DATE, app.lastDateEpochMs),
        UpcomingExamMilestone(app, ExamMilestoneType.ADMIT_CARD, app.admitCardDateEpochMs),
        UpcomingExamMilestone(app, ExamMilestoneType.EXAM_DAY, app.examDateEpochMs),
        UpcomingExamMilestone(app, ExamMilestoneType.RESULT, app.resultDateEpochMs)
    ).filter { it.epochMs > 0L }

    fun extractUpcomingMilestones(
        applications: List<ExamApplication>,
        nowMs: Long = System.currentTimeMillis()
    ): List<UpcomingExamMilestone> {
        return applications
            .flatMap { extractAllMilestones(it) }
            .filter { it.epochMs > nowMs }
            .sortedBy { it.epochMs }
    }

    fun countPendingAutomatedReminders(
        applications: List<ExamApplication>,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        var total = 0
        applications.forEach { app ->
            if (!app.alertsEnabled) return@forEach
            extractAllMilestones(app).forEach { milestone ->
                if (milestone.epochMs <= nowMs) return@forEach
                LEAD_STAGES.forEach { (_, leadMs, stageSlot) ->
                    val triggerAt = milestone.epochMs - leadMs
                    if (triggerAt > nowMs + 30_000L || stageSlot == 3) {
                        total++
                    }
                }
            }
        }
        return total
    }

    fun showImmediateNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        channelId: String = CHANNEL_ID
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun alarmRequestCode(appKey: String, milestoneSlot: Int, stageSlot: Int): Int {
        val baseHash = (appKey.hashCode() and 0x7FFFFFFF) % 100_000
        return baseHash * 100 + milestoneSlot * 10 + stageSlot
    }

    fun cancelApplicationReminders(
        context: Context,
        applicationId: String,
        fallbackExamName: String = ""
    ) {
        val appKey = applicationId.ifBlank { fallbackExamName }
        if (appKey.isBlank()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ExamMilestoneType.entries.forEach { milestoneType ->
            LEAD_STAGES.forEach { (_, _, stageSlot) ->
                val requestCode = alarmRequestCode(appKey, milestoneType.slot, stageSlot)
                val intent = Intent(context, DeadlineAlarmReceiver::class.java)
                val existing = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (existing != null) {
                    alarmManager.cancel(existing)
                    existing.cancel()
                }
            }
        }
    }

    fun scheduleApplicationReminders(context: Context, app: ExamApplication): Int {
        ensureChannel(context)
        val appKey = app.id.ifBlank { app.examName }
        // Always cancel stale alarms first so edited or cleared dates never misfire
        cancelApplicationReminders(context, app.id, app.examName)
        if (!app.alertsEnabled || appKey.isBlank()) return 0

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        var scheduledCount = 0

        val milestones = extractAllMilestones(app)
        for (milestone in milestones) {
            if (milestone.epochMs <= now) continue
            for ((leadText, leadMs, stageSlot) in LEAD_STAGES) {
                val triggerAt = milestone.epochMs - leadMs
                if (triggerAt <= now + 30_000L && stageSlot < 3) continue
                val actualTrigger = triggerAt.coerceAtLeast(now + 60_000L)
                val requestCode = alarmRequestCode(appKey, milestone.type.slot, stageSlot)
                val title = "ASAP ${milestone.type.fullLabel} ($leadText): ${app.examName}"
                val body = "${milestone.type.fullLabel} on ${dateFmt.format(Date(milestone.epochMs))}. App ID: ${
                    app.applicationNumber.ifBlank { "Saved in ASAP Vault" }
                }"

                val intent = Intent(context, DeadlineAlarmReceiver::class.java).apply {
                    putExtra(DeadlineAlarmReceiver.EXTRA_TITLE, title)
                    putExtra(DeadlineAlarmReceiver.EXTRA_BODY, body)
                    putExtra(DeadlineAlarmReceiver.EXTRA_NOTIF_ID, requestCode)
                    putExtra(DeadlineAlarmReceiver.EXTRA_CHANNEL_ID, milestone.type.channelId)
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, actualTrigger, pendingIntent)
                scheduledCount++
            }
        }
        return scheduledCount
    }

    fun rescheduleAllApplications(context: Context, applications: List<ExamApplication>): Int {
        ensureChannel(context)
        var total = 0
        applications.forEach { app ->
            if (app.alertsEnabled) {
                total += scheduleApplicationReminders(context, app)
            } else {
                cancelApplicationReminders(context, app.id, app.examName)
            }
        }
        return total
    }
}
