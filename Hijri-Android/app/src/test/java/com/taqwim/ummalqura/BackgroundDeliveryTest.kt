package com.taqwim.ummalqura

import android.app.*
import android.app.job.JobScheduler
import android.content.Context
import com.taqwim.ummalqura.appointments.AlarmStorage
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
class BackgroundDeliveryTest {
    private lateinit var c: Context
    @Before fun setup() {
        c=RuntimeEnvironment.getApplication()
        Cal.initialize(c.assets.open("ummalqura.bin"))
        if(android.os.Build.VERSION.SDK_INT>=33)shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    @Test fun durableRepairJobIsPersistedAndHasNoNetworkDependency() {
        BackgroundMaintenance.schedule(c)
        val job=c.getSystemService(JobScheduler::class.java).getPendingJob(BackgroundMaintenance.JOB)!!
        assertTrue(job.isPersisted)
        assertEquals(60*60_000L,job.intervalMillis)
        @Suppress("DEPRECATION")
        val network=job.networkType
        assertEquals(android.app.job.JobInfo.NETWORK_TYPE_NONE,network)
        assertTrue(shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.any {
            shadowOf(it.operation).savedIntent.action==BackgroundMaintenance.MIDNIGHT
        })
    }
    @Test fun dailyWeatherAlarmIsRecreatedWhenOnlyItsSavedTimestampSurvives() {
        WeatherStore.savePosition(c,WeatherPosition(24.7,46.7,10f,System.currentTimeMillis()))
        WeatherNoticeAlarm.schedule(c)
        val manager=c.getSystemService(AlarmManager::class.java)
        val before=shadowOf(manager).scheduledAlarms.single()
        val target=WeatherStore.prefs(c).getLong("notice_target",0)
        manager.cancel(checkNotNull(before.operation))
        assertTrue(shadowOf(manager).scheduledAlarms.isEmpty())
        WeatherNoticeAlarm.schedule(c)
        assertEquals(1,shadowOf(manager).scheduledAlarms.size)
        assertEquals(target,WeatherStore.prefs(c).getLong("notice_target",0))
    }
    @Test fun hazardAlarmIsRecreatedWithoutPushingItsDeadlineForward() {
        WeatherStore.savePosition(c,WeatherPosition(24.7,46.7,10f,System.currentTimeMillis()))
        WeatherHazardAlarm.schedule(c)
        val manager=c.getSystemService(AlarmManager::class.java)
        val previous=shadowOf(manager).scheduledAlarms.single()
        val target=WeatherStore.prefs(c).getLong("hazard_target",0)
        manager.cancel(checkNotNull(previous.operation))
        WeatherHazardAlarm.schedule(c)
        assertEquals(1,shadowOf(manager).scheduledAlarms.size)
        assertEquals(target,WeatherStore.prefs(c).getLong("hazard_target",0))
    }
    @Test fun damagedCustomPayrollCannotBlockOtherOccasionsOrTheirSchedule() {
        OccasionPreferences.prefs(c).edit().putInt("minute",0).commit()
        AlarmStorage.prefs(c,"company_payroll").edit().putString("ARAMCO_day","broken").commit()
        assertTrue(runCatching {OccasionNotifications.checkNow(c)}.isSuccess)
        val today=LocalDate.of(2026,11,24)
        val candidates=OccasionNotifications.candidates(c,today)
        assertTrue(candidates.any {it.id=="season"})
        assertTrue(candidates.none {it.id=="company:ARAMCO"})
        assertTrue(shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.any {
            shadowOf(it.operation).savedIntent.action=="com.taqwim.ummalqura.CHECK_OCCASIONS"
        })
        assertTrue(BackgroundMaintenance.prefs(c).getLong("occasions_target",0)>0)
    }
    @Test fun retiredBackgroundTestCannotStartWorkOrPostNotifications() {
        BackgroundMaintenanceReceiver().onReceive(c,android.content.Intent("com.taqwim.ummalqura.BACKGROUND_TEST"))
        assertNull(c.getSystemService(JobScheduler::class.java).getPendingJob(BackgroundMaintenance.IMMEDIATE_JOB))
        assertTrue(c.getSystemService(NotificationManager::class.java).activeNotifications.isEmpty())
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)
    }
    @Test fun missedMansionBoundaryIsRecoveredOnALaterDay() {
        val today=LocalDate.of(2026,11,25)
        val current=TraditionalSeasons.timeline(today).first()
        assertEquals(LocalDate.of(2026,11,24),current.start)
        OccasionPreferences.prefs(c).edit().putLong("season_current_start",
            TraditionalSeasons.timeline(today.minusDays(3)).first().start.toEpochDay()).commit()
        val notice=OccasionNotifications.candidates(c,today).single {it.id=="season"}
        assertEquals(today,notice.date)
        assertTrue(notice.title.contains(domain(current.name)))
    }
    @Test fun acknowledgedMansionDoesNotCreateANewNoticeEveryDay() {
        val today=LocalDate.of(2026,11,25)
        OccasionPreferences.prefs(c).edit().putLong("season_current_start",
            TraditionalSeasons.timeline(today).first().start.toEpochDay()).commit()
        assertTrue(OccasionNotifications.candidates(c,today).none {it.id=="season"})
    }
    @Test fun midnightRepairAlarmIsPresentEvenWhenNoWidgetWasAdded() {
        BackgroundMaintenance.schedule(c)
        assertTrue(shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.any {
            shadowOf(it.operation).savedIntent.action==BackgroundMaintenance.MIDNIGHT
        })
        assertNotNull(c.getSystemService(JobScheduler::class.java).getPendingJob(BackgroundMaintenance.JOB))
    }
    @Test fun quickForecastWriteIsAvailableAfterStoreReload() {
        val now=System.currentTimeMillis()
        val position=WeatherPosition(24.7,46.7,10f,now)
        WeatherStore.savePosition(c,position)
        val raw="""{"timezone":"Asia/Riyadh","current":{"time":${now/1000}},"hourly":{"time":[${now/1000}]}}"""
        WeatherStore.saveForecast(c,raw,position.key,now)
        assertEquals(now,WeatherStore.snapshot(c)!!.fetchedAt)
        assertEquals(position.key,WeatherStore.snapshot(c)!!.positionKey)
    }
    @Test fun forecastRefreshPreservesSameLocationAirModelButNotAnotherLocationsModel() {
        val now=System.currentTimeMillis()
        val position=WeatherPosition(24.7,46.7,10f,now)
        WeatherStore.savePosition(c,position)
        val raw="""{"timezone":"Asia/Riyadh","current":{"time":${now/1000}},"hourly":{"time":[${now/1000}]}}"""
        val air="""{"hourly":{"time":[${now/1000}],"dust":[150]}}"""
        WeatherStore.save(c,raw,position.key,now,air)
        WeatherStore.saveForecast(c,raw,position.key,now+1)
        val file=java.io.File(c.noBackupFilesDir,"weather_cache.json")
        assertEquals(air,org.json.JSONObject(file.readText()).getString("airRaw"))
        val other=WeatherPosition(25.0,47.0,10f,now)
        WeatherStore.savePosition(c,other)
        WeatherStore.saveForecast(c,raw,other.key,now+2)
        assertTrue(org.json.JSONObject(file.readText()).isNull("airRaw"))
    }

