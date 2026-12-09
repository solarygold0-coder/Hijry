package app.hijry.plus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.hijry.plus.core.ArabicText
import app.hijry.plus.core.DayNotes
import app.hijry.plus.core.HijriMonth
import app.hijry.plus.core.Occasions

@Composable
fun TodayScreen(modifier: Modifier, onShowOccasions: () -> Unit) {
    val env = LocalEnv.current
    val today = env.today
    val ar = env.arabicDigits
    val h = remember(today) { env.calendar.toHijri(today) }
    val monthLength = remember(h) { env.calendar.monthLength(HijriMonth(h.year, h.month)) }
    val todays = remember(today) { Occasions.on(env.calendar, today) }
    val upcoming = remember(today) { Occasions.upcoming(env.calendar, today, 5).filterNot { it in todays } }
    val notes = remember(today) { DayNotes.of(env.calendar, today) }

    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                val c = MaterialTheme.colorScheme
                Column(
                    Modifier
                        .background(Brush.linearGradient(listOf(c.primary, c.primary.copy(alpha = 0.82f), c.tertiary)))
                        .fillMaxWidth()
                        .padding(20.dp)
                        .testTag("today-card"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(ArabicText.weekday(today.dayOfWeek), style = MaterialTheme.typography.titleLarge, color = c.onPrimary)
                    Text(ArabicText.digits(h.day.toString(), ar), style = MaterialTheme.typography.displayLarge, color = c.onPrimary)
                    Text(
                        ArabicText.digits("${ArabicText.hijriMonths[h.month - 1]} ${h.year} هـ", ar),
                        style = MaterialTheme.typography.headlineMedium, color = c.onPrimary,
                    )
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = c.onPrimary.copy(alpha = 0.3f))
                    Text(ArabicText.gregorian(today, ar), style = MaterialTheme.typography.titleMedium, color = c.onPrimary)
                    LinearProgressIndicator(
                        progress = { h.day / monthLength.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        color = c.onPrimary,
                        trackColor = c.onPrimary.copy(alpha = 0.25f),
                    )
                    Text(
                        ArabicText.digits("اليوم ${h.day} من ${monthLength} · يتبقى ", ar) + ArabicText.days((monthLength - h.day).toLong(), ar),
                        style = MaterialTheme.typography.labelLarge, color = c.onPrimary, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        if (todays.isNotEmpty() || notes.isNotEmpty()) {
            item {
                SectionCard("في هذا اليوم") {
                    todays.forEach { Text(it.occasion.name + " — " + it.occasion.about, style = MaterialTheme.typography.bodyLarge) }
                    notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        item {
            SectionCard("المناسبات القادمة") {
                if (upcoming.isEmpty()) Text("لا مناسبات في السنة القادمة")
                upcoming.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider()
                    OccasionRow(item)
                }
                TextButton(onClick = onShowOccasions, modifier = Modifier.align(Alignment.End)) { Text("كل المناسبات") }
            }
        }
    }
}
