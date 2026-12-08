package com.taqwim.ummalqura.weather

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.os.PowerManager
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal object WeatherAlarmWork {
    private val worker = Executors.newFixedThreadPool(2)
    private val network = ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, SynchronousQueue<Runnable>())

    @SuppressLint("WakelockTimeout") // Wake lock is bounded even if a task stalls.
    fun dispatch(context: Context, pending: BroadcastReceiver.PendingResult, action: (Context) -> Unit) {
        val app = context.applicationContext
        // AlarmManager only holds its wake lock until onReceive returns, not for goAsync work.
        val lock = runCatching {
            app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                "Hijri:WeatherNotice").apply {
                setReferenceCounted(false)
                acquire(9_000)
            }
        }.getOrNull()
        fun finish() {
            try { if (lock?.isHeld == true) lock.release() } finally { pending.finish() }
        }
        try {
            worker.execute {
                try {
                    com.taqwim.ummalqura.BackgroundMaintenance.deliverLocal(app)
                    action(app)
                }
                catch (e: Exception) { Log.w("HijriWeather", "Background check failed", e) }
                finally { finish() }
            }
        } catch (e: RuntimeException) {
            finish()
            Log.w("HijriWeather", "Could not start background check", e)
        }
    }

    fun quickRefresh(context: Context): WeatherSnapshot? {
        val attempt = runCatching { network.submit<WeatherSnapshot> { WeatherRepository.refreshForNotice(context) } }
            .getOrNull() ?: return null
        return try { runCatching { attempt.get(4_800, TimeUnit.MILLISECONDS) }.getOrNull() }
        finally { if (!attempt.isDone) attempt.cancel(true) }
    }
}
