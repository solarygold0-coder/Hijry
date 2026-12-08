package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class AppointmentValidationTest {
    private val zone=ZoneId.of("Asia/Riyadh")
    private val date=LocalDate.of(2026,10,18)
    private val now=date.atTime(8,0).atZone(zone).toInstant().toEpochMilli()
    private fun valid()=Appointment("stable-id","موعد",epochDay=date.toEpochDay(),minuteOfDay=9*60,soundConfirmed=true)
    @Test fun futureConfirmedAppointmentCanBeSaved() {
        assertNull(AppointmentValidation.issue(valid(),now,zone))
    }
    @Test fun missingTitleOrAlertTimeHasExplicitReason() {
        assertEquals(AppointmentIssue.TITLE,AppointmentValidation.issue(valid().copy(title="  "),now,zone))
        assertEquals(AppointmentIssue.OFFSETS,AppointmentValidation.issue(valid().copy(offsets=emptyList()),now,zone))
    }
    @Test fun confirmingSoundUnblocksSameDraftWithoutChangingItsTimeOrId() {
        val draft=valid().copy(soundConfirmed=false)
        assertEquals(AppointmentIssue.SOUND,AppointmentValidation.issue(draft,now,zone))
        val confirmed=draft.copy(sound="content://media/internal/audio/media/1",soundConfirmed=true)
        assertNull(AppointmentValidation.issue(confirmed,now,zone))
        assertEquals(draft.id,confirmed.id)
        assertEquals(draft.minuteOfDay,confirmed.minuteOfDay)
    }
    @Test fun pastOnceIsRejectedButHistoricalAndRecurringAppointmentsCanBeSaved() {
        val past=valid().copy(minuteOfDay=8*60)
        assertEquals(AppointmentIssue.PAST,AppointmentValidation.issue(past,now,zone))
        assertNull(AppointmentValidation.issue(past.copy(repeat=Repeat.DAILY),now,zone))
        assertNull(AppointmentValidation.issue(past.copy(notify=false,soundConfirmed=false,offsets=emptyList()),now,zone))
    }
}
