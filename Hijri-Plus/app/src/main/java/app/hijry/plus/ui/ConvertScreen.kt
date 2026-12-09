package app.hijry.plus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.hijry.plus.core.ArabicText
import app.hijry.plus.core.Durations
import java.time.temporal.ChronoUnit

@Composable
fun ConvertScreen(modifier: Modifier) {
    val env = LocalEnv.current
    val ar = env.arabicDigits
    val convert = rememberDateInput(env.today)
    val from = rememberDateInput(env.today)
    val to = rememberDateInput(env.today)

    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard("تحويل تاريخ") {
                DateInput(convert, "convert")
                HorizontalDivider()
                convert.result().fold(
                    onSuccess = { date ->
                        Row(Modifier.testTag("convert-result")) { Column(Modifier.weight(1f)) { DualDate(date) } }
                        Text(ArabicText.countdown(ChronoUnit.DAYS.between(env.today, date), ar), color = MaterialTheme.colorScheme.tertiary)
                    },
                    onFailure = { Text(it.message ?: "", color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("convert-error")) },
                )
                TextButton(onClick = { convert.show(env.today) }) { Text("تاريخ اليوم") }
            }
        }
        item {
            SectionCard("حساب المدة بين تاريخين") {
                Text("من", style = MaterialTheme.typography.labelLarge)
                DateInput(from, "from")
                Text("إلى", style = MaterialTheme.typography.labelLarge)
                DateInput(to, "to")
                HorizontalDivider()
                val a = from.result()
                val b = to.result()
                val error = a.exceptionOrNull() ?: b.exceptionOrNull()
                if (error != null) {
                    Text(error.message ?: "", color = MaterialTheme.colorScheme.error)
                } else {
                    val d = Durations.between(env.calendar, a.getOrThrow(), b.getOrThrow())
                    Text(ArabicText.days(d.totalDays, ar), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("duration-days"))
                    if (d.totalDays >= 7) {
                        val rest = d.totalDays % 7
                        Text(ArabicText.weeks(d.totalDays / 7, ar) + if (rest > 0) " و" + ArabicText.days(rest, ar) else "")
                    }
                    Text("بالهجري: " + ArabicText.span(d.hijri, ar))
                    Text("بالميلادي: " + ArabicText.span(d.gregorian, ar))
                }
                TextButton(onClick = { from.show(env.today); to.show(env.today) }) { Text("مسح") }
            }
        }
    }
}
