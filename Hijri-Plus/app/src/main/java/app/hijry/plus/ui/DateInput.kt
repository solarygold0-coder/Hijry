package app.hijry.plus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.hijry.plus.core.ArabicText
import app.hijry.plus.core.HijriDate
import app.hijry.plus.core.UmmAlQura
import java.time.DateTimeException
import java.time.LocalDate

/** Day, month and year typed by the user in either calendar. */
class DateInputState(initial: LocalDate, private val calendar: UmmAlQura) {
    var hijri by mutableStateOf(true)
        private set
    var day by mutableStateOf("")
    var month by mutableIntStateOf(1)
    var year by mutableStateOf("")

    init { show(initial) }

    fun show(date: LocalDate) {
        if (hijri) {
            val h = calendar.toHijri(date)
            day = h.day.toString(); month = h.month; year = h.year.toString()
        } else {
            day = date.dayOfMonth.toString(); month = date.monthValue; year = date.year.toString()
        }
    }

    /** Switch calendar, keeping the same day when the typed date is valid. */
    fun useHijri(value: Boolean) {
        if (value == hijri) return
        val current = result().getOrNull()
        hijri = value
        if (current != null) show(current)
    }

    fun result(): Result<LocalDate> {
        val d = latinDigits(day).toIntOrNull() ?: return Result.failure(IllegalArgumentException("اكتب رقم اليوم"))
        val y = latinDigits(year).toIntOrNull() ?: return Result.failure(IllegalArgumentException("اكتب السنة"))
        return if (hijri) {
            if (y !in UmmAlQura.FIRST_YEAR..UmmAlQura.LAST_YEAR) {
                Result.failure(IllegalArgumentException("السنة الهجرية من ${UmmAlQura.FIRST_YEAR} إلى ${UmmAlQura.LAST_YEAR}"))
            } else {
                val h = HijriDate(y, month, d)
                if (calendar.isValid(h)) Result.success(calendar.toGregorian(h))
                else Result.failure(IllegalArgumentException("${ArabicText.hijriMonths[month - 1]} $y عدد أيامه أقل من $d"))
            }
        } else {
            try {
                val date = LocalDate.of(y, month, d)
                if (date in calendar) Result.success(date)
                else Result.failure(IllegalArgumentException("السنة الميلادية من ${calendar.firstDay.year + 1} إلى ${calendar.lastDay.year - 1}"))
            } catch (e: DateTimeException) {
                Result.failure(IllegalArgumentException("هذا اليوم غير موجود في ${ArabicText.gregorianMonths[month - 1]}"))
            }
        }
    }

    companion object {
        /** Accept Arabic-Indic and Persian digits as typed on Arabic keyboards. */
        fun latinDigits(text: String): String = buildString {
            for (c in text.trim()) append(
                when (c) {
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    else -> c
                },
            )
        }
    }
}

@Composable
fun rememberDateInput(initial: LocalDate): DateInputState {
    val calendar = LocalEnv.current.calendar
    return remember { DateInputState(initial, calendar) }
}

@Composable
fun DateInput(state: DateInputState, tag: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = state.hijri, onClick = { state.useHijri(true) }, label = { Text("هجري") }, modifier = Modifier.testTag("$tag-hijri"))
            FilterChip(selected = !state.hijri, onClick = { state.useHijri(false) }, label = { Text("ميلادي") }, modifier = Modifier.testTag("$tag-gregorian"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.day, onValueChange = { state.day = it.take(2) },
                label = { Text("اليوم") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.8f).testTag("$tag-day"),
            )
            MonthPicker(state, Modifier.weight(1.6f), tag)
            OutlinedTextField(
                value = state.year, onValueChange = { state.year = it.take(4) },
                label = { Text("السنة") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1.1f).testTag("$tag-year"),
            )
        }
    }
}

@Composable
private fun MonthPicker(state: DateInputState, modifier: Modifier, tag: String) {
    var open by remember { mutableStateOf(false) }
    val names = if (state.hijri) ArabicText.hijriMonths else ArabicText.gregorianMonths
    val ar = LocalEnv.current.arabicDigits
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.testTag("$tag-month")) {
            Text(names[state.month - 1], maxLines = 1, style = MaterialTheme.typography.bodyMedium)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            names.forEachIndexed { i, name ->
                DropdownMenuItem(
                    text = { Text(ArabicText.digits("${i + 1}. $name", ar)) },
                    onClick = { state.month = i + 1; open = false },
                )
            }
        }
    }
}
