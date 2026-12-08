package com.taqwim.ummalqura
import org.junit.Test
import org.junit.Assert.*
import java.io.FileInputStream
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
class CalendarReferenceAuditTest {
 @Test fun allBundledDatesMatchIndependentUmmAlQuraReferenceAndRoundTrip() {
  val c=CoreCal(FileInputStream("src/main/assets/ummalqura.bin"));var d=c.min();var count=0;var months=0
  while(d<=c.max()) {
   val h=c.hijri(d);val r=HijrahDate.from(d)
   assertArrayEquals(d.toString(),intArrayOf(r.get(ChronoField.YEAR),r.get(ChronoField.MONTH_OF_YEAR),r.get(ChronoField.DAY_OF_MONTH)),h)
   assertEquals(d,c.date(true,h[0],h[1],h[2]))
   if(h[2]==1) {assertEquals(r.lengthOfMonth(),c.length(true,h[0],h[1]));months++}
   count++;d=d.plusDays(1)
  }
  assertEquals(106665,count);assertEquals(3612,months)
 }
}
