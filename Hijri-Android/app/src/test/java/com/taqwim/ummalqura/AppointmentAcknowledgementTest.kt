package com.taqwim.ummalqura

import android.content.Context
import android.content.Intent
import com.taqwim.ummalqura.appointments.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,31,36])
class AppointmentAcknowledgementTest {
    private lateinit var context: Context
    private val appointment=Appointment("recurring","موعد",epochDay=LocalDate.of(2026,11,24).toEpochDay(),
        minuteOfDay=720,repeat=Repeat.DAILY,revision=10,sound="silent")
    @Before fun setup() {
        context=RuntimeEnvironment.getApplication()
        AlarmStorage.prefs(context,"appointments").edit().clear().commit()
        AlarmStorage.prefs(context,"appointment_snoozes").edit().clear().commit()
        assertTrue(AppointmentStore.save(context,appointment))
    }
    @Test fun stopFromOlderOccurrencePreservesNewerUnacknowledgedAlarm() {
        AppointmentStore.mark(context,appointment,0,2000)
        assertFalse(AppointmentStore.acknowledge(context,appointment,1000))
        assertEquals(2000L,AppointmentStore.unacknowledged(context,appointment)?.eventMillis)
        assertTrue(AppointmentStore.acknowledge(context,appointment,2000))
        assertNull(AppointmentStore.unacknowledged(context,appointment))
    }
    @Test fun stopFromPreviousRevisionPreservesNewerEdit() {
        val newer=appointment.copy(revision=11)
        assertTrue(AppointmentStore.save(context,newer))
        AppointmentStore.mark(context,newer,0,2000)
        assertFalse(AppointmentStore.acknowledge(context,appointment,2000))
        assertEquals(2000L,AppointmentStore.unacknowledged(context,newer)?.eventMillis)
    }
    @Test fun delayedOldDeliveryCannotRewindHistoryOrUnacknowledgedEvent() {
        AppointmentStore.mark(context,appointment,0,2000)
        AppointmentStore.mark(context,appointment,0,1000)
        assertEquals(2000L,AppointmentStore.last(context,appointment,0))
        assertEquals(2000L,AppointmentStore.unacknowledged(context,appointment)?.eventMillis)
    }
    @Test fun staleSnoozeActionCannotReplaceNewerOccurrence() {
        AppointmentStore.mark(context,appointment,0,2000)
        AppointmentScheduler.snooze(context,Intent().putExtra("id",appointment.id)
            .putExtra("revision",appointment.revision).putExtra("event",1000L))
        assertFalse(AlarmStorage.prefs(context,"appointment_snoozes").contains(appointment.id))
        assertEquals(2000L,AppointmentStore.unacknowledged(context,appointment)?.eventMillis)
    }
}
