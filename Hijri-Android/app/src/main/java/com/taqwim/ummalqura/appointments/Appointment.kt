package com.taqwim.ummalqura.appointments

import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.Bilingual
import com.taqwim.ummalqura.CoreCal
import java.time.*
import java.time.temporal.ChronoUnit

/** Local civil date/time follows the device time zone, including after a zone change. */
data class Appointment(
    val id: String, val title: String, val notes: String = "",
    val epochDay: Long, val minuteOfDay: Int,
    val repeat: Repeat = Repeat.NONE, val offsets: List<Int> = listOf(0),
    val notify: Boolean = true, val sound: String = "", val vibrate: Boolean = true,
    val revision: Long = System.currentTimeMillis(),
    val soundConfirmed: Boolean = false,
    val excludedWeekdays: Int = 0,
) {
    /** Keep the delivery identity so an already delivered on-time alarm cannot repeat. */
    fun atEventTime(): Appointment = if(offsets==listOf(0)) this else copy(offsets=listOf(0))
}
enum class Repeat(private val labelText: Bilingual) {
    NONE(Bilingual("لا يتكرر", "Does not repeat")), DAILY(Bilingual("يوميًا", "Daily")),
    DAILY_EXCEPT(Bilingual("يوميًا ما عدا…", "Daily except…")), WEEKLY(Bilingual("أسبوعيًا", "Weekly")),
    MONTHLY(Bilingual("شهريًا ميلاديًا", "Monthly (Gregorian)")), YEARLY(Bilingual("سنويًا ميلاديًا", "Yearly (Gregorian)")),
    HIJRI_MONTHLY(Bilingual("شهريًا هجريًا", "Monthly (Hijri)")), HIJRI_YEARLY(Bilingual("سنويًا هجريًا", "Yearly (Hijri)"));

    val label: String get() = labelText.text

}
/** ISO weekday bits (Monday = bit 0). Locale and display order cannot change the schedule. */
object ExcludedWeekdays {
    const val ALL = 0b1111111
    fun valid(mask: Int): Boolean = mask in 1 until ALL
    private fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)
    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0
    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bit(day)
}

data class ReminderTrigger(val eventMillis: Long, val triggerMillis: Long, val offset: Int)

object AppointmentClock {
    /** The suggested time can move forward, but a new draft always opens on today's date. */
    fun initialDraftTime(now: LocalDateTime): LocalDateTime {
        val minute = (now.hour * 60 + now.minute + 60).coerceAtMost(23 * 60 + 59)
        return now.toLocalDate().atTime(minute / 60, minute % 60)
    }


    fun withPeriod(minuteOfDay: Int, afternoon: Boolean): Int =
        minuteOfDay % 720 + if (afternoon) 720 else 0

    fun label(minuteOfDay: Int): String {
        val hour = minuteOfDay / 60
        return "%02d:%02d".format(java.util.Locale.ROOT, if (hour % 12 == 0) 12 else hour % 12, minuteOfDay % 60) +
            if (hour < 12) tr(" صباحًا", " AM") else tr(" مساءً", " PM")
    }
}

object AppointmentTimes {
    /** Saved UTC triggers belong to the currently selected civil time and device zone. */
    fun matchesEvent(a: Appointment,event: Long,zone: ZoneId,calendar: CoreCal): Boolean =
        runCatching {nextEvent(a,event,zone,calendar)==event}.getOrDefault(false)

    /** Recover an undelivered due trigger for at most 24 hours, without duplicating a sent alert. */
    fun recover(a: Appointment, saved: ReminderTrigger, now: Long, delivered: Long): ReminderTrigger? =
        saved.takeIf { a.notify && it.offset in a.offsets && it.triggerMillis <= now &&
            now-it.triggerMillis <= 86_400_000L && delivered < it.eventMillis }

