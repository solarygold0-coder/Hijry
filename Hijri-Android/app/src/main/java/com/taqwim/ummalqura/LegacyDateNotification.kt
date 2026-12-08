package com.taqwim.ummalqura

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

internal object LegacyDateNotification {
    fun remove(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(608)
        manager.deleteNotificationChannel("hijri_lock_screen_date")

        val intent = Intent("com.taqwim.ummalqura.LOCK_SCREEN_DATE")
            .setClassName(context.packageName, "com.taqwim.ummalqura.LockScreenDateReceiver")
        val pending = PendingIntent.getBroadcast(context, 608, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) {
            context.getSystemService(AlarmManager::class.java).cancel(pending)
            pending.cancel()
        }
    }
}
