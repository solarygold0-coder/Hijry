package com.taqwim.ummalqura.weather

import android.app.*
import android.content.*
import android.net.Uri
import java.time.*

/** A user-selected daily notice has its own wakeup; background periodic fetching remains separate. */
object WeatherNoticeAlarm {
    private const val ACTION="com.taqwim.ummalqura.WEATHER_NOTICE"
    private fun pending(c: Context)=PendingIntent.getBroadcast(c,4813,
        Intent(c,WeatherNoticeReceiver::class.java).setAction(ACTION).setData(Uri.parse("hijri://weather/tomorrow")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    @Synchronized fun schedule(c: Context,force: Boolean=false) {
        val prefs=WeatherStore.prefs(c)
        val alarms=c.getSystemService(AlarmManager::class.java)
        val position=WeatherStore.position(c)
        if(!WeatherStore.enabled(c) || position==null || !prefs.getBoolean("tomorrow_enabled",true)) {
            alarms.cancel(pending(c));prefs.edit().remove("notice_target").remove("notice_config").apply();return
        }
        val now=Instant.now()
        val zone=WeatherStore.snapshot(c)?.let {WeatherForecast.zone(it)} ?: ZoneId.systemDefault()
        val minute=prefs.getInt("tomorrow_minute",1080).coerceIn(0,1439)
        val lastDate=prefs.getString("tomorrow_sent_${position.key}",null)
        val exact=com.taqwim.ummalqura.appointments.AppointmentScheduler.exact(c)
        val config="v58|${position.key}|$zone|$minute|$lastDate|$exact"
        val existing=prefs.getLong("notice_target",0)
        val next=if(!force && prefs.getString("notice_config",null)==config && existing>now.toEpochMilli()) existing
            else WeatherNoticePlan.next(now,zone,minute,lastDate,prefs.getLong("notice_attempt",0)).toEpochMilli()
        val result=runCatching {arm(c,next,pending(c))}
        val edit=prefs.edit().putBoolean("notice_schedule_error",result.isFailure)
        if(result.isSuccess)edit.putLong("notice_target",next).putString("notice_config",config)
        edit.apply()
    }
    private fun arm(c: Context,time: Long,intent: PendingIntent) {
        val alarms=c.getSystemService(AlarmManager::class.java)
        try {
            if(com.taqwim.ummalqura.appointments.AppointmentScheduler.exact(c))alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,intent)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,intent)
        } catch(_: SecurityException) {alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,intent)}
    }
    internal fun receive(context: Context, intent: Intent, result: BroadcastReceiver.PendingResult) {
        // Re-arm before async work so a killed or interrupted fetch cannot break the chain.
        run {
            WeatherStore.prefs(context).edit().remove("notice_target")
                .putLong("notice_attempt",System.currentTimeMillis()).apply()
            schedule(context,force=true)
        }
        com.taqwim.ummalqura.BackgroundMaintenance.requestNow(context)
        WeatherAlarmWork.dispatch(context, result) { app ->
            val prefs = WeatherStore.prefs(app)
            val received = System.currentTimeMillis()
            val edit = prefs.edit().putLong("notice_received", received)
            edit.remove("notice_target").putLong("notice_attempt", received)
            edit.apply()
            try {
                var posted = WeatherStore.snapshot(app)?.let {
                    WeatherUpdates.notifyIfNeeded(app, it)
                } ?: false
                if (!posted && WeatherStore.enabled(app) && WeatherUpdates.notificationsAllowed(app)) {
                    posted = WeatherAlarmWork.quickRefresh(app)?.let {
                        WeatherUpdates.notifyIfNeeded(app, it)
                    } ?: false
                }
                prefs.edit().putLong("notice_checked", System.currentTimeMillis())
                    .putBoolean("notice_posted", posted).apply()
                WeatherUpdates.requestNow(app)
            } finally {
                schedule(app)
            }
        }
    }

    internal fun matches(intent: Intent): Boolean = intent.action == ACTION &&
        !intent.getBooleanExtra("background_test",false) && intent.dataString!="hijri://weather/test"
}
class WeatherNoticeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (WeatherNoticeAlarm.matches(intent)) WeatherNoticeAlarm.receive(context, intent, goAsync())
    }
}
