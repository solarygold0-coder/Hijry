package com.taqwim.ummalqura

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LockScreenDateTest {
    @Test
    fun upgradeRemovesOldDateNotificationAndChannel() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = "hijri_lock_screen_date"
        manager.createNotificationChannel(NotificationChannel(channel, "Date", NotificationManager.IMPORTANCE_LOW))
        manager.notify(608, Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_calendar).setContentTitle("Date").build())

        LegacyDateNotification.remove(context)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
        assertNull(manager.getNotificationChannel(channel))
    }
}
