package com.taqwim.ummalqura

import android.app.*
import android.content.*
import com.taqwim.ummalqura.weather.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,31,36])
class IdleDeliveryTest {
    private val c: Context get()=RuntimeEnvironment.getApplication()
    @Before fun setup() {
        Cal.initialize(c.assets.open("ummalqura.bin"))
        if(android.os.Build.VERSION.SDK_INT>=33)shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        OccasionPreferences.prefs(c).edit().clear().putInt("minute",0).commit()
        WeatherStore.prefs(c).edit().clear().commit()
        BackgroundMaintenance.prefs(c).edit().clear().commit()
    }
    private fun cachedWeather() {
        val now=System.currentTimeMillis()
        val pos=WeatherPosition(24.7,46.7,10f,now)
        WeatherStore.savePosition(c,pos)
        WeatherStore.prefs(c).edit().putInt("tomorrow_minute",0).commit()
        val today=Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Riyadh")).toLocalDate()
        val next=today.plusDays(1).atStartOfDay(ZoneId.of("Asia/Riyadh")).toEpochSecond()
        val raw="""{"timezone":"Asia/Riyadh","current":{"time":${now/1000}},"hourly":{"time":[${now/1000}],"weather_code":[61]},"daily":{"time":[$next],"temperature_2m_min":[20],"temperature_2m_max":[30],"weather_code":[0]}}"""
        // Older than card freshness, but inside validated hazard/summary cache windows.
        WeatherStore.save(c,raw,pos.key,now-2*3_600_000L)
    }
    @Test fun localWakeDeliversSummaryAndHazardWithoutNetworkJobOrActivity() {
        cachedWeather()
        BackgroundMaintenance.deliverLocal(c)
        val notices=c.getSystemService(NotificationManager::class.java).activeNotifications
        assertTrue(notices.any {it.tag?.startsWith("weather:tomorrow:")==true})
        assertTrue(notices.any {it.tag=="weather:24.70,46.70"})
        assertTrue(notices.none {it.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE !=0 && it.tag?.startsWith("weather:")==true})
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)
        val count=notices.count {it.tag?.startsWith("weather:")==true}
        BackgroundMaintenance.deliverLocal(c)
        assertEquals(count,c.getSystemService(NotificationManager::class.java).activeNotifications.count {it.tag?.startsWith("weather:")==true})
    }
    @Test fun midnightReceiverPerformsLocalDeliveryRatherThanOnlyDeferringToJob() {
        cachedWeather()
        BackgroundMaintenanceReceiver().onReceive(c,Intent(BackgroundMaintenance.MIDNIGHT))
        assertTrue(c.getSystemService(NotificationManager::class.java).activeNotifications.any {it.tag?.startsWith("weather:tomorrow:")==true})
    }
    @Test fun provisionalOccasionAlarmRetriesUntilTheScanCompletes() {
        // A fixed midday instant: within 30 minutes of the midnight check time the next regular
        // check correctly comes before the retry, so the real clock made this test fail nightly.
        val zone=ZoneId.systemDefault();val today=LocalDate.now(zone)
        val at=today.atTime(12,0).atZone(zone).toInstant();val now=at.toEpochMilli()
        OccasionPreferences.prefs(c).edit().putLong("scan_completed_day",today.minusDays(1).toEpochDay())
            .putInt("scan_minute",0).commit()
        OccasionNotifications.armNext(c,at)
        val retry=BackgroundMaintenance.prefs(c).getLong("occasions_target",0)
        assertTrue(retry in (now+29*60_000L)..(now+31*60_000L))
        OccasionNotifications.checkNow(c,at)
        assertEquals(today.toEpochDay(),OccasionPreferences.prefs(c).getLong("scan_completed_day",0))
        val next=BackgroundMaintenance.prefs(c).getLong("occasions_target",0)
        assertTrue(next>retry)
    }
    @Test fun cacheTooOldDoesNotInventWeatherOrMarkItDelivered() {
        cachedWeather()
        val file=java.io.File(c.noBackupFilesDir,"weather_cache.json")
        val data=org.json.JSONObject(file.readText()).put("fetchedAt",System.currentTimeMillis()-13*3_600_000L)
        file.writeText(data.toString())
        BackgroundMaintenance.deliverLocal(c)
        assertTrue(c.getSystemService(NotificationManager::class.java).activeNotifications.none {it.tag?.startsWith("weather:")==true})
        assertFalse(WeatherStore.prefs(c).contains("tomorrow_sent_24.70,46.70"))
    }
    @Test fun undeliveredPayrollIsRecoveredAfterMidnightWithoutOpeningApp() {
        val today=LocalDate.of(2026,11,25)
        val now=today.atTime(0,5).atZone(ZoneId.systemDefault()).toInstant()
        OccasionPreferences.prefs(c).edit().putInt("minute",540).putInt("scan_minute",540)
            .putLong("scan_completed_day",today.minusDays(2).toEpochDay()).commit()
        com.taqwim.ummalqura.appointments.AlarmStorage.prefs(c,"company_payroll").edit().putInt("ARAMCO_day",24).commit()
        OccasionNotifications.checkNow(c,now)
        val tag="occasion:company:ARAMCO|${today.minusDays(1).toEpochDay()}|0"
        val manager=c.getSystemService(NotificationManager::class.java)
        val notice=manager.activeNotifications.single {it.tag==tag}
        assertTrue(notice.notification.extras.getString(Notification.EXTRA_TITLE)!!.startsWith("تذكير متأخر:"))
        assertEquals(today.minusDays(1).toEpochDay(),OccasionPreferences.prefs(c).getLong("scan_completed_day",0))
        // Dismissing a delivered catch-up does not cause it to reappear on the next wake.
        manager.cancel(tag,notice.id)
        OccasionNotifications.checkNow(c,now.plusSeconds(120))
        assertTrue(manager.activeNotifications.none {it.tag==tag})
    }
    @Test fun mansionSeenBeforeReminderTimeRemainsPendingAcrossMidnight() {
        val boundary=LocalDate.of(2026,11,24)
        val morning=boundary.atTime(0,5).atZone(ZoneId.systemDefault()).toInstant()
        OccasionPreferences.prefs(c).edit().putInt("minute",540).commit()
        OccasionNotifications.checkNow(c,morning)
        assertEquals(boundary.toEpochDay(),OccasionPreferences.prefs(c).getLong("season_pending_start",0))
        assertTrue(OccasionNotifications.candidates(c,boundary.plusDays(1)).any {it.id=="season"})
        OccasionNotifications.checkNow(c,boundary.plusDays(1).atTime(9,0).atZone(ZoneId.systemDefault()).toInstant())
        assertFalse(OccasionPreferences.prefs(c).contains("season_pending_start"))
        assertTrue(OccasionNotifications.candidates(c,boundary.plusDays(2)).none {it.id=="season"})
    }
}
