package app.hijry.plus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hijry.plus.core.ArabicText
import app.hijry.plus.core.DayNotes
import app.hijry.plus.core.HijriMonth
import app.hijry.plus.core.Occasions
import app.hijry.plus.core.UmmAlQura
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** One page of the month grid, in either calendar. */
data class MonthPage(val title: String, val first: LocalDate, val length: Int)

class MonthPages(private val calendar: UmmAlQura, val hijri: Boolean, private val arabicDigits: Boolean) {
    private val firstGregorian = YearMonth.from(calendar.firstDay).plusMonths(1)
    private val lastGregorian = YearMonth.from(calendar.lastDay).minusMonths(1)

    val count: Int = if (hijri) calendar.monthCount else (ChronoUnit.MONTHS.between(firstGregorian, lastGregorian) + 1).toInt()

    fun indexOf(date: LocalDate): Int = if (hijri) {
        val h = calendar.toHijri(date)
        HijriMonth(h.year, h.month).index
    } else {
        ChronoUnit.MONTHS.between(firstGregorian, YearMonth.from(date)).toInt().coerceIn(0, count - 1)
    }

    fun page(index: Int): MonthPage = if (hijri) {
        val m = HijriMonth.fromIndex(index)
        MonthPage(ArabicText.digits("${ArabicText.hijriMonths[m.month - 1]} ${m.year} هـ", arabicDigits), calendar.monthStart(m), calendar.monthLength(m))
    } else {
        val ym = firstGregorian.plusMonths(index.toLong())
        MonthPage(ArabicText.digits("${ArabicText.gregorianMonths[ym.monthValue - 1]} ${ym.year} م", arabicDigits), ym.atDay(1), ym.lengthOfMonth())
    }

    /** The other calendar's months that this page spans, e.g. «فبراير – مارس ٢٠٢٦ م». */
    fun subtitle(page: MonthPage): String {
        val last = page.first.plusDays(page.length - 1L)
        val text = if (hijri) {
            val a = page.first
            if (a.month == last.month) "${ArabicText.gregorianMonths[a.monthValue - 1]} ${a.year} م"
            else if (a.year == last.year) "${ArabicText.gregorianMonths[a.monthValue - 1]} – ${ArabicText.gregorianMonths[last.monthValue - 1]} ${a.year} م"
            else "${ArabicText.gregorianMonths[a.monthValue - 1]} ${a.year} – ${ArabicText.gregorianMonths[last.monthValue - 1]} ${last.year} م"
        } else {
            val a = calendar.toHijri(page.first)
            val b = calendar.toHijri(last)
            if (a.month == b.month) "${ArabicText.hijriMonths[a.month - 1]} ${a.year} هـ"
            else if (a.year == b.year) "${ArabicText.hijriMonths[a.month - 1]} – ${ArabicText.hijriMonths[b.month - 1]} ${a.year} هـ"
            else "${ArabicText.hijriMonths[a.month - 1]} ${a.year} – ${ArabicText.hijriMonths[b.month - 1]} ${b.year} هـ"
        }
        return ArabicText.digits(text, arabicDigits)
    }
}

@Composable
fun CalendarScreen(modifier: Modifier) {
    val env = LocalEnv.current
    var hijri by rememberSaveable { mutableStateOf(true) }
    var selectedDay by rememberSaveable { mutableLongStateOf(env.today.toEpochDay()) }
    var jumps by rememberSaveable { mutableIntStateOf(0) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val pages = remember(hijri, env.arabicDigits) { MonthPages(env.calendar, hijri, env.arabicDigits) }

    LazyColumn(modifier, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = hijri, onClick = { hijri = true }, label = { Text("هجري") }, modifier = Modifier.testTag("mode-hijri"))
                FilterChip(selected = !hijri, onClick = { hijri = false }, label = { Text("ميلادي") }, modifier = Modifier.testTag("mode-gregorian"))
                Spacer(Modifier.weight(1f))
                AssistChip(onClick = { selectedDay = env.today.toEpochDay(); jumps++ }, label = { Text("اليوم") }, modifier = Modifier.testTag("go-today"))
            }
        }
        item {
            // A fresh pager per calendar and per jump to today, opened on the selected day's month.
            key(hijri, jumps) {
                MonthPager(pages, selected, onSelect = { selectedDay = it.toEpochDay() })
            }
        }
        item { DayDetails(selected) }
    }
}

