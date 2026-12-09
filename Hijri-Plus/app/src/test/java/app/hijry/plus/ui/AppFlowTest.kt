package app.hijry.plus.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.hijry.plus.HijriPlusApp
import app.hijry.plus.MainActivity
import app.hijry.plus.core.ArabicText
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], qualifiers = "w400dp-h860dp")
class AppFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = RuntimeEnvironment.getApplication() as HijriPlusApp

    @Before fun arabicDigits() {
        compose.runOnUiThread { app.settings.arabicDigits = true }
    }

    @Test fun todayCardShowsTheHijriMonth() {
        val h = app.calendar.toHijri(LocalDate.now())
        compose.onNodeWithTag("today-card").assertIsDisplayed()
        compose.onNode(hasText(ArabicText.digits("${ArabicText.hijriMonths[h.month - 1]} ${h.year} هـ", true))).assertExists()
        compose.onNodeWithText("المناسبات القادمة").assertExists()
    }

    @Test fun calendarSwitchesBetweenHijriAndGregorian() {
        val today = LocalDate.now()
        val h = app.calendar.toHijri(today)
        compose.onNodeWithTag("tab-CALENDAR").performClick()
        compose.onNodeWithTag("month-title").assert(hasText(ArabicText.digits("${ArabicText.hijriMonths[h.month - 1]} ${h.year} هـ", true)))
        compose.onNodeWithTag("day-$today").assertExists()
        compose.onNodeWithTag("mode-gregorian").performClick()
        compose.onNodeWithTag("month-title").assert(hasText(ArabicText.digits("${ArabicText.gregorianMonths[today.monthValue - 1]} ${today.year} م", true)))
        compose.onNodeWithTag("day-details").assertExists()
    }

    @Test fun converterTurnsHijriIntoGregorian() {
        compose.onNodeWithTag("tab-CONVERT").performClick()
        compose.onNodeWithTag("convert-hijri").performClick()
        compose.onNodeWithTag("convert-day").performTextReplacement("1")
        compose.onNodeWithTag("convert-year").performTextReplacement("١٤٤٧")
        compose.onNodeWithTag("convert-month").performClick()
        compose.onNodeWithText("٩. رمضان").performClick()
        compose.onNodeWithText("الأربعاء ١ رمضان ١٤٤٧ هـ").assertExists()
        compose.onNodeWithText("١٨ فبراير ٢٠٢٦ م").assertExists()

        compose.onNodeWithTag("convert-month").performClick()
        compose.onNodeWithText("١٠. شوال").performClick()
        compose.onNodeWithTag("convert-day").performTextReplacement("30")
        compose.onNodeWithTag("convert-error").assertExists()
    }

    @Test fun westernDigitsSettingApplies() {
        compose.onNodeWithTag("settings").performClick()
        compose.onNodeWithTag("arabic-digits").performClick()
        compose.onNodeWithText("تم").performClick()
        val h = app.calendar.toHijri(LocalDate.now())
        compose.onNode(hasText("${ArabicText.hijriMonths[h.month - 1]} ${h.year} هـ")).assertExists()
        assertTrue(!app.settings.arabicDigits)
    }

    @Test fun occasionsListFilters() {
        compose.onNodeWithTag("tab-OCCASIONS").performClick()
        compose.onNodeWithText("وطنية").performClick()
        assertTrue(compose.onAllNodesWithText("اليوم الوطني السعودي").fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithText("عيد الفطر").fetchSemanticsNodes().isEmpty())
    }
}
