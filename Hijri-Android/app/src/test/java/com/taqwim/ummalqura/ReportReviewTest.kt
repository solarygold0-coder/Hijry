package com.taqwim.ummalqura

import android.app.*
import android.content.*
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.taqwim.ummalqura.ui.PrivacyInformation
import com.taqwim.ummalqura.weather.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,31,36])
class ReportReviewTest {
    private val c=RuntimeEnvironment.getApplication()
    @Before fun setup() {
        BackgroundMaintenance.prefs(c).edit().clear().commit()
        if(android.os.Build.VERSION.SDK_INT>=33)shadowOf(c).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    @Test fun upgradeRetiresOnlyDiagnosticAlarmsAndNotifications() {
        val alarms=c.getSystemService(AlarmManager::class.java)
        val manager=c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("hijri_background_test","test",NotificationManager.IMPORTANCE_DEFAULT))
        manager.createNotificationChannel(NotificationChannel(WeatherUpdates.CHANNEL,"weather",NotificationManager.IMPORTANCE_DEFAULT))
        val old=PendingIntent.getBroadcast(c,0,Intent(c,BackgroundMaintenanceReceiver::class.java).setAction("com.taqwim.ummalqura.BACKGROUND_TEST"),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val weatherTest=PendingIntent.getBroadcast(c,4814,Intent(c,WeatherNoticeReceiver::class.java).setAction("com.taqwim.ummalqura.WEATHER_NOTICE").setData(Uri.parse("hijri://weather/test")),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val real=PendingIntent.getBroadcast(c,4813,Intent(c,WeatherNoticeReceiver::class.java).setAction("com.taqwim.ummalqura.WEATHER_NOTICE").setData(Uri.parse("hijri://weather/tomorrow")),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        listOf(old,weatherTest,real).forEach {alarms.set(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+60_000,it)}
        fun post(tag: String,id: Int,channel: String) {manager.notify(tag,id,NotificationCompat.Builder(c,channel).setSmallIcon(R.drawable.ic_calendar).setContentTitle("notice").build())}
        post("background-test",4912,"hijri_background_test");post("weather:preview:fixture",4811,WeatherUpdates.CHANNEL);post("weather:tomorrow:fixture",4811,WeatherUpdates.CHANNEL)
        BackgroundMaintenance.retireDiagnostics(c)
        assertEquals(listOf(real),shadowOf(alarms).scheduledAlarms.map {it.operation})
        assertNull(manager.getNotificationChannel("hijri_background_test"))
        assertNotNull(manager.getNotificationChannel(WeatherUpdates.CHANNEL))
        assertEquals(listOf("weather:tomorrow:fixture"),manager.activeNotifications.map {it.tag})
        BackgroundMaintenance.retireDiagnostics(c)
        assertEquals(listOf(real),shadowOf(alarms).scheduledAlarms.map {it.operation})
    }
    @Test fun legacyWeatherTestsCannotBypassRealReminderTiming() {
        val action="com.taqwim.ummalqura.WEATHER_NOTICE"
        assertFalse(WeatherNoticeAlarm.matches(Intent(action).setData(Uri.parse("hijri://weather/test"))))
        assertFalse(WeatherNoticeAlarm.matches(Intent(action).putExtra("background_test",true)))
        assertTrue(WeatherNoticeAlarm.matches(Intent(action).setData(Uri.parse("hijri://weather/tomorrow"))))
    }
    @Test fun unknownBroadcastsDoNotRegisterMaintenanceOrWeatherJobs() {
        val before=c.getSystemService(android.app.job.JobScheduler::class.java).allPendingJobs.size
        BackgroundMaintenanceReceiver().onReceive(c,Intent("unrelated.action"))
        WeatherBootReceiver().onReceive(c,Intent("unrelated.action"))
        assertEquals(before,c.getSystemService(android.app.job.JobScheduler::class.java).allPendingJobs.size)
    }
    @Test fun privacyExplanationIsAvailableInBothSupportedLanguages() {
        for(language in AppLanguage.entries) {
            AppLanguage.select(c,language)
            val items=PrivacyInformation.sections()
            assertEquals(5,items.size);assertTrue(items.all {it.first.isNotBlank() && it.second.isNotBlank()})
            assertTrue(items.any {"Open-Meteo" in it.second})
            assertTrue(items.any {if(language==AppLanguage.ARABIC)"لا يُرفع تلقائيًا" in it.second else "not uploaded automatically" in it.second})
        }
        AppLanguage.select(c,AppLanguage.ARABIC)
    }
}
