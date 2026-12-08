package com.taqwim.ummalqura

import android.app.AlarmManager
import android.content.Context
import com.taqwim.ummalqura.appointments.*
import com.taqwim.ummalqura.weather.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.annotation.Config
import java.time.*
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,31,36])
class AuditIntegrationTest {
    private lateinit var c: Context
    private lateinit var originalZone: TimeZone
    private var now=0L
    @Before fun setup() {
        c=RuntimeEnvironment.getApplication()
        originalZone=TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        now=System.currentTimeMillis()
        AlarmStorage.prefs(c,"appointments").edit().clear().commit()
        AlarmStorage.prefs(c,"appointment_snoozes").edit().clear().commit()
        WeatherStore.prefs(c).edit().clear().commit()
        java.io.File(c.noBackupFilesDir,"weather_cache.json").delete()
    }
    @After fun cleanup() { TimeZone.setDefault(originalZone) }
    private fun appointment(id: String="test")=Appointment(id,"موعد",epochDay=LocalDate.now().toEpochDay(),minuteOfDay=720,revision=11,soundConfirmed=true)
    private fun raw(a: Appointment)=JSONObject().put("id",a.id).put("title",a.title).put("date",a.epochDay)
        .put("time",a.minuteOfDay).put("repeat",a.repeat.name).put("offsets",JSONArray(a.offsets)).put("revision",a.revision)
    private fun store(vararg items: JSONObject)=AlarmStorage.prefs(c,"appointments").edit().putString("items",JSONArray(items.toList()).toString()).commit()
    private fun weather(age: Long, daily: Boolean=true) {
        val p=WeatherPosition(24.7,46.7,10f,now)
        WeatherStore.savePosition(c,p)
        val seconds=now/1000
        val midnight=Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Riyadh")).toLocalDate().atStartOfDay(ZoneId.of("Asia/Riyadh")).toEpochSecond()
        val raw="""{"timezone":"Asia/Riyadh","current":{"time":$seconds},"hourly":{"time":[$seconds]},"daily":{"time":[$midnight],"temperature_2m_min":[20],"temperature_2m_max":[30]}}"""
        val payload=if(daily)raw else JSONObject(raw).apply {remove("daily")}.toString()
        WeatherStore.save(c,payload,p.key,now-age)
        WeatherStore.prefs(c).edit().putLong("lastAttempt",System.currentTimeMillis()).commit()
    }
    @Test fun upgradingRemovesPostedUtilityBillsButKeepsTelecom() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val manager = c.getSystemService(android.app.NotificationManager::class.java)
        val channel = OccasionNotifications.CHANNEL
        manager.createNotificationChannel(android.app.NotificationChannel(channel, "Events", 3))
        val tags = listOf("occasion:bill:electricity|20780|0", "occasion:bill:water|20780|0",
            "occasion:bill:telecom|20780|0", "occasion:payment:SALARY|20780|0")
        for (tag in tags) manager.notify(tag, 7101, android.app.Notification.Builder(c, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(tag).build())
        val prefs = OccasionPreferences.prefs(c)
        prefs.edit().remove("retired_utility_bill_notices_cleared")
            .putBoolean("ELECTRICITY_bill_enabled", true).putInt("ELECTRICITY_bill_day", 28)
            .putBoolean("WATER_bill_enabled", true).putInt("WATER_bill_day", 25)
            .putBoolean("TELECOM_bill_enabled", true).putInt("TELECOM_bill_day", 12).commit()

        OccasionNotifications.clearRetiredBillNotices(c)

        assertEquals(tags.takeLast(2).toSet(), manager.activeNotifications.map { it.tag }.toSet())
        assertEquals(mapOf(BillKind.TELECOM to 12), OccasionPreferences.billDays(c))
    }
    @Test fun failedRefreshThrottleMustNotReportEightHourCacheAsSuccess() {
        weather(8*3_600_000L)
        assertTrue("A throttled failed fetch must remain a failure so JobScheduler retries",runCatching {WeatherRepository.refresh(c,true)}.isFailure)
    }
    @Test fun throttleMustNotAcceptIncompleteForecast() {
        weather(0,false)
        assertTrue(runCatching {WeatherRepository.refresh(c,true)}.isFailure)
    }
    @Test fun recentCompleteCacheRemainsUsableWithinThrottle() {
        weather(0)
        assertEquals(now,WeatherRepository.refresh(c,true).fetchedAt)
    }
    @Test fun corruptEpochMustNotReachAppointmentScreen() {
        store(raw(appointment()).put("date",Long.MAX_VALUE))
        assertTrue("Bad dates currently crash the appointment list",AppointmentStore.all(c).isEmpty())
    }
    @Test fun duplicateIdsMustNotCrashLazyColumnKeys() {
        store(raw(appointment()),raw(appointment()).put("title","نسخة"))
        assertEquals(1,AppointmentStore.all(c).size)
    }
    @Test fun readingLegacyOffsetsMustNotEraseUnparseableRecords() {
        val bad=JSONObject().put("keep","recoverable")
        store(raw(appointment().copy(offsets=listOf(30,0))),bad)
        val before=AlarmStorage.prefs(c,"appointments").getString("items",null)
        assertEquals(listOf(0),AppointmentStore.all(c).single().offsets)
        assertEquals("Reading must not rewrite and drop malformed neighbors",before,AlarmStorage.prefs(c,"appointments").getString("items",null))
    }
    @Test fun westwardZoneChangeMustNotProduceFalseMissedAlarm() {
        val local=Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Riyadh")).plusMinutes(30)
        val a=appointment().copy(epochDay=local.toLocalDate().toEpochDay(),minuteOfDay=local.hour*60+local.minute)
        AppointmentStore.save(c,a)
        val selected=LocalDate.ofEpochDay(a.epochDay).atTime(a.minuteOfDay/60,a.minuteOfDay%60)
        val old=selected.atZone(ZoneId.of("Asia/Dubai")).toInstant().toEpochMilli()
        AlarmStorage.prefs(c,"appointment_snoozes").edit().putString("main_${a.id}","$old:$old:0:${a.revision}").commit()
        AppointmentScheduler.reschedule(c)
        assertNull("Selected Riyadh civil time is still in the future",AppointmentStore.unacknowledged(c,a))
        val alarm=shadowOf(c.getSystemService(AlarmManager::class.java)).nextScheduledAlarm
        val expected=selected.atZone(ZoneId.of("Asia/Riyadh")).toInstant().toEpochMilli()
        assertEquals(expected,alarm!!.triggerAtTime)
    }
    @Test fun appUpdateRestoresSavedAlarmsAndLeavesUserChoicesIntact() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val zone = ZoneId.systemDefault()
        val future = Instant.ofEpochMilli(now).atZone(zone).plusMinutes(20).withSecond(0).withNano(0)
        val elapsed = Instant.ofEpochMilli(now).atZone(zone).minusMinutes(1).withSecond(0).withNano(0)
        val tone = "content://tones/custom"
        val active = appointment("future").copy(epochDay = future.toLocalDate().toEpochDay(),
            minuteOfDay = future.hour * 60 + future.minute, repeat = Repeat.DAILY,
            title = "Saved appointment", notes = "Keep this note", sound = tone, vibrate = false)
        val missed = appointment("elapsed").copy(epochDay = elapsed.toLocalDate().toEpochDay(),
            minuteOfDay = elapsed.hour * 60 + elapsed.minute)
        val dismissed = active.copy(id = "notifications-disabled", notify = false)
        val records = listOf(active, missed, dismissed)
        records.forEach { assertTrue(AppointmentStore.save(c, it)) }
        assertTrue(AppointmentStore.confirmDefaultSound(c, tone))

