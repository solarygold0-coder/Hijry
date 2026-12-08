package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.*
import org.junit.Assert.*
import org.junit.Test

class AppointmentOffsetMigrationTest {
    private fun old(offsets: List<Int>) = Appointment("id","موعد",epochDay=20000,minuteOfDay=600,
        offsets=offsets,revision=123,sound="content://tone",soundConfirmed=true)

    @Test fun removesEveryEarlyOffset() {
        val a=old(listOf(5,15,30,60,1440))
        assertEquals(a.copy(offsets=listOf(0)),a.atEventTime())
    }
    @Test fun preservesDeliveredIdentityAndOtherSettings() {
        val a=old(listOf(0,5)).copy(repeat=Repeat.WEEKLY,notes="notes",vibrate=false)
        assertEquals(a.copy(offsets=listOf(0)),a.atEventTime())
        assertEquals(a.revision,a.atEventTime().revision)
    }
    @Test fun normalizationIsStableAndRestoresMissingOnTimeAlarm() {
        val a=old(emptyList()).atEventTime()
        assertEquals(listOf(0),a.offsets)
        assertSame(a,a.atEventTime())
    }
    @Test fun rejectsRecoveredEarlyAlarmButPreservesUndeliveredOnTimeAlarm() {
        val a=old(listOf(0,5)).atEventTime()
        assertNull(AppointmentTimes.recover(a,ReminderTrigger(600000,300000,5),400000,0))
        val onTime=ReminderTrigger(600000,600000,0)
        assertEquals(onTime,AppointmentTimes.recover(a,onTime,600001,0))
        assertNull(AppointmentTimes.recover(a,onTime,600001,600000))
    }
}
