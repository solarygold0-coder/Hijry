package com.taqwim.ummalqura

import android.content.Context
import com.taqwim.ummalqura.appointments.*
import java.time.*
import java.util.UUID

internal object SuhoorAlarms {
    const val PREFIX="suhoor-"
    const val DEFAULT_MINUTE=210 // Editable suggestion, not a calculated Fajr time.
    fun suggestedDate(settings: FastingSettings,now: Instant,zone: ZoneId,minute: Int=DEFAULT_MINUTE): LocalDate? {
        require(minute in 0..1439)
        val today=now.atZone(zone).toLocalDate()
        if(today>Cal.maxDate)return null
        fun future(d: LocalDate)=d.atTime(minute/60,minute%60).atZone(zone).toInstant()>now
        FastingPlan.upcoming(today,settings,16).firstOrNull {future(it.date)}?.let {return it.date}
        val fallback=(if(future(today))today else today.plusDays(1)).coerceIn(Cal.minDate,Cal.maxDate)
        return fallback.takeIf {future(it)}
    }
    fun draft(settings: FastingSettings,now: Instant=Instant.now(),zone: ZoneId=ZoneId.systemDefault()): Appointment? {
        val date=suggestedDate(settings,now,zone) ?: return null
        return Appointment(PREFIX+UUID.randomUUID(),tr("منبّه السحور", "Suhoor alarm"),epochDay=date.toEpochDay(),minuteOfDay=DEFAULT_MINUTE)
    }
    fun existing(c: Context,now: Long=System.currentTimeMillis()): Appointment? {
        val zone=ZoneId.systemDefault();val calendar=AppointmentScheduler.calendar(c)
        return AppointmentStore.all(c).filter {it.id.startsWith(PREFIX)}.mapNotNull {a->
            runCatching {AppointmentTimes.nextEvent(a,now,zone,calendar)}.getOrNull()?.let {a to it}
        }.minByOrNull {it.second}?.first
    }
}
