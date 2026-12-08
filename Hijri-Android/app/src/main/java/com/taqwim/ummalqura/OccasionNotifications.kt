package com.taqwim.ummalqura

import android.app.*
import android.content.*
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.taqwim.ummalqura.appointments.AlarmStorage
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import java.time.*
import java.util.concurrent.Executors

object OccasionNotifications {
    const val CHANNEL="hijri_occasions_v1"
    private const val CHECK="com.taqwim.ummalqura.CHECK_OCCASIONS"
    private val worker=Executors.newSingleThreadExecutor()
    fun refreshAsync(c: Context) {
        BackgroundMaintenance.schedule(c)
        SalaryTaskReminders.refresh(c)
        FastingReminders.refresh(c)
        runAsync(c) {}
    }
    fun runAsync(c: Context,finished: ()->Unit) {
        val app=c.applicationContext
        worker.execute {try {runCatching {checkAndSchedule(app)}.onFailure {android.util.Log.w("HijriOccasions","Reminder refresh failed",it)}} finally {finished()}}
    }
    private fun pending(c: Context)=PendingIntent.getBroadcast(c,0,
        Intent(c,OccasionReceiver::class.java).setAction(CHECK).setData(Uri.parse("hijri://occasions/daily")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    internal fun candidates(c: Context,today: LocalDate): List<OccasionCandidate> {
        Cal.initialize(c.assets.open("ummalqura.bin"))
        val result=Cal.upcoming(today,2,OccasionPreferences.schoolCalendar(c),OccasionPreferences.billDays(c)).map {OccasionCandidate(it.id,it.name,it.date,it.id.startsWith("payment:"))}.toMutableList()
        val companyPrefs=AlarmStorage.prefs(c,"company_payroll")
        for(company in CompanyPay.entries) {
            // One damaged custom-payroll preference must not suppress every
            // built-in occasion and mansion notice on each background retry.
            val day=runCatching {companyPrefs.getInt(company.name+"_day",0)}.getOrDefault(0)
            if(day in 1..31) {
                val policy=runCatching {PayWeekend.valueOf(companyPrefs.getString(company.name+"_weekend","NONE")!!)}.getOrDefault(PayWeekend.NONE)
                result.add(OccasionCandidate("company:${company.name}",company.title+tr(" (حسب موعدك المحفوظ)", " (based on your saved date)"),CustomPayroll.next(today,day,policy),true))
            }
        }
        val current=TraditionalSeasons.timeline(today).first()
        val previous=OccasionPreferences.prefs(c).getLong("season_current_start",Long.MIN_VALUE)
        if(current.start==today || OccasionPreferences.prefs(c).getLong("season_pending_start",Long.MIN_VALUE)==current.start.toEpochDay() || (previous!=Long.MIN_VALUE && previous!=current.start.toEpochDay())) result.add(OccasionCandidate("season",tr("بداية منزلة ${current.name} • ${current.season}", "Start of ${domain(current.name)} • ${domain(current.season)}"),today))
        return result
    }
    private fun channel(c: Context) {
        val nm=c.getSystemService(NotificationManager::class.java)
        if(nm.getNotificationChannel(CHANNEL)==null) nm.createNotificationChannel(NotificationChannel(CHANNEL,tr("الرواتب والمناسبات", "Salaries and events"),NotificationManager.IMPORTANCE_DEFAULT))
    }
    private fun post(c: Context,notice: OccasionNotice,today: LocalDate): Boolean = synchronized(OccasionPreferences) {
        val event=notice.event
        if(event.id in OccasionPreferences.muted(c))return@synchronized false
        val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java)
            .setData(Uri.parse("hijri://occasions/${Uri.encode(notice.deliveryKey)}"))
            .putExtra("open_occasions",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title=(if(event.date<today)tr("تذكير متأخر: ", "Delayed reminder: ") else if(notice.daysBefore==1)tr("غدًا: ", "Tomorrow: ") else tr("اليوم: ", "Today: "))+event.title
        val text=Cal.gregLabel(event.date)+" • "+Cal.hijriLabel(event.date)
        val notification=NotificationCompat.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_EVENT).setGroup("hijri_occasions")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build()
        runCatching {c.getSystemService(NotificationManager::class.java).notify("occasion:"+notice.deliveryKey,7101,notification);true}.getOrDefault(false)
    }
    internal fun clearRetiredBillNotices(c: Context) {
        val prefs = OccasionPreferences.prefs(c)
        if (prefs.getBoolean("retired_utility_bill_notices_cleared", false)) return
        val manager = c.getSystemService(NotificationManager::class.java)
        for (notice in manager.activeNotifications) {
            val tag = notice.tag ?: continue
            if (tag.startsWith("occasion:bill:electricity|") || tag.startsWith("occasion:bill:water|")) {
                manager.cancel(tag, notice.id)
            }
        }
        prefs.edit().putBoolean("retired_utility_bill_notices_cleared", true).apply()
    }

    internal fun checkNow(c: Context,now: Instant=Instant.now()) = checkAndSchedule(c,now)

    @Synchronized internal fun armNext(c: Context,now: Instant=Instant.now()) {
        val alarms=c.getSystemService(AlarmManager::class.java)
        if(!OccasionPreferences.enabled(c)) {alarms.cancel(pending(c));return}
        val zone=ZoneId.systemDefault();val minute=OccasionPreferences.minute(c)
        val prefs=OccasionPreferences.prefs(c)
        val today=now.atZone(zone).toLocalDate()
        if(!prefs.contains("scan_completed_day") || prefs.getInt("scan_minute",-1)!=minute) {
            prefs.edit().putLong("scan_completed_day",today.minusDays(1).toEpochDay()).putInt("scan_minute",minute).commit()
        }
        val canPost=AppointmentScheduler.allowed(c) && c.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE
        val planned=(if(canPost)OccasionReminderPlan.retryCheck(now,zone,minute,prefs.getLong("scan_completed_day",today.minusDays(1).toEpochDay()))
            else OccasionReminderPlan.nextCheck(now,zone,minute)).toEpochMilli()
        // Repairing schedules must not keep moving a pending retry farther away.
        val previous=BackgroundMaintenance.prefs(c).getLong("occasions_target",0)
        val next=if(previous>now.toEpochMilli())minOf(planned,previous) else planned
        try {
            if(AppointmentScheduler.exact(c))alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending(c))
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending(c))
        } catch(_: SecurityException) {alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending(c))}
        BackgroundMaintenance.prefs(c).edit().putLong("occasions_target",next).apply()
    }

    @Synchronized private fun checkAndSchedule(c: Context,now: Instant=Instant.now()) {
        armNext(c,now)
        BackgroundMaintenance.prefs(c).edit().putLong("occasions_checked",System.currentTimeMillis()).apply()
        runCatching { clearRetiredBillNotices(c) }
        if(!OccasionPreferences.enabled(c))return
        val zone=ZoneId.systemDefault(); val today=now.atZone(zone).toLocalDate()
        val minute=OccasionPreferences.minute(c)
        channel(c)
        val prefs=OccasionPreferences.prefs(c)
        if(AppointmentScheduler.allowed(c) && c.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE) {
            val dates=OccasionReminderPlan.scanDates(now,zone,minute,prefs.getLong("scan_completed_day",today.minusDays(1).toEpochDay()))
            val notices=dates.flatMap { day ->
                val events=candidates(c,day).filter { day==today || it.id!="season" }
                val time=if(day==today)now else day.atTime(23,59,59).atZone(zone).toInstant()
                OccasionReminderPlan.due(OccasionChoices.notifiable(events,OccasionPreferences.muted(c)),time,zone,minute)
                    .filter {day==today || it.daysBefore==0}
            }.distinctBy {it.deliveryKey}
            var delivered=true
            val rank=OccasionPreferences.order(c).withIndex().associate {it.value to it.index}
            for(notice in notices.sortedBy {rank[it.event.id] ?: Int.MAX_VALUE}) {
                val key="sent|"+notice.deliveryKey
                if(!prefs.contains(key)) {
                    if(post(c,notice,today)) {
                        if(!prefs.edit().putLong(key,today.toEpochDay()).commit())delivered=false
                    } else delivered=false
                }
            }
            if(delivered && dates.isNotEmpty())prefs.edit().putLong("scan_completed_day",dates.max().toEpochDay()).commit()
            // The provisional alarm remains a retry if posting or the process failed.
            BackgroundMaintenance.prefs(c).edit().remove("occasions_target").apply()
            armNext(c,now)
            val stale=prefs.all.filter {it.key.startsWith("sent|") && (it.value as? Long ?: Long.MAX_VALUE)<today.minusDays(45).toEpochDay()}.keys
            if(stale.isNotEmpty())prefs.edit().also {edit->stale.forEach {edit.remove(it)}}.commit()
        }
        val season=TraditionalSeasons.timeline(today).first()
        val sentKey="sent|"+OccasionNotice(OccasionCandidate("season","",today),0).deliveryKey
        val pendingSeason=prefs.getLong("season_pending_start",Long.MIN_VALUE)
        if(prefs.contains(sentKey) || "season" in OccasionPreferences.muted(c)) {
            prefs.edit().putLong("season_current_start",season.start.toEpochDay()).remove("season_pending_start").commit()
        } else if(season.start==today || pendingSeason==season.start.toEpochDay()) {
            // Observing a boundary before the reminder time is not delivery.
            prefs.edit().putLong("season_pending_start",season.start.toEpochDay()).commit()
        } else if(prefs.getLong("season_current_start",Long.MIN_VALUE)==Long.MIN_VALUE) {
            prefs.edit().putLong("season_current_start",season.start.toEpochDay()).commit()
        }

    }
}
class OccasionReceiver: BroadcastReceiver() {
    override fun onReceive(c: Context,intent: Intent) {
        if(intent.action !in setOf("com.taqwim.ummalqura.CHECK_OCCASIONS",Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,Intent.ACTION_MY_PACKAGE_REPLACED,"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"))return
        BackgroundMaintenance.schedule(c)
        BackgroundMaintenance.requestNow(c)
        OccasionNotifications.armNext(c)
        val pending=goAsync()
        com.taqwim.ummalqura.weather.WeatherAlarmWork.dispatch(c,pending) { }
    }
}