    @Test fun bootRestoresSystemJobsAndMidnightWithoutOpeningTheApp() {
        BackgroundMaintenance.schedule(c)
        val jobs=c.getSystemService(JobScheduler::class.java)
        jobs.cancelAll()
        val alarms=c.getSystemService(AlarmManager::class.java)
        shadowOf(alarms).scheduledAlarms.toList().forEach {alarms.cancel(checkNotNull(it.operation))}
        BackgroundMaintenanceReceiver().onReceive(c,android.content.Intent(android.content.Intent.ACTION_BOOT_COMPLETED))
        assertNotNull(jobs.getPendingJob(BackgroundMaintenance.JOB))
        assertNotNull(jobs.getPendingJob(BackgroundMaintenance.IMMEDIATE_JOB))
        assertTrue(shadowOf(alarms).scheduledAlarms.any {
            shadowOf(it.operation).savedIntent.action==BackgroundMaintenance.MIDNIGHT
        })
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)
    }

    @Test fun delayedAirResponsePreservesNewerForecastAndItsOriginalFreshness() {
        val now=System.currentTimeMillis()
        val position=WeatherPosition(24.7,46.7,10f,now)
        WeatherStore.savePosition(c,position)
        fun raw(time: Long)="""{"timezone":"Asia/Riyadh","current":{"time":${time/1000}},"hourly":{"time":[${time/1000}]}}"""
        WeatherStore.saveForecast(c,raw(now),position.key,now)
        val newer=now+60_000
        WeatherStore.saveForecast(c,raw(newer),position.key,newer)
        val air="""{"hourly":{"time":[${now/1000}],"dust":[150]}}"""
        WeatherStore.saveAir(c,position.key,air)
        val stored=org.json.JSONObject(java.io.File(c.noBackupFilesDir,"weather_cache.json").readText())
        assertEquals(raw(newer),stored.getString("raw"))
        assertEquals(newer,stored.getLong("fetchedAt"))
        assertEquals(air,stored.getString("airRaw"))
    }

    @Test fun delayedAirResponseCannotOverwriteNewLocationsCache() {
        val now=System.currentTimeMillis()
        val old=WeatherPosition(24.7,46.7,10f,now)
        val selected=WeatherPosition(25.0,47.0,10f,now)
        val raw="""{"timezone":"Asia/Riyadh","current":{"time":${now/1000}},"hourly":{"time":[${now/1000}]}}"""
        WeatherStore.savePosition(c,old)
        WeatherStore.saveForecast(c,raw,old.key,now)
        WeatherStore.savePosition(c,selected)
        WeatherStore.saveForecast(c,raw,selected.key,now+1)
        assertTrue(runCatching {WeatherStore.saveAir(c,old.key,"{}")} .isFailure)
        assertEquals(selected.key,WeatherStore.snapshot(c)!!.positionKey)
        assertEquals(now+1,WeatherStore.snapshot(c)!!.fetchedAt)
    }

}