    fun nextEvent(a: Appointment, after: Long, zone: ZoneId, calendar: CoreCal): Long? {
        val anchor = LocalDate.ofEpochDay(a.epochDay)
        val localAfter = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        if (a.repeat == Repeat.DAILY_EXCEPT && !ExcludedWeekdays.valid(a.excludedWeekdays)) return null
        val h = if (a.repeat == Repeat.HIJRI_MONTHLY || a.repeat == Repeat.HIJRI_YEARLY) calendar.hijri(anchor) else null
        val rough = when (a.repeat) {
            Repeat.NONE -> 0L
            Repeat.DAILY, Repeat.DAILY_EXCEPT -> ChronoUnit.DAYS.between(anchor, localAfter)
            Repeat.WEEKLY -> ChronoUnit.DAYS.between(anchor, localAfter) / 7
            Repeat.MONTHLY -> ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(localAfter))
            Repeat.YEARLY -> (localAfter.year - anchor.year).toLong()
            Repeat.HIJRI_MONTHLY, Repeat.HIJRI_YEARLY -> {
                val last = calendar.date(true, 1600, 12, calendar.length(true,1600,12))
                if (localAfter > last) return null
                val first = calendar.date(true,1300,1,1)
                val target = calendar.hijri(maxOf(localAfter,first))
                if (a.repeat == Repeat.HIJRI_YEARLY) (target[0]-h!![0]).toLong()
                else ((target[0]-h!![0])*12 + target[1]-h[1]).toLong()
            }
        }.coerceAtLeast(0)
        // If the only active weekday has already passed today, the next one is seven days away.
        val lookAhead = if (a.repeat == Repeat.DAILY_EXCEPT) 7L else 3L
        for (index in rough..rough + lookAhead) {
            if (a.repeat == Repeat.NONE && index > 0) return null
            val date = when (a.repeat) {
                Repeat.NONE -> anchor
                Repeat.DAILY, Repeat.DAILY_EXCEPT -> anchor.plusDays(index)
                Repeat.WEEKLY -> anchor.plusWeeks(index)
                Repeat.MONTHLY -> YearMonth.from(anchor).plusMonths(index).let { it.atDay(minOf(anchor.dayOfMonth,it.lengthOfMonth())) }
                Repeat.YEARLY -> YearMonth.of(anchor.year+index.toInt(),anchor.month).let { it.atDay(minOf(anchor.dayOfMonth,it.lengthOfMonth())) }
                Repeat.HIJRI_MONTHLY, Repeat.HIJRI_YEARLY -> {
                    val total = h!![0]*12L + h[1]-1 + if (a.repeat==Repeat.HIJRI_MONTHLY) index else index*12
                    val year = (total/12).toInt(); val month = (total%12).toInt()+1
                    if (year !in 1300..1600) return null
                    calendar.date(true,year,month,minOf(h[2],calendar.length(true,year,month)))
                }
            }
            if (a.repeat == Repeat.DAILY_EXCEPT && ExcludedWeekdays.contains(a.excludedWeekdays, date.dayOfWeek)) continue
            val millis = date.atTime(a.minuteOfDay/60,a.minuteOfDay%60).atZone(zone).toInstant().toEpochMilli()
            if (millis >= after) return millis
        }
        return null
    }
    fun nextTrigger(a: Appointment, now: Long, zone: ZoneId, calendar: CoreCal,
        lastDelivered: (Int) -> Long = { 0L }): ReminderTrigger? {
        if (!a.notify) return null
        return a.offsets.mapNotNull { offset ->
            val event = nextEvent(a,maxOf(now+offset*60_000L,lastDelivered(offset)+1),zone,calendar)
            event?.let { ReminderTrigger(it,it-offset*60_000L,offset) }
        }.minByOrNull { it.triggerMillis }
    }
}

/** Shared by the editor and tests so valid appointments cannot silently fail validation. */
enum class AppointmentIssue(private val messageText: Bilingual) {
    TITLE(Bilingual("اكتب اسم الموعد ثم اضغط حفظ", "Enter a name, then tap Save")),
    WEEKDAYS(Bilingual("اختر يومًا واحدًا على الأقل للاستثناء، واترك يومًا واحدًا على الأقل للرنين.", "Exclude at least one day and leave at least one ringing day.")),
    SOUND(Bilingual("اختر نغمة الرنين وأكدها أولًا", "Choose and confirm a ringtone first")),
    OFFSETS(Bilingual("اختر وقتًا واحدًا للتنبيه على الأقل", "Select at least one alert time")),
    PAST(Bilingual("وقت الموعد مضى. اختر تاريخًا ووقتًا قادمين، أو أوقف إشعار الموعد لحفظه دون تنبيه.", "This appointment is in the past. Choose a future date and time, or turn off alerts to save it."));

    val message: String get() = messageText.text

}
object AppointmentValidation {
    fun issue(a: Appointment, now: Long, zone: ZoneId): AppointmentIssue? = when {
        a.title.isBlank() -> AppointmentIssue.TITLE
        a.repeat == Repeat.DAILY_EXCEPT && !ExcludedWeekdays.valid(a.excludedWeekdays) -> AppointmentIssue.WEEKDAYS
        a.notify && a.sound!="silent" && !a.soundConfirmed -> AppointmentIssue.SOUND
        a.notify && a.offsets.isEmpty() -> AppointmentIssue.OFFSETS
        a.notify && a.repeat==Repeat.NONE && LocalDate.ofEpochDay(a.epochDay)
            .atTime(a.minuteOfDay/60,a.minuteOfDay%60).atZone(zone).toInstant().toEpochMilli()<=now -> AppointmentIssue.PAST
        else -> null
    }
}

/** Never replay stale audio after boot; retain a quiet, dated missed-alarm notice instead. */
object AlarmRecovery {
    fun missed(a: Appointment, saved: ReminderTrigger, now: Long, delivered: Long, restarting: Boolean): Boolean =
        a.notify && saved.offset in a.offsets && delivered<saved.eventMillis &&
            saved.triggerMillis<now && (restarting || now-saved.triggerMillis>180_000L)
}
