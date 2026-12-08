package com.taqwim.ummalqura

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.taqwim.ummalqura.appointments.AlarmStorage
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import java.security.MessageDigest
import java.time.*
import java.util.UUID
import java.util.concurrent.Executors

enum class FastingType(private val ar: String, private val en: String) {
    MONDAY("الاثنين", "Monday"),
    THURSDAY("الخميس", "Thursday"),
    WHITE("الأيام البيض 13 و14 و15", "White days 13, 14 and 15"),
    ARAFAH("عرفة لغير الحاج", "Arafah for non-pilgrims"),
    ASHURA("تاسوعاء وعاشوراء", "9 and 10 Muharram"),
    DHUL_HIJJAH("التسع الأولى من ذي الحجة", "First nine days of Dhul Hijjah"),
    SHAWWAL("ست من شوال • أيام تختارها", "Six of Shawwal • your selected days"),
    MUHARRAM("الإكثار من الصيام في محرم", "More fasting in Muharram"),
    SHABAN("الصيام في النصف الأول من شعبان", "Fasting in the first half of Shaban");
    val title get() = tr(ar,en)
}

data class FastingSettings(
    val enabled: Boolean = false,
    val types: Set<FastingType> = setOf(FastingType.MONDAY,FastingType.THURSDAY,FastingType.WHITE,FastingType.ARAFAH,FastingType.ASHURA),
    val notifications: Boolean = true,
    val dayBefore: Boolean = true,
    val minute: Int = 1200,
    val soundMode: SalaryTaskSound = SalaryTaskSound.SOUND,
    val sound: String = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION).toString(),
    val popup: Boolean = false,
    val pilgrim: Boolean = false,
    val shawwalYear: Int = 0,
    val shawwalDays: Set<Int> = emptySet(),
    val revision: String = UUID.randomUUID().toString(),
)

object FastingStore {
    fun prefs(c: Context) = AlarmStorage.prefs(c,"voluntary_fasting")
    fun load(c: Context): FastingSettings {
        val values = prefs(c).all
        val defaults = FastingSettings()
        return FastingSettings(
            enabled=values["enabled"] as? Boolean ?: false,
            types=(values["types"] as? Set<*>)?.mapNotNull {value->FastingType.entries.firstOrNull {it.name==value}}?.toSet() ?: defaults.types,
            notifications=OccasionPreferences.fastingNotifications(c),dayBefore=values["dayBefore"] as? Boolean ?: true,
            minute=(values["minute"] as? Int ?: 1200).coerceIn(0,1439),
            soundMode=runCatching {SalaryTaskSound.valueOf(values["soundMode"] as? String ?: "SOUND")}.getOrDefault(SalaryTaskSound.SOUND),
            sound=values["sound"] as? String ?: defaults.sound,popup=values["popup"] as? Boolean ?: false,
            pilgrim=values["pilgrim"] as? Boolean ?: false,shawwalYear=(values["shawwalYear"] as? Int ?: 0).takeIf { it in Cal.H_MIN_YEAR..Cal.H_MAX_YEAR } ?: 0,
            shawwalDays=(values["shawwalDays"] as? Set<*>).orEmpty().mapNotNull {(it as? String)?.toIntOrNull()}.filter {it in 2..30}.sorted().take(6).toSet(),
            revision=(values["revision"] as? String)?.takeIf {it.isNotBlank()} ?: "initial",
        )
    }
    fun save(c: Context,s: FastingSettings): Boolean = synchronized(OccasionPreferences) {synchronized(this) saving@{
        if(s.shawwalYear != 0 && s.shawwalYear !in Cal.H_MIN_YEAR..Cal.H_MAX_YEAR)return@saving false
        if(s.minute !in 0..1439 || s.shawwalDays.size>6 || s.shawwalDays.any {it !in 2..30})return@saving false
        val saved=prefs(c).edit().putBoolean("enabled",s.enabled)
            .putStringSet("types",s.types.map {it.name}.toSet())
            .putBoolean("dayBefore",s.dayBefore).putInt("minute",s.minute).putString("soundMode",s.soundMode.name)
            .putString("sound",s.sound).putBoolean("popup",s.popup).putBoolean("pilgrim",s.pilgrim)
            .putInt("shawwalYear",s.shawwalYear).putStringSet("shawwalDays",s.shawwalDays.map {it.toString()}.toSet())
            .putString("revision",UUID.randomUUID().toString()).commit()
        if(!saved)return@saving false
        OccasionPreferences.saveEvent(c,FASTING_KEY,FASTING_KEY !in OccasionPreferences.hidden(c),s.notifications)
    }}
}

