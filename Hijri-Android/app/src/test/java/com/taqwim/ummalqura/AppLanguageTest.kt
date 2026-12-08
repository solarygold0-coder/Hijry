package com.taqwim.ummalqura

import com.taqwim.ummalqura.appointments.AppointmentClock
import com.taqwim.ummalqura.appointments.Repeat
import com.taqwim.ummalqura.weather.WeatherPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 31, 36])
class AppLanguageTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @After fun restoreDefault() {
        context.createDeviceProtectedStorageContext().getSharedPreferences("app_language", 0)
            .edit().clear().commit()
        AppLanguage.initialize(context)
    }

    @Test fun languagePersistsAndDoesNotChangeCalendarOrSavedEventIds() {
        restoreDefault()
        assertEquals("ar", AppLanguage.locale.language)
        val table = java.io.File("src/main/assets/ummalqura.bin").inputStream()
        Cal.initialize(table)
        val date = LocalDate.of(2026, 9, 23)
        val hijri = Cal.hijri(date)
        val eventId = "اليوم الوطني السعودي"
        val original = Cal.upcoming(date, 1).first { it.id == eventId }
        assertEquals(eventId, original.name)

        assertTrue(AppLanguage.select(context, AppLanguage.ENGLISH))
        AppLanguage.initialize(context)
        val nativeConfig = AppLanguage.localizedContext(context).resources.configuration
        assertEquals("en", nativeConfig.locales[0].language)
        assertEquals(android.view.View.LAYOUT_DIRECTION_LTR, nativeConfig.layoutDirection)
        assertEquals("Wednesday", Cal.weekdayName(date))
        assertEquals("September (9)", Cal.monthName(CalMode.GREGORIAN, 9))
        assertEquals(hijri, Cal.hijri(date))
        assertEquals("Saudi National Day", OccasionChoices.catalog()[original.id])
        assertEquals(original.copy(name = "Saudi National Day"), Cal.upcoming(date, 1).first { it.id == eventId })
        assertEquals("08:15 PM", AppointmentClock.label(20 * 60 + 15))
        assertEquals("Daily", Repeat.DAILY.label)
        assertEquals("Rain", WeatherPolicy.description(61))

        assertTrue(AppLanguage.select(context, AppLanguage.ARABIC))
        AppLanguage.initialize(context)
        assertEquals(android.view.View.LAYOUT_DIRECTION_RTL,
            AppLanguage.localizedContext(context).resources.configuration.layoutDirection)
        assertEquals("الأربعاء", Cal.weekdayName(date))
        assertEquals("يوميًا", Repeat.DAILY.label)
    }
}
