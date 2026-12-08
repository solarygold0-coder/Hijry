package com.taqwim.ummalqura

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class FastingTest {
    @Before fun init() {Cal.initialize(RuntimeEnvironment.getApplication().assets.open("ummalqura.bin"))}
    private val all=FastingSettings(enabled=true,types=FastingType.entries.toSet())
    @Test fun ramadanEidAndTashriqNeverProduceVoluntaryReminders() {
        for(day in 1..Cal.hijriMonthLength(1448,9))assertTrue(FastingPlan.reasons(Cal.fromHijri(1448,9,day),all).isEmpty())
        assertTrue(FastingPlan.reasons(Cal.fromHijri(1448,10,1),all).isEmpty())
        for(day in 10..13)assertTrue(FastingPlan.reasons(Cal.fromHijri(1448,12,day),all).isEmpty())
    }
    @Test fun whiteDaysSkipThirteenthDhulHijjah() {
        val s=all.copy(types=setOf(FastingType.WHITE))
        assertTrue(FastingPlan.reasons(Cal.fromHijri(1448,12,13),s).isEmpty())
        assertEquals(setOf(FastingType.WHITE),FastingPlan.reasons(Cal.fromHijri(1448,12,14),s))
        assertEquals(setOf(FastingType.WHITE),FastingPlan.reasons(Cal.fromHijri(1448,12,15),s))
    }
    @Test fun arafahIsSkippedForPilgrimsEvenWhenAnotherTypeMatches() {
        val date=Cal.fromHijri(1448,12,9)
        assertTrue(FastingType.ARAFAH in FastingPlan.reasons(date,all))
        assertTrue(FastingPlan.reasons(date,all.copy(pilgrim=true)).isEmpty())
    }
    @Test fun firstNineAndAshuraUseHijriDates() {
        for(day in 1..9)assertTrue(FastingType.DHUL_HIJJAH in FastingPlan.reasons(Cal.fromHijri(1448,12,day),all))
        for(day in 9..10)assertTrue(FastingType.ASHURA in FastingPlan.reasons(Cal.fromHijri(1448,1,day),all))
        assertFalse(FastingType.ASHURA in FastingPlan.reasons(Cal.fromHijri(1448,1,11),all))
    }
    @Test fun shawwalUsesOnlyTheUsersChosenSixDaysAndYear() {
        val s=all.copy(types=setOf(FastingType.SHAWWAL),shawwalYear=1448,shawwalDays=setOf(2,5,8,11,17,24))
        for(day in 2..29)assertEquals(day in s.shawwalDays,FastingPlan.reasons(Cal.fromHijri(1448,10,day),s).isNotEmpty())
        assertTrue(FastingPlan.reasons(Cal.fromHijri(1449,10,2),s).isEmpty())
    }
    @Test fun disablingStopsAllDatesAndCombiningTypesDoesNotDuplicateDays() {
        val start=Cal.fromHijri(1448,1,1)
        assertTrue(FastingPlan.upcoming(start,all.copy(enabled=false)).isEmpty())
        val dates=FastingPlan.upcoming(start,all,30)
        assertEquals(dates.size,dates.map {it.date}.distinct().size)
        assertTrue(dates.zipWithNext().all {it.first.date<it.second.date})
    }
    @Test fun weekdayChoicesMatchCivilWeekdaysOutsideForbiddenDays() {
        val s=all.copy(types=setOf(FastingType.MONDAY,FastingType.THURSDAY))
        val dates=FastingPlan.upcoming(Cal.fromHijri(1448,4,1),s,10)
        assertEquals(10,dates.size)
        assertTrue(dates.all {it.date.dayOfWeek in setOf(DayOfWeek.MONDAY,DayOfWeek.THURSDAY)})
    }
    @Test fun shabanOptionIsLimitedToTheFirstHalf() {
        val s=all.copy(types=setOf(FastingType.SHABAN))
        assertTrue(FastingPlan.reasons(Cal.fromHijri(1448,8,15),s).isNotEmpty())
        assertTrue(FastingPlan.reasons(Cal.fromHijri(1448,8,16),s).isEmpty())
    }
    @Test fun reminderTimeHandlesMonthBoundaryAndSameDay() {
        val date=LocalDate.of(2027,1,1);val zone=ZoneId.of("Asia/Riyadh")
        val s=all.copy(minute=1215)
        assertEquals(LocalDate.of(2026,12,31),FastingPlan.reminder(date,s,zone).atZone(zone).toLocalDate())
        assertEquals(LocalTime.of(20,15),FastingPlan.reminder(date,s,zone).atZone(zone).toLocalTime())
        assertEquals(date,FastingPlan.reminder(date,s.copy(dayBefore=false),zone).atZone(zone).toLocalDate())
    }
    @Test fun allPreferencesSurviveReloadAndAreIndependentOfSalarySettings() {
        val context=RuntimeEnvironment.getApplication()
        val value=all.copy(minute=240,notifications=false,popup=true,soundMode=SalaryTaskSound.VIBRATE,
            pilgrim=true,shawwalYear=1448,shawwalDays=setOf(2,4,6,8,10,12))
        assertTrue(FastingStore.save(context,value))
        val saved=FastingStore.load(context)
        assertEquals(value.copy(revision=saved.revision),saved)
        assertTrue(FastingStore.save(context,saved.copy(enabled=false)))
        assertFalse(FastingStore.load(context).enabled)
    }
    @Test fun unsupportedDatesNeverCrashFastingSearch() {
        assertTrue(FastingPlan.reasons(LocalDate.MAX,all).isEmpty())
        assertTrue(FastingPlan.reasons(LocalDate.MIN,all).isEmpty())
        assertTrue(FastingPlan.upcoming(LocalDate.MAX,all).isEmpty())
        assertTrue(FastingPlan.upcoming(Cal.maxDate,all,10).all {it.date<=Cal.maxDate})
        assertTrue(FastingPlan.upcoming(LocalDate.MIN,all).all {it.date>=Cal.minDate})
    }
    @Test fun malformedPreferenceTypesUseSafeDefaultsWithoutLosingOtherChoices() {
        val context=RuntimeEnvironment.getApplication()
        FastingStore.prefs(context).edit().clear().putString("enabled","true")
            .putString("minute","broken").putInt("sound",42).putInt("types",1)
            .putInt("shawwalYear",Int.MAX_VALUE).putBoolean("pilgrim",true).commit()
        val saved=FastingStore.load(context)
        assertFalse(saved.enabled)
        assertEquals(1200,saved.minute)
        assertEquals(0,saved.shawwalYear)
        assertTrue(saved.pilgrim)
        assertEquals(FastingSettings().types,saved.types)
    }
    @Test fun invalidShawwalYearDoesNotOverwriteSavedSettings() {
        val context=RuntimeEnvironment.getApplication()
        assertTrue(FastingStore.save(context,all.copy(minute=720)))
        assertFalse(FastingStore.save(context,all.copy(shawwalYear=Int.MAX_VALUE)))
        assertEquals(720,FastingStore.load(context).minute)
    }

}
