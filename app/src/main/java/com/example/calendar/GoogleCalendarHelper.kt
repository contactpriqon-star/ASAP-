package com.example.calendar

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.net.toUri
import com.example.data.ExamApplication
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object GoogleCalendarHelper {

    fun openInsertCalendarEvent(
        context: Context,
        app: ExamApplication,
        milestoneLabel: String,
        eventEpochMs: Long
    ): Boolean {
        if (eventEpochMs <= 0L) return false
        val safeDescription = buildSafeEventDescription(app, milestoneLabel)
        val title = "[ASAP] ${app.examName} — $milestoneLabel"

        val nativeIntent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, eventEpochMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, eventEpochMs + 60L * 60L * 1000L)
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, safeDescription)
            putExtra(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_BUSY)
        }
        val launchedNative = try {
            context.startActivity(nativeIntent)
            true
        } catch (_: Exception) {
            false
        }
        if (launchedNative) return true

        // Fallback to Google Calendar web template if no local Calendar provider app is installed
        return openGoogleCalendarWebTemplate(context, title, safeDescription, eventEpochMs)
    }

    fun buildSafeEventDescription(app: ExamApplication, milestoneLabel: String): String = buildString {
        appendLine("Milestone: $milestoneLabel")
        appendLine("Tracked in ASAP — Aspirant Study & Application Planner")
        if (app.conductingBody.isNotBlank()) appendLine("Conducting Body: ${app.conductingBody}")
        if (app.applicationNumber.isNotBlank()) appendLine("Application ID: ${app.applicationNumber}")
        if (app.portalUrl.isNotBlank()) appendLine("Official Portal: ${app.portalUrl}")
        appendLine("Current Status: ${app.statusEnum.label}")
        appendLine("(Portal password remains encrypted inside your ASAP Firestore Vault.)")
    }

    private fun openGoogleCalendarWebTemplate(
        context: Context,
        title: String,
        description: String,
        startEpochMs: Long
    ): Boolean {
        return try {
            val utcFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val startStr = utcFmt.format(Date(startEpochMs))
            val endStr = utcFmt.format(Date(startEpochMs + 60L * 60L * 1000L))
            val url = "https://calendar.google.com/calendar/render?action=TEMPLATE" +
                "&text=${Uri.encode(title)}" +
                "&dates=${Uri.encode("$startStr/$endStr")}" +
                "&details=${Uri.encode(description)}"
            val webIntent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(webIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
