package com.taqwim.ummalqura

import android.app.*
import android.app.job.*
import android.content.*
import android.os.*
import com.taqwim.ummalqura.appointments.AlarmStorage
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import com.taqwim.ummalqura.weather.*
import java.time.*
import java.util.concurrent.Executors

object BackgroundMaintenance {
    internal const val INTERVAL = 60 * 60_000L
    internal const val JOB=4910
    internal const val IMMEDIATE_JOB=4911
    internal const val MIDNIGHT="com.taqwim.ummalqura.CIVIL_DAY_REFRESH"
    fun prefs(c: Context)=AlarmStorage.prefs(c,"background_health")
    private fun pending(c: Context,action: String)=PendingIntent.getBroadcast(c,0,
        Intent(c,BackgroundMaintenanceReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    @Synchronized fun schedule(c: Context) {
        retireDiagnostics(c)
        val jobs=c.getSystemService(JobScheduler::class.java)
        val existing=jobs.getPendingJob(JOB)
        if(existing==null || !existing.isPersisted || existing.intervalMillis!=INTERVAL) {
            val result=jobs.schedule(JobInfo.Builder(JOB,ComponentName(c,BackgroundMaintenanceJob::class.java))
                .setPeriodic(INTERVAL, 15*60_000L).setPersisted(true).build())
            prefs(c).edit().putBoolean("job_registered",result==JobScheduler.RESULT_SUCCESS).apply()
        }
        val next=LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        arm(c,next,MIDNIGHT)
        prefs(c).edit().putLong("midnight_target",next).apply()
    }
    private fun arm(c: Context,at: Long,action: String) {
        val alarms=c.getSystemService(AlarmManager::class.java)
        try {
            if(AppointmentScheduler.exact(c))alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,action))
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,action))
        } catch(_: SecurityException) {alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,action))}
    }
    fun requestNow(c: Context) {
        val jobs=c.getSystemService(JobScheduler::class.java)
        if(jobs.getPendingJob(IMMEDIATE_JOB)!=null)return
        jobs.schedule(JobInfo.Builder(IMMEDIATE_JOB,ComponentName(c,BackgroundMaintenanceJob::class.java))
            .setMinimumLatency(0).setOverrideDeadline(30_000L).build())
    }
    /** Cached/local delivery must not wait for a network-constrained job. */
    internal fun deliverLocal(c: Context): Boolean {
        val occasions=runCatching {OccasionNotifications.checkNow(c)}
            .onFailure {android.util.Log.w("HijriBackground","Local occasions will retry",it)}
        val weather=runCatching {
            if(c.getSystemService(UserManager::class.java).isUserUnlocked) {
                if (StudyStore.settings(c).enabled) runCatching { StudyNotifications.deliver(c) }
                if (WeatherStore.enabled(c)) WeatherStore.snapshot(c)?.let { snapshot ->
                    WeatherUpdates.notifyIfNeeded(c, snapshot)
                    WeatherUpdates.notifyIfNeeded(c, snapshot, hazardsOnly = true)
                }
            }
        }.onFailure {android.util.Log.w("HijriBackground","Cached weather delivery failed",it)}
        return occasions.isSuccess && weather.isSuccess
    }
    internal fun run(c: Context) {
        prefs(c).edit().putLong("job_started",System.currentTimeMillis()).apply()
        schedule(c)
        val localDelivered=deliverLocal(c)
        AppointmentScheduler.retryMissed(c)
        if(c.getSystemService(UserManager::class.java).isUserUnlocked)runCatching {StudyUpdates.schedule(c)}
        val weather=runCatching {
            if(c.getSystemService(UserManager::class.java).isUserUnlocked) {
                WeatherUpdates.schedule(c)
                if(WeatherStore.enabled(c) && WeatherStore.position(c)!=null &&
                    WeatherStore.snapshot(c)?.fresh(System.currentTimeMillis())!=true)WeatherUpdates.requestNow(c)
            }
        }
        if (SalaryTasks.all(c).isNotEmpty()) SalaryTaskReminders.refresh(c)
        val fasting = FastingStore.load(c)
        if (fasting.enabled && fasting.types.isNotEmpty()) FastingReminders.refresh(c)
        val failed=!localDelivered || weather.isFailure
        prefs(c).edit().putLong("job_completed",System.currentTimeMillis()).putBoolean("job_failed",failed).apply()
        check(!failed) { "Background maintenance will retry failed modules" }
    }
    /** Remove alarms and channels left by releases that exposed background diagnostics. */
    internal fun retireDiagnostics(c: Context) {
        if(prefs(c).all["diagnostics_retired_562"]==true)return
        val alarm=c.getSystemService(AlarmManager::class.java)
        val old=pending(c,"com.taqwim.ummalqura.BACKGROUND_TEST")
        alarm.cancel(old);old.cancel()
        val manager=c.getSystemService(NotificationManager::class.java)
        manager.cancel("background-test",4912)
        manager.deleteNotificationChannel("hijri_background_test")
        val weatherTest=PendingIntent.getBroadcast(c,4814,
            Intent(c,WeatherNoticeReceiver::class.java).setAction("com.taqwim.ummalqura.WEATHER_NOTICE")
                .setData(android.net.Uri.parse("hijri://weather/test")),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if(weatherTest!=null) {alarm.cancel(weatherTest);weatherTest.cancel()}
        manager.activeNotifications.filter {it.tag?.startsWith("weather:preview:")==true}.forEach {manager.cancel(it.tag,it.id)}
        prefs(c).edit().putBoolean("diagnostics_retired_562",true).commit()
    }

}

class BackgroundMaintenanceReceiver: BroadcastReceiver() {
    override fun onReceive(c: Context,intent: Intent) {
        if(intent.action !in setOf(BackgroundMaintenance.MIDNIGHT,
            Intent.ACTION_DATE_CHANGED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED))return
        BackgroundMaintenance.schedule(c)
        BackgroundMaintenance.requestNow(c)
        if (intent.action == BackgroundMaintenance.MIDNIGHT) HijriWidgetProvider.requestRefresh(c)
        run {
            val pending=goAsync()
            if(pending!=null)WeatherAlarmWork.dispatch(c,pending) { }
            else BackgroundMaintenance.deliverLocal(c)
        }
    }
}

class BackgroundMaintenanceJob: JobService() {
    private val worker=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private class Work(val params: JobParameters,var future: java.util.concurrent.Future<*>?=null)
    private val active=mutableMapOf<Int,Work>()
    override fun onStartJob(params: JobParameters): Boolean {
        active.remove(params.jobId)?.future?.cancel(true)
        val work=Work(params);active[params.jobId]=work
        work.future=worker.submit {
            val success=runCatching {BackgroundMaintenance.run(applicationContext)}.isSuccess
            main.post {
                if(active[params.jobId]===work) {
                    active.remove(params.jobId)
                    jobFinished(params,!success)
                }
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        active[params.jobId]?.takeIf {it.params===params}?.let {
            active.remove(params.jobId);it.future?.cancel(true)
        }
        return true
    }
    override fun onDestroy() {
        active.values.forEach {it.future?.cancel(true)};active.clear()
        worker.shutdownNow();super.onDestroy()
    }
}
