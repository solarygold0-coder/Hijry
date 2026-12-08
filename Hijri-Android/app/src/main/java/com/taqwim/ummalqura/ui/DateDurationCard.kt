package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.taqwim.ummalqura.Cal
import com.taqwim.ummalqura.CalMode
import com.taqwim.ummalqura.tr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.temporal.ChronoUnit

@Composable
fun DateDurationCard(start: LocalDate, end: LocalDate) {
    val title = if (start > end) {
        tr("الوقت المتبقي حتى التاريخ المحدد", "Time until the selected date")
    } else {
        tr("العمر", "Age")
    }
    DurationPanel(title) {
        if (start == end) {
            Text(tr(
                "حدّد تاريخ ميلادك من التقويم أعلاه",
                "Select your date of birth in the calendar above",
            ))
        } else {
            DurationValues(start, end)
        }
    }
}

private val ComparisonCardDateFormat = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT)

@Composable
fun DateComparisonCard(today: LocalDate, arabicDigits: Boolean,
    modifier: Modifier = Modifier, stacked: Boolean = false) {
    var startEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var endEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var editingEnd by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val start = LocalDate.ofEpochDay(startEpoch)
    val end = LocalDate.ofEpochDay(endEpoch)
    val fromLabel = tr("من", "From")
    val toLabel = tr("إلى", "To")
    val days = kotlin.math.abs(ChronoUnit.DAYS.between(start, end))
    val total = tr("إجمالي الأيام: $days", "Total days: $days").localized()
    DurationPanel(tr("الفرق بين تاريخين", "Between two dates"), total, modifier, stacked) {
        val dateButton: @Composable (Boolean, Modifier) -> Unit = { isEnd, buttonModifier ->
            val label = if (isEnd) toLabel else fromLabel
            val date = if (isEnd) end else start
            val dateLabel = if (stacked) date.format(ComparisonCardDateFormat) else date.toString()
            OutlinedButton(
                onClick = { editingEnd = isEnd }, modifier = buttonModifier,
                shape = if (stacked) androidx.compose.foundation.shape.RoundedCornerShape(9.dp) else CutCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
            ) {
                Text("$label ${dateLabel.localized()}", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (stacked) {
            Column {
                dateButton(false, Modifier.fillMaxWidth())
                dateButton(true, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dateButton(false, Modifier.weight(1f))
                dateButton(true, Modifier.weight(1f))
            }
        }
        DurationValues(start, end, stacked)
    }
    editingEnd?.let { isEnd ->
        ComparisonDatePicker(
            date = if (isEnd) end else start,
            today = today,
            title = if (isEnd) tr("تاريخ النهاية", "End date") else tr("تاريخ البداية", "Start date"),
            arabicDigits = arabicDigits,
            onDismiss = { editingEnd = null },
            onConfirm = { date ->
                if (isEnd) endEpoch = date.toEpochDay() else startEpoch = date.toEpochDay()
                editingEnd = null
            },
        )
    }
}

@Composable
internal fun ComparisonDatePicker(
    date: LocalDate,
    today: LocalDate,
    title: String,
    arabicDigits: Boolean,
    initialMode: CalMode = CalMode.GREGORIAN,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    var selectedEpoch by rememberSaveable { mutableLongStateOf(date.toEpochDay()) }
    var hijri by rememberSaveable { mutableStateOf(initialMode == CalMode.HIJRI) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title) },
        text = {
            Column(
                Modifier.fillMaxWidth().visibleVerticalScroll(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = hijri, onClick = { hijri = true },
                        label = { Text(tr("هجري", "Hijri")) })
                    FilterChip(selected = !hijri, onClick = { hijri = false },
                        label = { Text(tr("ميلادي", "Gregorian")) })
                }
                CalendarSpinner(
                    date = LocalDate.ofEpochDay(selectedEpoch),
                    mode = if (hijri) CalMode.HIJRI else CalMode.GREGORIAN,
                    arabicDigits = arabicDigits,
                    modifier = Modifier.fillMaxWidth(),
                    onDateChange = { selectedEpoch = it.toEpochDay() },
                )
                TextButton(onClick = { selectedEpoch = today.toEpochDay() }) {
                    Text(tr("تاريخ اليوم", "Today"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalDate.ofEpochDay(selectedEpoch)) }) {
                Text(tr("تم", "Done"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel")) } },
    )
}

@Composable
private fun DurationPanel(title: String, summary: String? = null, modifier: Modifier = Modifier,
    stacked: Boolean = false, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val reference = LocalDesign.current == com.taqwim.ummalqura.DesignTheme.LAVENDER
    DesignCard(
        modifier.fillMaxWidth(),
        shape = designShape(16.dp),
        border = if (reference) null else BorderStroke(1.5.dp, cs.primary),
        colors = CardDefaults.cardColors(containerColor = if (reference) cs.surface else cs.primaryContainer.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (reference) 8.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (stacked) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (summary != null) Text(summary, style = MaterialTheme.typography.labelMedium)
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (summary != null) {
                        Text(summary, modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun DurationValues(start: LocalDate, end: LocalDate, compact: Boolean = false) {
    val (hijri, gregorian) = remember(start, end) {
        Cal.duration(start, end, CalMode.HIJRI) to Cal.duration(start, end, CalMode.GREGORIAN)
    }
    Text(tr("بالهجري: ${hijri.years} سنة، ${hijri.months} شهر، ${hijri.days} يوم",
        "Hijri: ${hijri.years} yr, ${hijri.months} mo, ${hijri.days} d").localized(),
        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    Text(tr("بالميلادي: ${gregorian.years} سنة، ${gregorian.months} شهر، ${gregorian.days} يوم",
        "Gregorian: ${gregorian.years} yr, ${gregorian.months} mo, ${gregorian.days} d").localized(),
        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium)
}
