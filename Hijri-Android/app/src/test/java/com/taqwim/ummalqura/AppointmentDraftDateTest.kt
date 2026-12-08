package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.AppointmentClock
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AppointmentDraftDateTest {
    @Test fun normalTimeIsSuggestedAnHourAhead() {
        val now = LocalDateTime.of(2026, 12, 6, 9, 24, 35)
        assertEquals(LocalDateTime.of(2026, 12, 6, 10, 24), AppointmentClock.initialDraftTime(now))
    }

    @Test fun lateDraftRemainsOnToday() {
        val now = LocalDateTime.of(2026, 12, 31, 23, 45)
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 59), AppointmentClock.initialDraftTime(now))
    }
}