        val settings = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
        settings.edit().putString("design_theme", "royal").putString("appearance", "dark")
            .putFloat("number_size", 22f).putBoolean("arabic_digits", false).commit()
        val language = c.createDeviceProtectedStorageContext().getSharedPreferences("app_language", Context.MODE_PRIVATE)
        language.edit().putString("language", "en").commit()
        val occasion = OccasionPreferences.prefs(c)
        assertTrue(OccasionPreferences.saveOrder(c, listOf("season", "payment:SALARY")))
        assertTrue(OccasionPreferences.saveEvent(c, "payment:SALARY", false, false))
        val weather = WeatherStore.prefs(c)
        WeatherStore.savePosition(c, WeatherPosition(24.7, 46.7, 10f, now))
        weather.edit().putBoolean("tomorrow_enabled", false).putBoolean("risk_RAIN", false).commit()
        val prefs = listOf(settings, language, occasion, weather)
        val savedChoices = prefs.map { it.all.toMap() }

        val snoozes = AlarmStorage.prefs(c, "appointment_snoozes")
        val previous = elapsed.toInstant().toEpochMilli()
        val snoozedUntil = now + 4 * 60_000L
        snoozes.edit().putString("main_${missed.id}", "$previous:$previous:0:${missed.revision}")
            .putString(active.id, "$snoozedUntil:$previous:${active.revision}").commit()

