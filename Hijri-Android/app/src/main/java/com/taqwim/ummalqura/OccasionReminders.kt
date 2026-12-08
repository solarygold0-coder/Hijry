package com.taqwim.ummalqura

import java.time.*

data class OccasionCandidate(val id: String,val title: String,val date: LocalDate,val payment: Boolean=false)
data class OccasionNotice(val event: OccasionCandidate,val daysBefore: Int) {
    val deliveryKey: String get() = "${event.id}|${event.date.toEpochDay()}|$daysBefore"
}
object OccasionReminderPlan {
    fun due(events: List<OccasionCandidate>,now: Instant,zone: ZoneId,minute: Int): List<OccasionNotice> {
        require(minute in 0..1439)
        val today=now.atZone(zone).toLocalDate()
        if(now<today.atTime(minute/60,minute%60).atZone(zone).toInstant()) return emptyList()
        return events.mapNotNull { e -> when {
            e.date==today -> OccasionNotice(e,0)
            e.payment && e.date==today.plusDays(1) -> OccasionNotice(e,1)
            else -> null
        }}.distinctBy { it.deliveryKey }
    }
    /** Recover at most two missed civil days; an initial install does not replay history. */
    fun scanDates(now: Instant, zone: ZoneId, minute: Int, completedDay: Long?): List<LocalDate> {
        require(minute in 0..1439)
        val today = now.atZone(zone).toLocalDate()
        val dueToday = now >= today.atTime(minute / 60, minute % 60).atZone(zone).toInstant()
        val end = if (dueToday) today else today.minusDays(1)
        val start = maxOf(today.minusDays(2).toEpochDay(),
            (completedDay ?: today.minusDays(1).toEpochDay()).coerceAtMost(today.toEpochDay()) + 1)
        // Always reconsider today's unsent notices (for example after an event is unmuted).
        val days = if (start <= end.toEpochDay()) (start..end.toEpochDay()).map(LocalDate::ofEpochDay) else emptyList()
        return (days + if (dueToday) listOf(today) else emptyList()).distinct()
    }
    fun retryCheck(now: Instant, zone: ZoneId, minute: Int, completedDay: Long): Instant =
        if (scanDates(now, zone, minute, completedDay).any { it.toEpochDay() > completedDay })
            minOf(nextCheck(now, zone, minute), now.plusSeconds(30 * 60))
        else nextCheck(now, zone, minute)

    fun nextCheck(now: Instant,zone: ZoneId,minute: Int): Instant {
        require(minute in 0..1439)
        val date=now.atZone(zone).toLocalDate()
        val target=date.atTime(minute/60,minute%60).atZone(zone).toInstant()
        return if(target>now) target else date.plusDays(1).atTime(minute/60,minute%60).atZone(zone).toInstant()
    }
}
object OccasionOrdering {
    fun merge(current: List<String>,saved: List<String>): List<String> {
        val available=current.distinct()
        return saved.filter { it in available }.distinct()+available.filter { it !in saved }
    }
    fun move(ids: List<String>,from: String,to: String): List<String> {
        val start=ids.indexOf(from); val end=ids.indexOf(to)
        if(start<0 || end<0 || start==end)return ids
        return ids.toMutableList().apply {add(end,removeAt(start))}
    }
}
