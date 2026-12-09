package app.hijry.plus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hijry.plus.core.ArabicText
import app.hijry.plus.core.OccasionDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

/** A small rounded label such as «بعد ٥ أيام». */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            textAlign = TextAlign.Center,
        )
    }
}

/** Both dates of a day, Hijri first. */
@Composable
fun DualDate(date: LocalDate) {
    val env = LocalEnv.current
    Text(ArabicText.weekday(date.dayOfWeek) + " " + ArabicText.hijri(env.calendar.toHijri(date), env.arabicDigits), style = MaterialTheme.typography.bodyLarge)
    Text(ArabicText.gregorian(date, env.arabicDigits), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

fun occasionCountdown(item: OccasionDate, today: LocalDate, arabicDigits: Boolean): String =
    if (item.covers(today) && item.occasion.days > 1) "جارٍ الآن"
    else ArabicText.countdown(ChronoUnit.DAYS.between(today, item.start), arabicDigits)

@Composable
fun OccasionRow(item: OccasionDate, showAbout: Boolean = false) {
    val env = LocalEnv.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(item.occasion.name, style = MaterialTheme.typography.titleMedium)
            Text(
                ArabicText.hijri(env.calendar.toHijri(item.start), env.arabicDigits) + " · " + ArabicText.gregorian(item.start, env.arabicDigits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showAbout) Text(item.occasion.about, style = MaterialTheme.typography.bodySmall)
        }
        Pill(occasionCountdown(item, env.today, env.arabicDigits))
    }
}

