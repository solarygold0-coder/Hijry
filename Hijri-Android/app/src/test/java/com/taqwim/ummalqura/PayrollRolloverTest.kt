package com.taqwim.ummalqura
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
class PayrollRolloverTest {
 @Test fun delayedMonthEndPaymentRemainsDueOnNextMonthFirst() {
  val today=LocalDate.of(2025,6,1)
  assertEquals(today,CustomPayroll.next(today,31,PayWeekend.NEXT))
 }
 @Test fun followingDayMovesToNextActualPayment() {
  assertEquals(LocalDate.of(2025,6,30),CustomPayroll.next(LocalDate.of(2025,6,2),31,PayWeekend.NEXT))
 }
}
