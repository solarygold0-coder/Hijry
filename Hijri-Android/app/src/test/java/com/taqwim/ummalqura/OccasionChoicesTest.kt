package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class OccasionChoicesTest {
    @Test fun hidingDoesNotMute() {
        val id="payment:SALARY"
        val event=OccasionCandidate(id,"راتب",LocalDate.of(2026,10,27),true)
        assertTrue(OccasionChoices.visible(listOf(id),setOf(id)).isEmpty())
        assertEquals(listOf(event),OccasionChoices.notifiable(listOf(event),emptySet()))
    }
    @Test fun mutingKeepsCardAndOtherNotices() {
        val day=LocalDate.of(2026,10,27)
        val salary=OccasionCandidate("payment:SALARY","راتب",day,true)
        val telecom=OccasionCandidate(BillKind.TELECOM.id,"اتصالات",day)
        assertEquals(listOf(telecom),OccasionChoices.notifiable(listOf(salary,telecom),setOf(salary.id)))
        assertEquals(listOf(salary.id,telecom.id),OccasionChoices.visible(listOf(salary.id,telecom.id),emptySet()))
    }
    @Test fun catalogIncludesHiddenAndUnconfiguredEvents() {
        val catalog=OccasionChoices.catalog()
        PaymentKind.entries.forEach {assertTrue(catalog.containsKey("payment:${it.name}"))}
        assertEquals(setOf(BillKind.TELECOM.id),catalog.keys.filter {it.startsWith("bill:")}.toSet())
        assertTrue(catalog.containsKey("company:ARAMCO"))
        assertTrue(catalog.containsKey("school:extra4"))
        assertTrue(catalog.containsKey("عيد الفطر المبارك"))
    }
    @Test fun restoringPreservesSavedOrder() {
        val order=listOf("payment:SALARY",BillKind.TELECOM.id,"season")
        assertEquals(listOf("payment:SALARY","season"),OccasionChoices.visible(order,setOf(BillKind.TELECOM.id)))
        assertEquals(order,OccasionChoices.visible(order,emptySet()))
    }
}
