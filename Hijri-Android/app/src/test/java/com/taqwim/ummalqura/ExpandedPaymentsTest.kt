package com.taqwim.ummalqura
import org.junit.Assert.*
import org.junit.Test
import java.time.*
class ExpandedPaymentsTest {
    @Test fun newSupportProgramsHaveDistinctNextPayments() {
        val today=LocalDate.of(2026,10,18)
        for(kind in listOf(PaymentKind.PENSION,PaymentKind.INSURANCE,PaymentKind.SANED,PaymentKind.SOCIAL_SECURITY))
            assertEquals(LocalDate.of(2026,11,1),SaudiPayments.next(today,kind).date)
        assertEquals(LocalDate.of(2026,10,26),SaudiPayments.next(today,PaymentKind.DISABILITY).date)
        assertEquals(LocalDate.of(2026,10,25),SaudiPayments.next(today,PaymentKind.HOUSING).date)
    }
    @Test fun supportWeekendDatesAreEstimatedAndDoNotCopySalaryRule() {
        val month=YearMonth.of(2026,6)
        assertEquals(LocalDate.of(2026,6,28),SaudiPayments.forMonth(PaymentKind.DISABILITY,month).date)
        assertTrue(SaudiPayments.forMonth(PaymentKind.DISABILITY,month).estimated)
        assertTrue(SaudiPayments.forMonth(PaymentKind.SANED,month).estimated)
        assertEquals(LocalDate.of(2026,4,30),SaudiPayments.forMonth(PaymentKind.SOCIAL_SECURITY,YearMonth.of(2026,5)).date)
        assertEquals(LocalDate.of(2026,8,2),SaudiPayments.forMonth(PaymentKind.SOCIAL_SECURITY,YearMonth.of(2026,8)).date)
    }
    @Test fun customCompanyDateClampsFebruaryAndIncludesToday() {
        assertEquals(LocalDate.of(2027,2,28),CustomPayroll.next(LocalDate.of(2027,2,1),31,PayWeekend.NONE))
        assertEquals(LocalDate.of(2026,10,18),CustomPayroll.next(LocalDate.of(2026,10,18),18,PayWeekend.NONE))
    }
    @Test fun customWeekendPolicyAndYearBoundaryRemainIndependent() {
        val friday=LocalDate.of(2026,12,25)
        assertEquals(friday.minusDays(1),CustomPayroll.next(friday.minusDays(3),25,PayWeekend.PREVIOUS))
        assertEquals(friday.plusDays(2),CustomPayroll.next(friday.minusDays(3),25,PayWeekend.NEXT))
        assertEquals(LocalDate.of(2027,1,1),CustomPayroll.next(LocalDate.of(2026,12,31),1,PayWeekend.NONE))
    }
}
