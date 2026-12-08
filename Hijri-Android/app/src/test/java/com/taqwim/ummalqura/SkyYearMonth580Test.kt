package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h800dp")
@LooperMode(LooperMode.Mode.PAUSED)
class SkyYearMonth580Test {
    @get:Rule val compose=createEmptyComposeRule()
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ENGLISH)
    }
    @Test fun clampsDayAndRejectsUnsupportedMonths() {
        assertEquals(LocalDate.of(2027,2,28),skyMonthSelection(CalMode.GREGORIAN,MonthKey(2027,2),LocalDate.of(2027,1,31)))
        assertNull(skyMonthSelection(CalMode.HIJRI,MonthKey(1299,12),Cal.minDate))
        assertNull(skyMonthSelection(CalMode.HIJRI,MonthKey(1601,1),Cal.maxDate))
        assertTrue(skyYearCompanion(CalMode.HIJRI,1448).contains("2026–2027"))
    }
    @Test fun monthChoiceIsDraftUntilConfirmation() {
        val a=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val original=LocalDate.of(2026,12,2)
        var committed:LocalDate?=null
        try {
            a.get().setContent {TaqwimTheme {SkyYearMonthPicker(original,original,CalMode.GREGORIAN,{}, {committed=it})}}
            compose.onNodeWithTag("sky-month-2").performClick()
            assertNull(committed)
            compose.onNodeWithTag("sky-picker-confirm").performClick()
            assertEquals(LocalDate.of(2026,2,2),committed)
        } finally {a.pause().stop().destroy()}
    }
    @Test fun cancelDoesNotCommit() {
        val a=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        var committed=false;var dismissed=false
        try {
            a.get().setContent {TaqwimTheme {SkyYearMonthPicker(LocalDate.of(2026,12,2),LocalDate.of(2026,12,2),CalMode.HIJRI,{dismissed=true},{committed=true})}}
            compose.onNodeWithTag("sky-month-2").performClick()
            compose.onNodeWithText("Back").performClick()
            assertTrue(dismissed);assertFalse(committed)
        } finally {a.pause().stop().destroy()}
    }
}
