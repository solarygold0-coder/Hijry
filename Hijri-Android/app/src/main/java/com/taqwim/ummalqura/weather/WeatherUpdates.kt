package com.taqwim.ummalqura.weather

import com.taqwim.ummalqura.AppLanguage
import com.taqwim.ummalqura.tr
import kotlin.math.roundToInt

import android.app.*
import android.app.job.*
import android.content.*
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.taqwim.ummalqura.MainActivity
import com.taqwim.ummalqura.R
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.Future

object WeatherUpdates {
    const val CHANNEL="hijri_weather_v1"
    private const val JOB=4810
    internal const val REFRESH_JOB=4812
    @Synchronized fun schedule(c: Context,forceNotice: Boolean=false) {
        WeatherNoticeAlarm.schedule(c,forceNotice)
        WeatherHazardAlarm.schedule(c,forceNotice)
        val jobs=c.getSystemService(JobScheduler::class.java)
        val existing=jobs.getPendingJob(JOB)
        val scheduled=existing?.let {WeatherBackgroundPlan.Scheduled(it.intervalMillis,it.flexMillis,it.isPersisted,it.networkType==JobInfo.NETWORK_TYPE_ANY)}
        when(WeatherBackgroundPlan.action(WeatherStore.enabled(c),WeatherStore.position(c)!=null,scheduled)) {
            WeatherBackgroundPlan.Action.CANCEL -> {jobs.cancel(JOB);jobs.cancel(REFRESH_JOB)}
            WeatherBackgroundPlan.Action.KEEP -> Unit
            WeatherBackgroundPlan.Action.REPLACE -> {
                val result=runCatching {jobs.schedule(JobInfo.Builder(JOB,ComponentName(c,WeatherJobService::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(WeatherBackgroundPlan.INTERVAL,WeatherBackgroundPlan.FLEX).setPersisted(true)
                    .setBackoffCriteria(30_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build())}
                WeatherStore.prefs(c).edit().putBoolean("schedule_error",result.getOrNull()!=JobScheduler.RESULT_SUCCESS).apply()
            }
        }
    }
    fun requestNow(c: Context) {
        if(!WeatherStore.enabled(c) || WeatherStore.position(c)==null)return
        val jobs=c.getSystemService(JobScheduler::class.java)
        if(jobs.getPendingJob(REFRESH_JOB)!=null)return
        val builder=JobInfo.Builder(REFRESH_JOB,ComponentName(c,WeatherJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setBackoffCriteria(30_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL)
        val expedited=if(android.os.Build.VERSION.SDK_INT>=31)runCatching {jobs.schedule(builder.setExpedited(true).build())}.getOrNull() else null
        val result=if(expedited==JobScheduler.RESULT_SUCCESS)expedited else runCatching {
            val fallback=JobInfo.Builder(REFRESH_JOB,ComponentName(c,WeatherJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setBackoffCriteria(30_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                .setMinimumLatency(0).build()
            jobs.schedule(fallback)
        }.getOrNull()
        WeatherStore.prefs(c).edit().putBoolean("immediate_schedule_error",result!=JobScheduler.RESULT_SUCCESS).apply()
    }
    internal fun notificationsAllowed(c: Context): Boolean =
        AppointmentScheduler.allowed(c) && c.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    @Synchronized fun notifyIfNeeded(c: Context, snapshot: WeatherSnapshot,
        hazardsOnly: Boolean = false
    ): Boolean {
        if(!WeatherStore.enabled(c) || !notificationsAllowed(c))return false
        val position=WeatherStore.position(c) ?: return false
        if(snapshot.positionKey!=position.key)return false
        val now=System.currentTimeMillis();if(!WeatherForecast.usableForNotice(snapshot,now))return false
        val prefs=WeatherStore.prefs(c)
        val nm=c.getSystemService(NotificationManager::class.java)
        if(nm.getNotificationChannel(CHANNEL)==null)nm.createNotificationChannel(NotificationChannel(CHANNEL,tr("توقعات الطقس", "Weather forecasts"),NotificationManager.IMPORTANCE_DEFAULT))
        if(nm.getNotificationChannel(CHANNEL)?.importance==NotificationManager.IMPORTANCE_NONE)return false
        val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).setData(Uri.parse("hijri://weather"))
            .putExtra("open_occasions",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun post(tag: String,title: String,text: String,condition: WeatherCondition): Boolean {
            val notice=NotificationCompat.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_weather_notice)
                .setLargeIcon(WeatherArtwork.bitmap(c,condition.symbol)).setContentTitle(title)
                .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(false)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setCategory(NotificationCompat.CATEGORY_EVENT).build()
            return runCatching {nm.notify(tag,4811,notice);true}.getOrDefault(false)
        }
        var sent=false
        // A complete next-civil-day summary is independent of six-hour hazard notices.
        if(!hazardsOnly && prefs.getBoolean("tomorrow_enabled",true)) {
            val key="tomorrow_sent_${position.key}"
            val forecast=WeatherForecast.due(snapshot,now,prefs.getInt("tomorrow_minute",1080).coerceIn(0,1439),prefs.getString(key,null),cachedNotice=true)
            if(forecast!=null) {
                val phenomena=forecast.signals.map {it.risk.title}.distinct().joinToString(" • ")
                val text=forecast.condition.title+"\n"+forecast.temperatures+
                    (if(phenomena.isEmpty())"" else "\n"+phenomena)+
                    (if(snapshot.fresh(now))"" else tr("\nتحديث التوقعات: ", "\nForecast updated: ")+Instant.ofEpochMilli(snapshot.fetchedAt).atZone(WeatherForecast.zone(snapshot)).format(DateTimeFormatter.ofPattern("d/M h:mm a",AppLanguage.locale)))
                sent=post("weather:tomorrow:"+position.key,tr("طقس الغد • ", "Tomorrow’s weather • ")+position.displayCity,text,forecast.condition)
                if(sent)prefs.edit().putString(key,forecast.day.date.toString()).commit()
            }
        }
        if(!prefs.getBoolean("alerts",true))return sent
        val signals=WeatherPolicy.evaluate(snapshot, now, cachedNotice = hazardsOnly).filter {
            prefs.getBoolean("risk_${it.risk.name}",true) && WeatherPolicy.mayNotify(prefs.getLong("sent_${position.key}_${it.risk.name}",0),now)
        }
        if(signals.isEmpty())return sent
        val format=DateTimeFormatter.ofPattern("h:mm a",AppLanguage.locale)
        val today = WeatherForecast.today(snapshot, now, cachedNotice = hazardsOnly)
        val cacheAge = if (snapshot.fresh(now)) "" else tr(
            "\nتحديث التوقعات: ", "\nForecast updated: ") +
            Instant.ofEpochMilli(snapshot.fetchedAt).atZone(WeatherForecast.zone(snapshot))
                .format(DateTimeFormatter.ofPattern("d/M h:mm a", AppLanguage.locale))
        val text=signals.joinToString("\n") {it.risk.title+" • "+if(it.time<=now)tr("خلال الساعة الحالية", "Within the next hour") else Instant.ofEpochMilli(it.time).atZone(WeatherForecast.zone(snapshot)).format(format)}+
            tr("\nالصغرى ${today?.minimum?.roundToInt() ?: "—"}° • الكبرى ${today?.maximum?.roundToInt() ?: "—"}°", "\nLow ${today?.minimum?.roundToInt() ?: "—"}° • High ${today?.maximum?.roundToInt() ?: "—"}°") + cacheAge
        val symbol=when {
            signals.any {it.risk==WeatherRisk.THUNDER}->WeatherSymbol.THUNDER
            signals.any {it.risk in listOf(WeatherRisk.SANDSTORM,WeatherRisk.DUST)}->WeatherSymbol.DUST
            signals.any {it.risk==WeatherRisk.SNOW}->WeatherSymbol.SNOW
            signals.any {it.risk==WeatherRisk.RAIN}->WeatherSymbol.RAIN
            signals.any {it.risk==WeatherRisk.FOG}->WeatherSymbol.FOG
            signals.any {it.risk==WeatherRisk.WIND}->WeatherSymbol.WIND
            else->WeatherForecast.current(snapshot,now).symbol
        }
        if(post("weather:${position.key}",tr("توقعات جوية • ", "Weather outlook • ")+position.displayCity,text,WeatherCondition(signals.first().risk.title,symbol))) {
            sent=true
            val edit=prefs.edit();signals.forEach {edit.putLong("sent_${position.key}_${it.risk.name}",now)};edit.commit()
        }
        return sent
    }

}
class WeatherJobService: JobService() {
    private val executor=Executors.newSingleThreadExecutor()
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private class Work(val params: JobParameters,var future: Future<*>?=null)
    // Periodic and scheduled-notice jobs may overlap. Each completion owns its own token.
    private val active=mutableMapOf<Int,Work>()
    override fun onStartJob(params: JobParameters): Boolean {
        if(!WeatherStore.enabled(this) || WeatherStore.position(this)==null)return false
        active.remove(params.jobId)?.future?.cancel(true)
        val token=Work(params);active[params.jobId]=token
        WeatherStore.prefs(this).edit().putLong("background_started",System.currentTimeMillis()).apply()
        token.future=executor.submit {
            runCatching {com.taqwim.ummalqura.BackgroundMaintenance.deliverLocal(this)}
            val result=runCatching {WeatherRepository.refresh(this,force=true)}
            main.post {
                if(active[params.jobId]===token) {
                    active.remove(params.jobId)
                    result.onSuccess {snapshot->
                        WeatherStore.prefs(this).edit().putLong("background_success",snapshot.fetchedAt).putBoolean("background_failed",false).apply()
                        runCatching {WeatherUpdates.notifyIfNeeded(this,snapshot)
                            WeatherUpdates.notifyIfNeeded(this,snapshot,hazardsOnly=true)}
                    }.onFailure {WeatherStore.prefs(this).edit().putBoolean("background_failed",true).apply()}
                    runCatching {WeatherNoticeAlarm.schedule(this)}
                    runCatching {WeatherHazardAlarm.schedule(this)}
                    jobFinished(params,result.isFailure && WeatherStore.enabled(this) && WeatherStore.position(this)!=null)
                }
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        active[params.jobId]?.takeIf {it.params===params}?.let {active.remove(params.jobId);it.future?.cancel(true)}
        return WeatherStore.enabled(this) && WeatherStore.position(this)!=null
    }
    override fun onDestroy() {active.values.forEach {it.future?.cancel(true)};active.clear();executor.shutdownNow();super.onDestroy()}
}
class WeatherBootReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action in setOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")) {
            com.taqwim.ummalqura.BackgroundMaintenance.schedule(context)
            com.taqwim.ummalqura.BackgroundMaintenance.requestNow(context)
            WeatherUpdates.schedule(context,forceNotice=true)
            WeatherUpdates.requestNow(context)
        }
    }
}
