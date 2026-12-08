package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class SuhoorAndFinancialTest {
    private val c=RuntimeEnvironment.getApplication()
    private val zone=ZoneId.of("Asia/Riyadh")
    private val settings=FastingSettings(enabled=true,types=setOf(FastingType.MONDAY,FastingType.THURSDAY))
    private val start=LocalDate.of(2026,11,29)
    @Before fun setup() {Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ARABIC)}
    @Test fun proposedSuhoorUsesTheNextSelectedFastingDate() {
        val expected=FastingPlan.upcoming(start,settings,1).single().date
        val date=SuhoorAlarms.suggestedDate(settings,start.atStartOfDay(zone).toInstant(),zone)
        assertEquals(expected,date)
    }
    @Test fun anElapsedMorningAdvancesToNextSelectedDay() {
        val days=FastingPlan.upcoming(start,settings,2)
        val now=days.first().date.atTime(4,0).atZone(zone).toInstant()
        assertEquals(days.last().date,SuhoorAlarms.suggestedDate(settings,now,zone))
    }
    @Test fun manualSuhoorWorksWhenVoluntaryFastingIsDisabled() {
        val off=settings.copy(enabled=false)
        assertEquals(start,SuhoorAlarms.suggestedDate(off,start.atTime(1,0).atZone(zone).toInstant(),zone))
        assertEquals(start.plusDays(1),SuhoorAlarms.suggestedDate(off,start.atTime(4,0).atZone(zone).toInstant(),zone))
    }
    @Test fun calendarEndDoesNotProduceAnExpiredOrUnsupportedAlarm() {
        val now=Cal.maxDate.atTime(23,0).atZone(zone).toInstant()
        assertNull(SuhoorAlarms.suggestedDate(settings.copy(enabled=false),now,zone))
        assertNull(SuhoorAlarms.suggestedDate(settings,now.plusSeconds(86400),zone))
    }
    @Test fun openingDraftDoesNotSaveOrEnableAutomaticRecurrence() {
        val before=AppointmentStore.all(c)
        val draft=SuhoorAlarms.draft(settings,start.atStartOfDay(zone).toInstant(),zone)!!
        assertTrue(draft.id.startsWith(SuhoorAlarms.PREFIX));assertEquals(Repeat.NONE,draft.repeat)
        assertEquals(210,draft.minuteOfDay);assertEquals(before,AppointmentStore.all(c))
    }
    @Test fun reopeningEditsExistingFutureSuhoorEvenIfItWasDisabled() {
        val now=System.currentTimeMillis();val date=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().plusDays(1)
        val ordinary=Appointment("ordinary","other",epochDay=date.toEpochDay(),minuteOfDay=60,sound="silent")
        val suhoor=Appointment("suhoor-saved","سحور",epochDay=date.toEpochDay(),minuteOfDay=210,notify=false,sound="silent")
        assertTrue(AppointmentStore.save(c,ordinary));assertTrue(AppointmentStore.save(c,suhoor))
        assertEquals(suhoor,SuhoorAlarms.existing(c,now))
    }
    @Test fun everyFinancialCategorySupportsTasksAndNonFinancialOnesDoNot() {
        PaymentKind.entries.forEach {assertTrue(SalaryTasks.isFinancial("payment:${it.name}"))}
        CompanyPay.entries.forEach {assertTrue(SalaryTasks.isFinancial("company:${it.name}"))}
        BillKind.entries.forEach {assertTrue(SalaryTasks.isFinancial(it.id))}
        listOf("fasting","season","school:holiday","study_suspension").forEach {assertFalse(SalaryTasks.isFinancial(it))}
    }
    @Test fun billTasksStaySeparateAndRepeatOnTheConfiguredMonthlyDate() {
        OccasionPreferences.saveBill(c,BillKind.TELECOM,31,true)
        val bill=SalaryTask(payroll=BillKind.TELECOM.id,text="سداد الفاتورة",offsets=setOf(-1,0,1),minute=615)
        val pension=SalaryTask(payroll="payment:PENSION",text="مهمة التقاعد")
        assertTrue(SalaryTasks.save(c,bill));assertTrue(SalaryTasks.save(c,pension))
        val dates=SalaryTasks.dates(c,BillKind.TELECOM.id,LocalDate.of(2027,1,15))
        assertTrue(LocalDate.of(2027,2,28) in dates)
        val notices=SalaryTaskPlan.notices(bill,listOf(LocalDate.of(2027,2,28)),zone)
        assertEquals(listOf(LocalDate.of(2027,2,27),LocalDate.of(2027,2,28),LocalDate.of(2027,3,1)),notices.map {it.at.atZone(zone).toLocalDate()})
        assertEquals(listOf(bill),SalaryTasks.all(c).filter {it.payroll==BillKind.TELECOM.id})
        assertFalse(SalaryTasks.timingLabel(BillKind.TELECOM.id,0).contains("راتب"))
        OccasionPreferences.saveBill(c,BillKind.TELECOM,31,false)
        assertTrue(SalaryTasks.dates(c,BillKind.TELECOM.id,start).isEmpty())
    }
}
