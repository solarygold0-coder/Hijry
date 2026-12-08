package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.taqwim.ummalqura.appointments.AlarmStorage
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SalaryTasksTest {
    @Test fun taskEntryIsRestrictedToSalaryCards() {
        assertTrue(SalaryTasks.isPayroll("payment:SALARY"))
        assertTrue(SalaryTasks.isPayroll("company:ARAMCO"))
        assertTrue(SalaryTasks.isPayroll("company:SABIC"))
        assertTrue(SalaryTasks.isPayroll("payment:CITIZEN"))
        assertTrue(SalaryTasks.isPayroll("payment:PENSION"))
        assertFalse(SalaryTasks.isPayroll("school:holiday"))
        assertFalse(SalaryTasks.isPayroll("season"))
    }
    @Test fun selectedDaysAndAlertSettingsSurviveReload() {
        val context=RuntimeEnvironment.getApplication()
        val task=SalaryTask(payroll="payment:SALARY",text="سداد الإيجار",offsets=setOf(-1,0,1),
            soundMode=SalaryTaskSound.VIBRATE,popup=true)
        assertTrue(SalaryTasks.save(context,task))
        assertEquals(task,SalaryTasks.all(context).first {it.id==task.id})
    }
    @Test fun invalidDaysOrBlankTasksAreRejected() {
        val context=RuntimeEnvironment.getApplication()
        assertFalse(SalaryTasks.save(context,SalaryTask(payroll="payment:SALARY",text="")))
        assertFalse(SalaryTasks.save(context,SalaryTask(payroll="payment:SALARY",text="Rent",offsets=emptySet())))
        assertFalse(SalaryTasks.save(context,SalaryTask(payroll="payment:SALARY",text="Rent",offsets=setOf(2))))
        assertFalse(SalaryTasks.save(context,SalaryTask(payroll="season",text="Rent")))
    }
    @Test fun editingReplacesTheSameTaskAndDeletionPersists() {
        val context=RuntimeEnvironment.getApplication()
        val task=SalaryTask(payroll="payment:SALARY",text="Old")
        assertTrue(SalaryTasks.save(context,task))
        assertTrue(SalaryTasks.save(context,task.copy(text="New")))
        assertEquals(1,SalaryTasks.all(context).count {it.id==task.id})
        assertTrue(SalaryTasks.delete(context,task.id))
        assertFalse(SalaryTasks.all(context).any {it.id==task.id})
    }
    @Test fun reminderDaysCanCrossMonthAndYearBoundaries() {
        val task=SalaryTask(payroll="payment:SALARY",text="Rent",offsets=setOf(-1,0,1))
        val zone=ZoneId.of("Asia/Riyadh")
        val date=LocalDate.of(2027,1,1)
        val notices=SalaryTaskPlan.notices(task,listOf(date),zone)
        assertEquals(listOf(date.minusDays(1),date,date.plusDays(1)),notices.map {it.at.atZone(zone).toLocalDate()})
        assertTrue(notices.all {it.at.atZone(zone).hour==9})
        assertEquals(3,notices.map {it.key}.distinct().size)
    }
    @Test fun yesterdayPaydayRemainsAvailableForAfterReminder() {
        val context=RuntimeEnvironment.getApplication()
        val date=SaudiPayments.forMonth(PaymentKind.SALARY,YearMonth.of(2026,11)).date
        assertTrue(SalaryTasks.dates(context,"payment:SALARY",date.plusDays(1)).contains(date))
    }
    @Test fun unsetCompanyPaydayDoesNotInventAReminderDate() {
        val context=RuntimeEnvironment.getApplication()
        AlarmStorage.prefs(context,"company_payroll").edit().clear().commit()
        assertTrue(SalaryTasks.dates(context,"company:ARAMCO",LocalDate.of(2026,11,22)).isEmpty())
    }
    @Test fun companyWeekendShiftDrivesTaskDates() {
        val context=RuntimeEnvironment.getApplication()
        AlarmStorage.prefs(context,"company_payroll").edit().putInt("ARAMCO_day",27)
            .putString("ARAMCO_weekend","PREVIOUS").commit()
        val adjusted=LocalDate.of(2026,11,26)
        assertTrue(SalaryTasks.dates(context,"company:ARAMCO",adjusted.plusDays(1)).contains(adjusted))
    }
    @Test fun pensionAndSalaryTasksHaveIndependentOwnersAndDates() {
        val context=RuntimeEnvironment.getApplication()
        val pension=SalaryTask(payroll="payment:PENSION",text="Pension task",offsets=setOf(1))
        val salary=SalaryTask(payroll="payment:SALARY",text="Salary task",offsets=setOf(-1))
        assertTrue(SalaryTasks.save(context,pension))
        assertTrue(SalaryTasks.save(context,salary))
        assertEquals(listOf(pension),SalaryTasks.all(context).filter {it.payroll=="payment:PENSION"})
        val month=YearMonth.of(2026,12)
        val pensionDay=SaudiPayments.forMonth(PaymentKind.PENSION,month).date
        assertTrue(SalaryTasks.dates(context,pension.payroll,pensionDay).contains(pensionDay))
        assertTrue(SalaryTasks.delete(context,pension.id))
        assertTrue(SalaryTasks.all(context).any {it.id==salary.id})
        val notices=SalaryTaskPlan.notices(salary,
            listOf(SaudiPayments.forMonth(PaymentKind.SALARY,month).date),ZoneId.of("Asia/Riyadh"))
        assertTrue(notices.all {it.task.payroll=="payment:SALARY" && it.offset == -1})
    }

    @Test fun taskTimeIsPreservedWhenGlobalReminderTimeChanges() {
        val context=RuntimeEnvironment.getApplication()
        val task=SalaryTask(payroll="payment:PENSION",text="Rent",minute=1115)
        assertTrue(SalaryTasks.save(context,task))
        OccasionPreferences.prefs(context).edit().putInt("minute",420).commit()
        val restored=SalaryTasks.all(context).single {it.id==task.id}
        assertEquals(1115,restored.minute)
        val zone=ZoneId.of("Asia/Riyadh")
        val dates=listOf(LocalDate.of(2026,12,1),LocalDate.of(2027,1,1))
        val notices=SalaryTaskPlan.notices(restored,dates,zone)
        assertTrue(notices.all { it.at.atZone(zone).toLocalTime()==LocalTime.of(18,35) })
    }

    @Test fun previousTasksReceiveOnePersistentTimeDuringUpgrade() {
        val context=RuntimeEnvironment.getApplication()
        val task=SalaryTask(payroll="payment:PENSION",text="Old")
        assertTrue(SalaryTasks.save(context,task))
        val storage=AlarmStorage.prefs(context,"salary_tasks")
        val data=org.json.JSONArray(storage.getString("tasks","[]"))
        for(index in 0 until data.length())data.getJSONObject(index).remove("minute")
        storage.edit().putString("tasks",data.toString()).commit()
        OccasionPreferences.prefs(context).edit().putInt("minute",615).commit()
        assertEquals(615,SalaryTasks.all(context).first {it.id==task.id}.minute)
        OccasionPreferences.prefs(context).edit().putInt("minute",700).commit()
        assertEquals(615,SalaryTasks.all(context).first {it.id==task.id}.minute)
    }

    @Test fun savingAfterPartialCorruptionPreservesCompleteRecoveryData() {
        val context=RuntimeEnvironment.getApplication()
        val storage=AlarmStorage.prefs(context,"salary_tasks")
        storage.edit().clear().commit()
        val task=SalaryTask(payroll="payment:SALARY",text="Keep me")
        assertTrue(SalaryTasks.save(context,task))
        val array=org.json.JSONArray(storage.getString("tasks","[]"))
        array.put(org.json.JSONObject().put("id","damaged"))
        val original=array.toString()
        storage.edit().putString("tasks",original).commit()
        assertEquals(listOf(task),SalaryTasks.all(context))
        assertEquals(original,storage.getString("tasks",null))
        assertTrue(SalaryTasks.save(context,task.copy(text="Updated")))
        assertEquals(original,storage.getString("tasks_recovery",null))
        storage.edit().putString("tasks","different broken content").commit()
        assertFalse(SalaryTasks.delete(context,task.id))
        assertEquals(original,storage.getString("tasks_recovery",null))
        assertEquals("different broken content",storage.getString("tasks",null))
    }
    @Test fun malformedCompanyDayDoesNotBlockOtherPayrollTasks() {
        val context=RuntimeEnvironment.getApplication()
        AlarmStorage.prefs(context,"company_payroll").edit().putString("ARAMCO_day","broken").commit()
        assertTrue(SalaryTasks.dates(context,"company:ARAMCO",LocalDate.of(2026,11,22)).isEmpty())
        assertTrue(SalaryTasks.dates(context,"payment:SALARY",LocalDate.of(2026,11,22)).isNotEmpty())
    }

}
