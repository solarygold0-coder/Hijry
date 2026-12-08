package com.taqwim.ummalqura

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SalaryTaskRecoveryTest {
    @Test fun recoversOnceAcrossMidnightAndExpiresAfterOneDay() {
        val zone = ZoneId.of("Asia/Riyadh")
        val payday = LocalDate.of(2027, 1, 1)
        val task = SalaryTask(payroll = "payment:SALARY", text = "Rent", sound = "", minute = 23 * 60 + 58, offsets = setOf(0))
        val notices = SalaryTaskPlan.notices(task, listOf(payday), zone)
        val afterMidnight = payday.plusDays(1).atTime(0, 5).atZone(zone).toInstant()
        assertEquals(notices, SalaryTaskPlan.due(notices, afterMidnight) { false })
        assertTrue(SalaryTaskPlan.due(notices, afterMidnight) { it == notices.single().key }.isEmpty())
        assertTrue(SalaryTaskPlan.due(notices, afterMidnight.plusSeconds(86_400)) { false }.isEmpty())
        assertTrue(SalaryTaskPlan.due(notices, afterMidnight.minusSeconds(600)) { false }.isEmpty())
    }
}
