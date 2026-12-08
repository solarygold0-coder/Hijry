package com.taqwim.ummalqura.weather

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The daily summary setting does not affect the wakeup for imminent conditions. */
internal object WeatherHazardAlarm {
    const val ACTION = "com.taqwim.ummalqura.WEATHER_HAZARDS"
    private const val INTERVAL = 45 * 60_000L
    private const val REFRESH_CACHE_AGE = 30 * 60_000L

    private fun enabled(context: Context): Boolean = WeatherStore.enabled(context) &&
        WeatherStore.position(context) != null && WeatherStore.prefs(context).getBoolean("alerts", true)

    private fun pending(context: Context, flags: Int): PendingIntent? = PendingIntent.getBroadcast(context, 4815,
        Intent(context, WeatherHazardReceiver::class.java).setAction(ACTION),
        flags or PendingIntent.FLAG_IMMUTABLE)

    @Synchronized fun schedule(context: Context, force: Boolean = false) {
        val prefs = WeatherStore.prefs(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (!enabled(context)) {
            pending(context, PendingIntent.FLAG_NO_CREATE)?.let(alarms::cancel)
            prefs.edit().remove("hazard_target").remove("hazard_received").remove("hazard_schedule_error").apply()
            return
        }
        val now = System.currentTimeMillis()
        val existing = prefs.getLong("hazard_target", 0)
        val last = prefs.getLong("hazard_received", 0).coerceAtMost(now)
        val at = if (!force && existing>now && existing<=now+INTERVAL) existing
            else maxOf(now + 30_000L, last + INTERVAL)
        val result = runCatching {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at,
                checkNotNull(pending(context, PendingIntent.FLAG_UPDATE_CURRENT)))
        }
        prefs.edit().putBoolean("hazard_schedule_error", result.isFailure).apply {
            if (result.isSuccess) putLong("hazard_target", at) else remove("hazard_target")
        }.apply()
    }

    internal fun check(context: Context, fetch: () -> WeatherSnapshot?, now: Long = System.currentTimeMillis()): String {
        if (!enabled(context)) return "disabled"
        if (!WeatherUpdates.notificationsAllowed(context)) return "blocked"
        val cached = WeatherStore.snapshot(context)
        val snapshot = cached?.takeIf { WeatherPolicy.usableForHazards(it, now) &&
            now - it.fetchedAt <= REFRESH_CACHE_AGE } ?: fetch()?.takeIf { WeatherPolicy.usableForHazards(it, now) }
            ?: cached?.takeIf { WeatherPolicy.usableForHazards(it, now) }
            ?: return "no_forecast"
        if (!WeatherPolicy.usableForHazards(snapshot, now)) return "no_forecast"
        return if (WeatherUpdates.notifyIfNeeded(context, snapshot, hazardsOnly = true)) "sent" else "no_new_alert"
    }

    fun receive(context: Context) {
        val prefs = WeatherStore.prefs(context)
        prefs.edit().remove("hazard_target").putLong("hazard_received", System.currentTimeMillis()).apply()
        try {
            val result = check(context, { WeatherAlarmWork.quickRefresh(context) })
            prefs.edit().putLong("hazard_checked", System.currentTimeMillis()).putString("hazard_result", result).apply()
            if (result == "no_forecast" || WeatherStore.snapshot(context)?.fresh(System.currentTimeMillis()) != true) {
                if (result != "disabled" && result != "blocked") WeatherUpdates.requestNow(context)
            }
        } finally {
            schedule(context)
        }
    }
}

class WeatherHazardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WeatherHazardAlarm.ACTION) {
            WeatherStore.prefs(context).edit().remove("hazard_target").putLong("hazard_received",System.currentTimeMillis()).apply()
            WeatherHazardAlarm.schedule(context)
            com.taqwim.ummalqura.BackgroundMaintenance.requestNow(context)
            WeatherAlarmWork.dispatch(context, goAsync(), WeatherHazardAlarm::receive)
        }
    }
}
