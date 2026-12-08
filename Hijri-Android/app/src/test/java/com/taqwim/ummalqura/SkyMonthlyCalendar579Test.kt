package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w320dp-h800dp")
@LooperMode(LooperMode.Mode.PAUSED)
class SkyMonthlyCalendar579Test {
    @get:Rule val compose=createEmptyComposeRule()
    private val today=LocalDate.of(2026,12,2)
    @Test fun gridShowsBothDatesAndNamesWithMonthNumbersAndSelectionUpdatesTogether() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ARABIC)
        val a=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val date=mutableStateOf(today)
            a.get().setContent {TaqwimTheme(design=DesignTheme.SKY) {Column(Modifier.width(296.dp).visibleVerticalScroll()) {
                SkyMonthlyCalendar(date.value,today,{date.value=it},{})
            }}}
            compose.onNodeWithTag("sky-month-grid").assertExists()
            compose.onNodeWithTag("sky-date-HIJRI").assertDoesNotExist()
            compose.onNodeWithText(Cal.monthTitle(CalMode.HIJRI,Cal.monthKeyFor(CalMode.HIJRI,today))).assertExists()
            val nextDay=today.plusDays(1)
            compose.onNodeWithTag("sky-day-${nextDay.toEpochDay()}").performClick()
            assertEquals(nextDay,date.value)
            compose.onNodeWithTag("sky-day-${nextDay.toEpochDay()}").assertIsSelected()
            compose.onNodeWithTag("sky-selected-HIJRI").assertTextEquals(Cal.hijriLabel(nextDay))
            compose.onNodeWithTag("sky-selected-GREGORIAN").assertTextEquals(Cal.gregLabel(nextDay))
        } finally {a.pause().stop().destroy()}
    }
    @Test fun switchingModesAndNavigatingMonthsRetainsOneCanonicalDateAndTodayResets() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ENGLISH)
        val a=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val date=mutableStateOf(today)
            a.get().setContent {TaqwimTheme {Column(Modifier.width(296.dp).visibleVerticalScroll()) {
                SkyMonthlyCalendar(date.value,today,{date.value=it},{})
            }}}
            compose.onNodeWithTag("sky-mode-GREGORIAN").performClick()
            assertEquals(today,date.value)
            compose.onNodeWithContentDescription("Next month").performClick()
            assertEquals(LocalDate.of(2027,1,2),date.value)
            compose.onNodeWithText(Cal.monthTitle(CalMode.GREGORIAN,MonthKey(2027,1))).assertExists()
            compose.onNodeWithContentDescription("Previous month").performClick()
            assertEquals(today,date.value)
            compose.onNodeWithContentDescription("Next month").performClick()
            compose.onNodeWithTag("sky-today").performClick()
            assertEquals(today,date.value)
        } finally {a.pause().stop().destroy()}
    }
    @Test fun navigationClampsShortMonthsAndNeverLeavesSupportedRange() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"))
        assertEquals(LocalDate.of(2027,2,28),skyAdjacentDate(CalMode.GREGORIAN,LocalDate.of(2027,1,31),1))
        assertNull(skyAdjacentDate(CalMode.HIJRI,Cal.minDate,-1))
        assertNull(skyAdjacentDate(CalMode.HIJRI,Cal.maxDate,1))
        val date=Cal.fromHijri(1448,1,Cal.hijriMonthLength(1448,1))
        val target=skyAdjacentDate(CalMode.HIJRI,date,1)!!
        assertEquals(2,Cal.hijri(target).month)
        assertEquals(minOf(Cal.hijri(date).day,Cal.hijriMonthLength(1448,2)),Cal.hijri(target).day)
    }
}