        val alarmManager = c.getSystemService(AlarmManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())

        val complete = java.util.concurrent.CountDownLatch(1)
        AppointmentScheduler.receiveAsync(c, android.content.Intent(android.content.Intent.ACTION_MY_PACKAGE_REPLACED)) {
            complete.countDown()
        }
        assertTrue(complete.await(5, java.util.concurrent.TimeUnit.SECONDS))

        assertEquals(records, AppointmentStore.all(c))
        assertEquals(tone, AppointmentStore.defaultSound(c))
        assertEquals(savedChoices, prefs.map { it.all.toMap() })
        assertEquals(previous, AppointmentStore.unacknowledged(c, missed)?.eventMillis)
        assertEquals(setOf(future.toInstant().toEpochMilli(), snoozedUntil),
            shadowOf(alarmManager).scheduledAlarms.map { it.triggerAtTime }.toSet())
    }

    @Test fun savedDailyExceptionsAreRestoredAndScheduledAlongsideLegacyAlarms() {
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
        val previous = appointment("legacy-daily").copy(epochDay = start.plusDays(2).toEpochDay(), repeat = Repeat.DAILY)
        store(raw(previous).put("soundConfirmed", true)) // Pre-5.28 record has no weekday field.
        val next = start.plusDays(1)
        val custom = appointment("custom-days").copy(epochDay = start.toEpochDay(), repeat = Repeat.DAILY_EXCEPT,
            excludedWeekdays = ExcludedWeekdays.toggle(0, start.dayOfWeek))
        assertTrue(AppointmentStore.save(c, custom))
        assertEquals(listOf(previous, custom), AppointmentStore.all(c))
        if (android.os.Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        AppointmentScheduler.reschedule(c, restarting = true)
        val manager = c.getSystemService(AlarmManager::class.java)
        assertEquals(next.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), manager.nextAlarmClock?.triggerTime)
        assertEquals(2, shadowOf(manager).scheduledAlarms.size)
    }

    @Test fun appointmentsUseSystemAlarmClockAtSelectedCivilTime() {
        val local=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).plusMinutes(2).withSecond(0).withNano(0)
        val a=appointment().copy(epochDay=local.toLocalDate().toEpochDay(),minuteOfDay=local.hour*60+local.minute)
        assertTrue(AppointmentStore.save(c,a))
        val manager=c.getSystemService(AlarmManager::class.java)
        if(android.os.Build.VERSION.SDK_INT>=31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        AppointmentScheduler.reschedule(c)
        assertEquals(local.toInstant().toEpochMilli(),manager.nextAlarmClock?.triggerTime)
        assertTrue(shadowOf(manager.nextAlarmClock.showIntent).isActivity)
        AppointmentScheduler.cancel(c,a.id)
        assertNull(manager.nextAlarmClock)
    }
    @Test fun snoozeUsesSystemAlarmClockTenMinutesAfterRequest() {
        val a=appointment()
        assertTrue(AppointmentStore.save(c,a))
        AppointmentStore.mark(c,a,0,now)
        val manager=c.getSystemService(AlarmManager::class.java)
        if(android.os.Build.VERSION.SDK_INT>=31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val before=System.currentTimeMillis()
        AppointmentScheduler.snooze(c,android.content.Intent().putExtra("id",a.id)
            .putExtra("revision",a.revision).putExtra("event",now))
        val clock=manager.nextAlarmClock
        assertNotNull(clock)
        assertTrue(clock.triggerTime in (before+600_000L)..(System.currentTimeMillis()+600_000L))
    }
    @Test fun deletingRingingAppointmentCancelsRepeatAndSnooze() {
        val local=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).plusMinutes(20)
        val a=appointment().copy(repeat=Repeat.DAILY,epochDay=local.toLocalDate().toEpochDay(),minuteOfDay=local.hour*60+local.minute)
        val other=a.copy(id="other",minuteOfDay=(local.hour*60+local.minute+1)%1440)
        assertTrue(AppointmentStore.save(c,a))
        assertTrue(AppointmentStore.save(c,other))
        val manager=c.getSystemService(AlarmManager::class.java)
        if(android.os.Build.VERSION.SDK_INT>=31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        AppointmentScheduler.reschedule(c)
        AppointmentStore.mark(c,a,0,now)
        AppointmentScheduler.snooze(c,android.content.Intent().putExtra("id",a.id)
            .putExtra("revision",a.revision).putExtra("event",now))
        val alarms=shadowOf(manager)
        assertEquals(3,alarms.scheduledAlarms.size)
        assertTrue(AppointmentScheduler.deleteRinging(c,a.id,a.revision))
        assertEquals(listOf(other),AppointmentStore.all(c))
        assertEquals(1,alarms.scheduledAlarms.size)
        assertFalse(AlarmStorage.prefs(c,"appointment_snoozes").contains(a.id))
        AppointmentScheduler.reschedule(c)
        assertEquals(1,alarms.scheduledAlarms.size)
    }
    @Test fun staleRingingScreenCannotDeleteAnEditedAppointment() {
        val a=appointment().copy(revision=12)
        assertTrue(AppointmentStore.save(c,a))
        assertFalse(AppointmentScheduler.deleteRinging(c,a.id,11))
        assertEquals(listOf(a),AppointmentStore.all(c))
    }
    @Test fun explicitSavePreservesOriginalDamagedPayload() {
        val bad=JSONObject().put("keep","recoverable")
        store(raw(appointment()),bad)
        val p=AlarmStorage.prefs(c,"appointments");val original=p.getString("items",null)
        assertTrue(AppointmentStore.save(c,appointment("new")))
        assertEquals(original,p.getString("items_recovery",null))
        assertEquals(2,AppointmentStore.all(c).size)
    }
    @Test fun brokenTopLevelJsonIsPreservedBeforeExplicitSave() {
        val p=AlarmStorage.prefs(c,"appointments")
        p.edit().putString("items","[broken-json").commit()
        assertTrue(AppointmentStore.all(c).isEmpty())
        assertTrue(AppointmentStore.save(c,appointment()))
        assertEquals("[broken-json",p.getString("items_recovery",null))
    }
    @Test fun secondDifferentDamagedPayloadCannotOverwriteRecovery() {
        val p=AlarmStorage.prefs(c,"appointments")
        p.edit().putString("items_recovery","original-backup").putString("items","broken-new").commit()
        assertFalse(AppointmentStore.save(c,appointment()))
        assertEquals("original-backup",p.getString("items_recovery",null))
        assertEquals("broken-new",p.getString("items",null))
    }
    @Test fun invalidSavedDatesAndIdsAreRejectedWithoutChangingExistingItems() {
        assertTrue(AppointmentStore.save(c,appointment()))
        val p=AlarmStorage.prefs(c,"appointments");val before=p.getString("items",null)
        for(a in listOf(appointment().copy(epochDay=Long.MAX_VALUE),appointment().copy(epochDay=LocalDate.of(1800,1,1).toEpochDay()),
            appointment().copy(minuteOfDay=1440),appointment().copy(id=""),appointment().copy(id="a\nb"))) {
            assertFalse(AppointmentStore.save(c,a))
            assertEquals(before,p.getString("items",null))
        }
    }
    @Test fun selectedDateAndDeliveryMarkerSurviveStoreReload() {
        val a=appointment().copy(epochDay=LocalDate.now().plusWeeks(1).toEpochDay())
        assertTrue(AppointmentStore.save(c,a))
        val event=LocalDate.ofEpochDay(a.epochDay).atTime(12,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        AppointmentStore.mark(c,a,0,event)
        assertEquals(a,AppointmentStore.all(c).single())
        assertEquals(event,AppointmentStore.last(c,a,0))
        assertEquals(event,AppointmentStore.unacknowledged(c,a)!!.eventMillis)
        AppointmentStore.acknowledge(c,a.id)
        assertNull(AppointmentStore.unacknowledged(c,a))
    }
    @Test fun staleBroadcastFromPreviousZoneDoesNotMarkOrRing() {
        val local=Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Riyadh")).plusMinutes(30)
        val a=appointment().copy(epochDay=local.toLocalDate().toEpochDay(),minuteOfDay=local.hour*60+local.minute)
        AppointmentStore.save(c,a)
        val old=LocalDate.ofEpochDay(a.epochDay).atTime(a.minuteOfDay/60,a.minuteOfDay%60).atZone(ZoneId.of("Asia/Dubai")).toInstant().toEpochMilli()
        AppointmentScheduler.fire(c,android.content.Intent().putExtra("id",a.id).putExtra("revision",a.revision).putExtra("event",old))
        assertEquals(0L,AppointmentStore.last(c,a,0))
        assertNull(AppointmentStore.unacknowledged(c,a))
    }
    @Test fun disabledWeatherCancelsPeriodicAndImmediateJobs() {
        WeatherStore.savePosition(c,WeatherPosition(24.7,46.7,10f,now))
        WeatherUpdates.schedule(c)
        WeatherUpdates.requestNow(c)
        val scheduler=c.getSystemService(android.app.job.JobScheduler::class.java)
        assertTrue(scheduler.allPendingJobs.any {it.id==4810})
        assertTrue(scheduler.allPendingJobs.any {it.id==4812})
        WeatherStore.prefs(c).edit().putBoolean("enabled",false).commit()
        WeatherUpdates.schedule(c)
        assertTrue(scheduler.allPendingJobs.none {it.id==4810 || it.id==4812})
    }

    @Test fun hazardWakeupIsQueuedEvenWhenDailySummaryIsOffAndStopsWhenAlertsAreDisabled() {
        val alarms = shadowOf(c.getSystemService(AlarmManager::class.java))
        WeatherStore.savePosition(c, WeatherPosition(24.7,46.7,10f,now))
        val prefs = WeatherStore.prefs(c)
        prefs.edit().putBoolean("tomorrow_enabled", false).commit()

        WeatherUpdates.schedule(c)
        assertEquals(WeatherHazardAlarm.ACTION, shadowOf(checkNotNull(alarms.nextScheduledAlarm).operation).savedIntent.action)
        val target = prefs.getLong("hazard_target", 0)
        assertTrue(target > now)
        WeatherUpdates.schedule(c)
        assertEquals(target, prefs.getLong("hazard_target", 0))

        prefs.edit().putBoolean("alerts", false).commit()
        WeatherUpdates.schedule(c)
        assertNull(alarms.nextScheduledAlarm)
        assertFalse(prefs.contains("hazard_target"))
    }

    @Test fun backgroundHazardCheckPostsFromCoveredCacheWhenConnectionFails() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val position = WeatherPosition(24.7,46.7,10f,now)
        WeatherStore.savePosition(c, position)
        WeatherStore.prefs(c).edit().putBoolean("tomorrow_enabled", false).commit()
        val second = now / 1000
        val raw = """{"timezone":"Asia/Riyadh","current":{"time":$second},"hourly":{"time":[$second,${second + 3600}],"weather_code":[0,61]}}"""
        val manager = c.getSystemService(android.app.NotificationManager::class.java)
        WeatherStore.save(c, raw, position.key, now - 7 * 3_600_000)
        assertEquals("no_forecast", WeatherHazardAlarm.check(c, { null }, now))
        assertTrue(manager.activeNotifications.isEmpty())

        WeatherStore.save(c, raw, position.key, now - 2 * 3_600_000)
        assertEquals("sent", WeatherHazardAlarm.check(c, { null }, now))
        assertEquals("weather:${position.key}", manager.activeNotifications.single().tag)
        assertEquals("no_new_alert", WeatherHazardAlarm.check(c, { null }, now))
    }

    @Test fun everyAlertModeSurvivesSaveReloadWithoutMovingSelectedDate() {
        for(mode in AppointmentAlertMode.entries) {
            val original=appointment(mode.name).copy(sound="content://tone/1",soundConfirmed=true)
            val expected=mode.applyTo(original)
            assertTrue(AppointmentStore.save(c,expected))
            val restored=AppointmentStore.all(c).first {it.id==mode.name}
            assertEquals(expected,restored)
            assertEquals(mode,AppointmentAlertMode.from(restored.sound,restored.vibrate))
        }
    }

    @Test fun missingToneUsesPackagedAlarmForFallbackNotification() {
        val app=RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        android.provider.Settings.System.putString(c.contentResolver,android.provider.Settings.System.ALARM_ALERT,null)
        val a=appointment("fallback").copy(sound="android.resource://${c.packageName}/0",vibrate=false)
        AppointmentScheduler.notifyFallback(c,a,now,0,false)
        val manager=c.getSystemService(android.app.NotificationManager::class.java)
        val posted=manager.activeNotifications.single {it.tag==a.id}
        val channel=manager.getNotificationChannel(posted.notification.channelId)
        assertEquals("android.resource://${c.packageName}/${R.raw.alarm_fallback}",channel.sound.toString())
        assertEquals(android.media.AudioAttributes.USAGE_ALARM,channel.audioAttributes.usage)
        c.resources.openRawResource(R.raw.alarm_fallback).use {raw->
            val header=ByteArray(4)
            assertEquals(4,raw.read(header))
            assertEquals("RIFF",String(header,Charsets.US_ASCII))
        }
    }

}