data class FastingDay(val date: LocalDate,val types: Set<FastingType>) {
    val typeLabels: List<String> get() {
        val h=Cal.hijri(date)
        return types.sortedBy {it.ordinal}.map {type->when(type) {
            FastingType.MONDAY->tr("صيام الاثنين", "Monday fasting")
            FastingType.THURSDAY->tr("صيام الخميس", "Thursday fasting")
            FastingType.WHITE->tr("الأيام البيض — ${h.day} ${domain(Cal.HIJRI_MONTHS[h.month-1])}", "White days — ${h.day} ${domain(Cal.HIJRI_MONTHS[h.month-1])}")
            FastingType.ARAFAH->tr("صيام يوم عرفة لغير الحاج", "Arafah fasting for non-pilgrims")
            FastingType.ASHURA->when(h.day) {
                9->tr("صيام تاسوعاء — 9 محرم", "Tasu’a fasting — 9 Muharram")
                10->tr("صيام عاشوراء — 10 محرم", "Ashura fasting — 10 Muharram")
                else->type.title
            }
            FastingType.DHUL_HIJJAH->tr("صيام التسع من ذي الحجة — اليوم ${h.day}", "First nine days of Dhul Hijjah — day ${h.day}")
            FastingType.SHAWWAL->tr("صيام الست من شوال", "Six days of Shawwal fasting")
            FastingType.MUHARRAM->tr("صيام شهر محرم", "Muharram fasting")
            FastingType.SHABAN->tr("صيام النصف الأول من شعبان", "Fasting in the first half of Shaban")
        }}
    }
    val title get()=typeLabels.joinToString(" • ")
}

object FastingPlan {
    fun reasons(date: LocalDate,s: FastingSettings): Set<FastingType> {
        if(!s.enabled || date < Cal.minDate || date > Cal.maxDate)return emptySet()
        val h=Cal.hijri(date)
        if(h.month==9 || (h.month==10 && h.day==1) || (h.month==12 && h.day in 10..13))return emptySet()
        if(s.pilgrim && h.month==12 && h.day==9)return emptySet()
        return s.types.filter {type->when(type) {
            FastingType.MONDAY -> date.dayOfWeek==DayOfWeek.MONDAY
            FastingType.THURSDAY -> date.dayOfWeek==DayOfWeek.THURSDAY
            FastingType.WHITE -> h.day in 13..15
            FastingType.ARAFAH -> h.month==12 && h.day==9
            FastingType.ASHURA -> h.month==1 && h.day in 9..10
            FastingType.DHUL_HIJJAH -> h.month==12 && h.day in 1..9
            FastingType.SHAWWAL -> h.month==10 && h.year==s.shawwalYear && h.day in s.shawwalDays
            FastingType.MUHARRAM -> h.month==1
            FastingType.SHABAN -> h.month==8 && h.day in 1..15
        }}.toSet()
    }
    fun upcoming(from: LocalDate,s: FastingSettings,count: Int=3): List<FastingDay> {
        if(!s.enabled || s.types.isEmpty() || count<=0 || from > Cal.maxDate)return emptyList()
        val result=mutableListOf<FastingDay>()
        var date=maxOf(from,Cal.minDate)
        val last=LocalDate.ofEpochDay(minOf(date.toEpochDay()+400,Cal.maxDate.toEpochDay()))
        while(date<=last && result.size<count) {
            val reasons=reasons(date,s)
            if(reasons.isNotEmpty())result.add(FastingDay(date,reasons))
            date=date.plusDays(1)
        }
        return result
    }
    fun reminder(day: LocalDate,s: FastingSettings,zone: ZoneId): Instant =
        day.minusDays(if(s.dayBefore)1 else 0).atTime(s.minute/60,s.minute%60).atZone(zone).toInstant()
}

