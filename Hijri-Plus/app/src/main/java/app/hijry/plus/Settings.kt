package app.hijry.plus

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek

enum class ThemeMode(val label: String) { SYSTEM("حسب الجهاز"), LIGHT("فاتح"), DARK("داكن") }

enum class WeekStart(val day: DayOfWeek, val label: String) {
    SUNDAY(DayOfWeek.SUNDAY, "الأحد"),
    SATURDAY(DayOfWeek.SATURDAY, "السبت"),
    MONDAY(DayOfWeek.MONDAY, "الاثنين"),
}

/** User choices, kept in SharedPreferences and exposed as Compose state. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val themeState = mutableStateOf(enumOr(prefs.getString(THEME, null), ThemeMode.SYSTEM))
    var theme: ThemeMode
        get() = themeState.value
        set(value) { themeState.value = value; prefs.edit().putString(THEME, value.name).apply() }

    private val weekStartState = mutableStateOf(enumOr(prefs.getString(WEEK_START, null), WeekStart.SUNDAY))
    var weekStart: WeekStart
        get() = weekStartState.value
        set(value) { weekStartState.value = value; prefs.edit().putString(WEEK_START, value.name).apply() }

    private val digitsState = mutableStateOf(prefs.getBoolean(ARABIC_DIGITS, true))
    var arabicDigits: Boolean
        get() = digitsState.value
        set(value) { digitsState.value = value; prefs.edit().putBoolean(ARABIC_DIGITS, value).apply() }

    private val dynamicState = mutableStateOf(prefs.getBoolean(DYNAMIC_COLOR, false))
    var dynamicColor: Boolean
        get() = dynamicState.value
        set(value) { dynamicState.value = value; prefs.edit().putBoolean(DYNAMIC_COLOR, value).apply() }

    companion object {
        const val THEME = "theme"
        const val WEEK_START = "week_start"
        const val ARABIC_DIGITS = "arabic_digits"
        const val DYNAMIC_COLOR = "dynamic_color"

        private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
            enumValues<E>().firstOrNull { it.name == name } ?: fallback
    }
}