@Composable
private fun MonthPager(pages: MonthPages, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val state = rememberPagerState(initialPage = pages.indexOf(selected)) { pages.count }
    val scope = rememberCoroutineScope()
    val current = pages.page(state.currentPage)
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { scope.launch { state.animateScrollToPage(state.currentPage - 1) } }, enabled = state.currentPage > 0) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "الشهر السابق")
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(current.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("month-title"))
                Text(pages.subtitle(current), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { scope.launch { state.animateScrollToPage(state.currentPage + 1) } }, enabled = state.currentPage < pages.count - 1) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "الشهر التالي")
            }
        }
        HorizontalPager(state = state, modifier = Modifier.testTag("month-pager"), beyondViewportPageCount = 1) { index ->
            MonthGrid(pages, pages.page(index), selected, onSelect)
        }
    }
}

@Composable
private fun MonthGrid(pages: MonthPages, page: MonthPage, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val env = LocalEnv.current
    val start = env.settings.weekStart.day
    val lead = Math.floorMod(page.first.dayOfWeek.value - start.value, 7)
    val occasions = remember(page) {
        Occasions.between(env.calendar, page.first, page.first.plusDays(page.length - 1L))
    }
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 4.dp)) {
        Row {
            for (i in 0 until 7) {
                Text(
                    ArabicText.weekdayShort(start.plus(i.toLong())),
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceVariant,
                )
            }
        }
        for (row in 0 until 6) {
            Row {
                for (col in 0 until 7) {
                    val n = row * 7 + col - lead
                    Box(Modifier.weight(1f).aspectRatio(0.92f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (n in 0 until page.length) {
                            val date = page.first.plusDays(n.toLong())
                            val isToday = date == env.today
                            val isSelected = date == selected
                            val hasOccasion = occasions.any { it.covers(date) }
                            val other = if (pages.hijri) date.dayOfMonth else env.calendar.toHijri(date).day
                            val label = ArabicText.weekday(date.dayOfWeek) + " " + ArabicText.hijri(env.calendar.toHijri(date), env.arabicDigits) +
                                " · " + ArabicText.gregorian(date, env.arabicDigits)
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        when {
                                            isSelected -> c.primary
                                            isToday -> c.primaryContainer
                                            else -> Color.Transparent
                                        },
                                        MaterialTheme.shapes.medium,
                                    )
                                    .then(if (isToday && !isSelected) Modifier.border(1.5.dp, c.primary, MaterialTheme.shapes.medium) else Modifier)
                                    .clickable { onSelect(date) }
                                    .semantics { contentDescription = label }
                                    .testTag("day-${date}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                val main = if (isSelected) c.onPrimary else c.onSurface
                                Text(
                                    ArabicText.digits((n + 1).toString(), env.arabicDigits),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (date.dayOfWeek == java.time.DayOfWeek.FRIDAY && !isSelected) c.tertiary else main,
                                )
                                Text(
                                    ArabicText.digits(other.toString(), env.arabicDigits),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) c.onPrimary.copy(alpha = 0.8f) else c.onSurfaceVariant,
                                )
                                Box(
                                    Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape)
                                        .background(if (hasOccasion) (if (isSelected) c.onPrimary else c.tertiary) else Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDetails(date: LocalDate) {
    val env = LocalEnv.current
    val occasions = remember(date) { Occasions.on(env.calendar, date) }
    val notes = remember(date) { DayNotes.of(env.calendar, date) }
    val distance = ChronoUnit.DAYS.between(env.today, date)
    SectionCard(null, Modifier.testTag("day-details")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { DualDate(date) }
            Pill(ArabicText.countdown(distance, env.arabicDigits))
        }
        occasions.forEach { Text("★ " + it.occasion.name + " — " + it.occasion.about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary) }
        notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
    }
}