object FastingReminders {
    private val worker=Executors.newSingleThreadExecutor()
    private const val ACTION="com.taqwim.ummalqura.FASTING_REMINDER"
    private fun pending(c: Context)=PendingIntent.getBroadcast(c,0,Intent(c,FastingReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun refresh(c: Context,finished: ()->Unit={}) {
        val app=c.applicationContext
        worker.execute {try {runCatching {check(app)}.onFailure {android.util.Log.w("HijriFasting","Reminder refresh failed",it)}}
            finally {finished()}}
    }
    internal fun cancel(c: Context) {
        runCatching {c.getSystemService(AlarmManager::class.java).cancel(pending(c))}
        runCatching {c.getSystemService(NotificationManager::class.java).cancel("fasting",7501)}
    }
    @Synchronized internal fun check(c: Context) = synchronized(OccasionPreferences) {
        Cal.initialize(c.assets.open("ummalqura.bin"))
        val alarms=c.getSystemService(AlarmManager::class.java)
        val manager=c.getSystemService(NotificationManager::class.java)
        val s=FastingStore.load(c)
        if(!s.enabled || !s.notifications || !OccasionPreferences.enabled(c) || s.types.isEmpty()) {
            alarms.cancel(pending(c))
            manager.cancel("fasting",7501)
            return@synchronized
        }
        val now=Instant.now();val zone=ZoneId.systemDefault();val today=now.atZone(zone).toLocalDate()
        val days=FastingPlan.upcoming(today,s,8)
        // Arm the next wake-up before delivery/storage work can fail.
        val next=(days.map {FastingPlan.reminder(it.date,s,zone)}.filter {it>now}+
            today.plusDays(1).atStartOfDay(zone).toInstant()).minOrNull()!!
        try {
            if(AppointmentScheduler.exact(c))alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toEpochMilli(),pending(c))
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toEpochMilli(),pending(c))
        } catch(_: SecurityException) {alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toEpochMilli(),pending(c))}
        val delivery=AlarmStorage.prefs(c,"fasting_delivery")
        for(day in days) {
            val time=FastingPlan.reminder(day.date,s,zone)
            val key="${s.revision}|${day.date}"
            if(time<=now && time.atZone(zone).toLocalDate()==today && !delivery.contains(key) && AppointmentScheduler.allowed(c)) {
                synchronized(FastingStore) {
                    val current=FastingStore.load(c)
                    if(current.enabled && current.notifications && current.revision==s.revision && post(c,day,s)) {
                        delivery.edit().putLong(key,today.toEpochDay()).commit()
                    }
                }
            }
        }
        val stale=delivery.all.filter {(it.value as? Long ?: Long.MAX_VALUE)<today.minusDays(45).toEpochDay()}.keys
        if(stale.isNotEmpty())delivery.edit().also {e->stale.forEach {e.remove(it)}}.commit()

    }
    private fun post(c: Context,day: FastingDay,s: FastingSettings): Boolean = runCatching {
        val manager=c.getSystemService(NotificationManager::class.java)
        val signature="${s.soundMode}|${s.sound}|${s.popup}"
        val hash=MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).take(12).joinToString("") {"%02x".format(it)}
        val id="fasting_$hash"
        if(manager.getNotificationChannel(id)==null) {
            manager.createNotificationChannel(NotificationChannel(id,tr("تذكير الصيام المستحب","Voluntary fasting reminders"),
                if(s.popup)NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(if(s.soundMode==SalaryTaskSound.SOUND)Uri.parse(s.sound) else null,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
                enableVibration(s.soundMode==SalaryTaskSound.VIBRATE)
                if(s.soundMode==SalaryTaskSound.VIBRATE)vibrationPattern=longArrayOf(0,350,200,350)
            })
        }
        if(manager.getNotificationChannel(id)?.importance==NotificationManager.IMPORTANCE_NONE)return false
        val open=PendingIntent.getActivity(c,0,Intent(c,FastingActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text=day.title+"\n"+Cal.hijriLabel(day.date)+" • "+Cal.gregLabel(day.date)
        manager.notify("fasting",7501,NotificationCompat.Builder(c,id).setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle(if(s.dayBefore)tr("تذكير بصيام الغد","Tomorrow’s fasting reminder") else tr("تذكير بصيام اليوم","Today’s fasting reminder"))
            .setContentText(day.title).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).build())
        true
    }.getOrDefault(false)
}

class FastingReceiver: BroadcastReceiver() {
    override fun onReceive(c: Context,intent: Intent) {
        if(intent.action !in setOf("com.taqwim.ummalqura.FASTING_REMINDER",Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED,Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"))return
        val pending=goAsync()
        FastingReminders.refresh(c) {pending.finish()}
    }
}
