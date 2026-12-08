package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TelecomBillTest {
    private fun date(day: String) = LocalDate.parse(day)

    @Test fun monthlyBillUsesTodayAndClampsShortMonths() {
        assertEquals(date("2026-11-28"), MonthlyBills.next(date("2026-11-28"), 28))
        assertEquals(date("2026-12-28"), MonthlyBills.next(date("2026-11-29"), 28))
        assertEquals(date("2027-02-28"), MonthlyBills.next(date("2027-02-01"), 31))
        assertEquals(date("2028-02-29"), MonthlyBills.next(date("2028-02-01"), 31))
    }

    @Test fun enabledTelecomReminderCreatesOnlyTheNextBill() {
        Cal.initialize(java.io.File("src/main/assets/ummalqura.bin").inputStream())
        val from = date("2026-10-24")
        val telecom = BillKind.TELECOM
        assertTrue(Cal.upcoming(from, 400).none { it.id.startsWith("bill:") })
        val configured = Cal.upcoming(from, 400, billDays = mapOf(telecom to 5)).filter { it.id.startsWith("bill:") }
        assertEquals(telecom.id, configured.single().id)
        assertEquals(date("2026-11-05"), configured.single().date)
    }

    @Test fun telecomReminderIsSentOnItsDateOnly() {
        val event = OccasionCandidate(BillKind.TELECOM.id, "Telecom bill", date("2026-11-05"))
        val zone = ZoneId.of("Asia/Riyadh")
        fun due(day: LocalDate) = OccasionReminderPlan.due(listOf(event, event),
            day.atTime(10, 0).atZone(zone).toInstant(), zone, 540)
        assertTrue(due(event.date.minusDays(1)).isEmpty())
        assertEquals(event, due(event.date).single().event)
        assertTrue(due(event.date.plusDays(1)).isEmpty())
    }
}
