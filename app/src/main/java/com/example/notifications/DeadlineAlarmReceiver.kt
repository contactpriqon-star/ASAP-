package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DeadlineAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "ASAP Exam Reminder"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "Check your upcoming exam milestone in ASAP."
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, System.currentTimeMillis().toInt())
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: DeadlineNotificationHelper.CHANNEL_ID
        DeadlineNotificationHelper.showImmediateNotification(
            context = context,
            notificationId = notifId,
            title = title,
            body = body,
            channelId = channelId
        )
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
    }
}
