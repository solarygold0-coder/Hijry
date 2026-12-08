package com.taqwim.ummalqura.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class WeatherNoticePlanTest {
    private val zone=ZoneId.of("Asia/Riyadh")
    @Test fun dailyNoticeHasIndependentSelectedTime() {
        val now=Instant.parse("2026-10-26T10:00:00Z")
        assertEquals(Instant.parse("2026-10-26T15:00:00Z"),WeatherNoticePlan.next(now,zone,1080,null))
    }
    @Test fun missedTimeRequestsSoonWithoutOpeningApp() {
        val now=Instant.parse("2026-10-26T16:00:00Z")
        assertEquals(now.plusSeconds(30),WeatherNoticePlan.next(now,zone,1080,null))
    }
    @Test fun failedDeliveryRetriesWithoutRapidLoop() {
        val now=Instant.parse("2026-10-26T16:05:00Z")
        val attempt=Instant.parse("2026-10-26T16:00:00Z")
        assertEquals(attempt.plusSeconds(1800),WeatherNoticePlan.next(now,zone,1080,null,attempt.toEpochMilli()))
    }
    @Test fun successfulDeliveryAdvancesToNextDay() {
        val now=Instant.parse("2026-10-26T16:00:00Z")
        assertEquals(Instant.parse("2026-10-27T15:00:00Z"),WeatherNoticePlan.next(now,zone,1080,"2026-10-27"))
    }
    @Test fun midnightDoesNotReplayPreviousTomorrow() {
        val now=Instant.parse("2026-10-26T20:59:55Z")
        assertEquals(Instant.parse("2026-10-27T15:00:00Z"),WeatherNoticePlan.next(now,zone,1080,null))
    }
    @Test fun clockRollbackDoesNotPostponeUntilOldClockCatchesUp() {
        val now=Instant.parse("2026-10-26T16:00:00Z")
        assertEquals(now.plusSeconds(1800),WeatherNoticePlan.next(now,zone,1080,null,now.plusSeconds(86400).toEpochMilli()))
    }
    @Test fun dstUsesLocalCalendarDay() {
        val berlin=ZoneId.of("Europe/Berlin")
        val now=Instant.parse("2026-10-24T18:00:00Z")
        assertEquals(Instant.parse("2026-10-25T17:00:00Z"),WeatherNoticePlan.next(now,berlin,1080,"2026-10-25"))
    }
}
