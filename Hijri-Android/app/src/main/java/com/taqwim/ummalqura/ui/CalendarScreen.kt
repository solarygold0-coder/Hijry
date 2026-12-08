package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.res.painterResource
import com.taqwim.ummalqura.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.Cal
import com.taqwim.ummalqura.DesignTheme
import com.taqwim.ummalqura.CalMode
import com.taqwim.ummalqura.OccasionPreferences
import com.taqwim.ummalqura.domain
import com.taqwim.ummalqura.appointments.AppointmentClock
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import com.taqwim.ummalqura.appointments.AppointmentStore
import com.taqwim.ummalqura.appointments.AppointmentTimes
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun CalendarScreen(modifier: Modifier = Modifier, today: LocalDate,
    arabicDigits: Boolean, todayReset: Int, active: Boolean = true,
    onOpenOccasions: (String?) -> Unit, onOpenAppointments: (String?) -> Unit) {
    // One canonical civil date drives both wheels; neither owns a second date.
    var selectedEpoch by rememberSaveable(todayReset) { mutableStateOf<Long?>(null) }
    val currentDay = today.coerceIn(Cal.minDate, Cal.maxDate)
    val selected = selectedEpoch?.let(LocalDate::ofEpochDay)?.coerceIn(Cal.minDate, Cal.maxDate) ?: currentDay
    val updateDate: (LocalDate) -> Unit = { selectedEpoch = it.takeUnless { date -> date == currentDay }?.toEpochDay() }
    var tools by rememberSaveable(todayReset) { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !tools, onClick = { tools = false }, label = { Text(tr("التقويم", "Calendar")) })
            FilterChip(selected = tools, onClick = { tools = true }, label = { Text(tr("العمر والمواعيد", "Age and upcoming")) })
        }
        androidx.compose.runtime.key(tools) {
            PagedColumn(Modifier.weight(1f).fillMaxWidth()) {
                if (!tools) {
                    CalendarDesignControls(LocalDesign.current, selected, currentDay, arabicDigits, updateDate)
                } else {
                    DateDurationCard(start = selected, end = currentDay)
                    val design = LocalDesign.current
                    if (design == DesignTheme.LAVENDER || design == DesignTheme.ROSE) {
                        ClosestCalendarCards(today, active, onOpenOccasions, onOpenAppointments) { cardModifier ->
                            DateComparisonCard(currentDay, arabicDigits, cardModifier, stacked = true)
                        }
                    } else {
                        ClosestCalendarCards(today, active, onOpenOccasions, onOpenAppointments)
                        DateComparisonCard(currentDay, arabicDigits)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosestCalendarCards(
    today: LocalDate, active: Boolean, onOpenOccasions: (String?) -> Unit, onOpenAppointments: (String?) -> Unit,
    comparison: (@Composable (Modifier) -> Unit)? = null,
) {
    val context = LocalContext.current
    var school by remember(context) { mutableStateOf(OccasionPreferences.schoolCalendar(context)) }
    var bills by remember(context) { mutableStateOf(OccasionPreferences.billDays(context)) }
    var hidden by remember(context) { mutableStateOf(OccasionPreferences.hidden(context)) }
    androidx.compose.runtime.DisposableEffect(context) {
        val prefs = OccasionPreferences.prefs(context)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            school = OccasionPreferences.schoolCalendar(context)
            bills = OccasionPreferences.billDays(context)
            hidden = OccasionPreferences.hidden(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val occasion = remember(today, school, bills, hidden) {
        Cal.upcoming(today, 400, school, bills).filterNot { it.id in hidden }.minByOrNull { it.date }
    }
    var appointment by remember { mutableStateOf<Pair<com.taqwim.ummalqura.appointments.Appointment, Long>?>(null) }
    LaunchedEffect(today, active, context) {
        if (!active) return@LaunchedEffect
        val engine = AppointmentScheduler.calendar(context)
        while (true) {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            appointment = AppointmentStore.all(context).mapNotNull { item ->
                runCatching { AppointmentTimes.nextEvent(item, now, zone, engine) }.getOrNull()
                    ?.let { item to it }
            }.minByOrNull { it.second }
            delay(30_000)
        }
    }
    val nextDateTime = appointment?.let { (_, time) -> Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()) }
    val whenNext = nextDateTime?.let { date ->
        val timeLabel = AppointmentClock.label(date.hour * 60 + date.minute)
        if (date.toLocalDate() == today) tr("اليوم · $timeLabel", "Today · $timeLabel")
        else "${Cal.gregLabel(date.toLocalDate())} · $timeLabel"
    }
    val occasionTitle = tr("أقرب مناسبة", "Next occasion")
    val occasionName = occasion?.let { domain(it.name) } ?: tr("لا توجد مناسبة قادمة", "No upcoming occasion")
    val occasionDate = occasion?.let { Cal.gregLabel(it.date) }
    val occasionRemaining = occasion?.let { remainingDays(today, it.date) }
    val openOccasion = { onOpenOccasions(occasion?.let { occasionCardKey(it.id, it.date) }) }
    val appointmentTitle = tr("أقرب موعد", "Next appointment")
    val appointmentName = appointment?.first?.title ?: tr("لا يوجد موعد قادم", "No upcoming appointment")
    val appointmentRemaining = nextDateTime?.let { remainingDays(today, it.toLocalDate()) }
    val openAppointment = { onOpenAppointments(appointment?.first?.id) }
    if (comparison != null) {
        val colors = MaterialTheme.colorScheme
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DesignCard(Modifier.weight(1f).fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)) {
                ReferenceUpcoming(
                    Modifier.fillMaxWidth().fillMaxHeight().clickable(onClick = openOccasion),
                    occasionTitle, occasionName, occasionDate, occasionRemaining, R.drawable.ic_occasion_check,
                )
            }
            comparison(Modifier.weight(1f).fillMaxHeight())
        }
        DesignCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                ReferenceUpcoming(
                    Modifier.weight(1f).fillMaxHeight().clickable(onClick = openAppointment),
                    tr("مواعيدي", "My appointments"), appointmentName, whenNext, appointmentRemaining,
                )
                VerticalDivider(Modifier.padding(vertical = 10.dp), color = colors.outline.copy(alpha = 0.45f))
                ReferenceUpcoming(
                    Modifier.weight(1f).fillMaxHeight().clickable(onClick = openAppointment),
                    appointmentTitle, appointmentName, whenNext, appointmentRemaining,
                )
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ClosestCard(Modifier.weight(1f), occasionTitle, occasionName, occasionDate, occasionRemaining, openOccasion)
            ClosestCard(Modifier.weight(1f), appointmentTitle, appointmentName, whenNext, appointmentRemaining, openAppointment)
        }
    }
}

@Composable
private fun ReferenceUpcoming(
    modifier: Modifier, title: String, item: String, date: String?, remaining: String?, icon: Int? = null,
) {
    Column(modifier.padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            if (icon != null) {
                Box(Modifier.size(34.dp).background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.35f), CircleShape,
                ), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null,
                        modifier = Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Text(item, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        if (remaining != null) Text(remaining.localized(), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium)
        if (date != null) Text(date.localized(), style = MaterialTheme.typography.labelMedium)
    }
}

private fun remainingDays(today: LocalDate, target: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, target).coerceAtLeast(0)
    return when (days) {
        0L -> tr("المتبقي: 0 يوم · اليوم", "0 days left · Today")
        1L -> tr("المتبقي: يوم واحد", "1 day left")
        2L -> tr("المتبقي: يومان", "2 days left")
        in 3L..10L -> tr("المتبقي: $days أيام", "$days days left")
        else -> tr("المتبقي: $days يومًا", "$days days left")
    }
}

@Composable
private fun ClosestCard(modifier: Modifier, label: String, item: String, date: String?, remaining: String?, onOpen: () -> Unit) {
    OutlinedCard(onClick = onOpen, modifier = modifier, shape = CutCornerShape(9.dp)) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(item, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            if (remaining != null) Text(remaining.localized(), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
            if (date != null) Text(date.localized(), style = MaterialTheme.typography.labelSmall)
        }
    }
}
