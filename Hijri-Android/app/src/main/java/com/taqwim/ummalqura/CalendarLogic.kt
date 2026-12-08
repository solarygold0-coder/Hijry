package com.taqwim.ummalqura

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Which calendar is the "primary" one in the month grid. */
enum class CalMode { HIJRI, GREGORIAN }

/** Year/month pair expressed in the terms of the active [CalMode]. */
data class MonthKey(val year: Int, val month: Int)

data class HDate(val year: Int, val month: Int, val day: Int)

data class DayInfo(
    val date: LocalDate,
    val primary: Int,
    val secondary: Int,
    val secondaryMonthName: String?,
    val isFriday: Boolean,
    val occasions: List<String>,
)

data class DateSpan(val years: Int, val months: Int, val days: Int)

data class UpcomingOccasion(val name: String, val date: LocalDate, val id: String = name, val endDate: LocalDate? = null)

/**
 * All calendar maths. The Hijri side uses the bundled Umm al-Qura table
 * (the "Hijrah-umalqura" table), supported for 1300..1600 AH (1882..2174 CE).
 */
object Cal {
    @Volatile private lateinit var engine: CoreCal
    fun initialize(input: java.io.InputStream) { engine = CoreCal(input) }
    const val H_MIN_YEAR = 1300
    const val H_MAX_YEAR = 1600
    val minDate: LocalDate get() = fromHijri(H_MIN_YEAR, 1, 1)
    val maxDate: LocalDate get() = fromHijri(H_MAX_YEAR, 12, hijriMonthLength(H_MAX_YEAR, 12))

    fun pickerDate(mode: CalMode, year: Int, month: Int, day: Int): LocalDate {
        val minYear = if (mode == CalMode.HIJRI) H_MIN_YEAR else minDate.year
        val maxYear = if (mode == CalMode.HIJRI) H_MAX_YEAR else maxDate.year
        val y = year.coerceIn(minYear, maxYear)
        val m = month.coerceIn(1, 12)
        val d = day.coerceIn(1, monthLength(mode, MonthKey(y, m)))
        val date = if (mode == CalMode.HIJRI) fromHijri(y, m, d) else LocalDate.of(y, m, d)
        return date.coerceIn(minDate, maxDate)
    }

    val HIJRI_MONTHS = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )
    val GREG_MONTHS = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )
    fun monthName(mode: CalMode, month: Int): String {
        require(month in 1..12)
        val name = if (mode == CalMode.HIJRI) HIJRI_MONTHS[month - 1] else GREG_MONTHS[month - 1]
        return "${domain(name)} ($month)"
    }

    /** Index 0 = Sunday (Saudi week start). */
    val WEEKDAYS = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    val WEEKDAYS_SHORT = listOf("أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")

    /** Positive calendar duration; past/future direction is displayed separately by the UI. */
    fun duration(a: LocalDate, b: LocalDate, mode: CalMode): DateSpan {
        val start = minOf(a, b)
        val end = maxOf(a, b)
        val parts = engine.span(mode == CalMode.HIJRI, start, end)
        return DateSpan(parts[0], parts[1], parts[2])
    }

    fun sundayIndex(d: LocalDate): Int = d.dayOfWeek.value % 7

    fun hijri(d: LocalDate): HDate {
        val h = engine.hijri(d)
        return HDate(h[0], h[1], h[2])
    }

    /** Throws [java.time.DateTimeException] for invalid / unsupported dates. */
    fun fromHijri(year: Int, month: Int, day: Int): LocalDate = try {
        engine.date(true, year, month, day)
    } catch (e: IllegalArgumentException) { throw java.time.DateTimeException(e.message, e) }

    fun hijriMonthLength(year: Int, month: Int): Int = engine.length(true, year, month)

    fun hijriLabel(d: LocalDate): String {
        val h = hijri(d)
        return tr("${h.day} ${monthName(CalMode.HIJRI, h.month)} ${h.year} هـ", "${h.day} ${monthName(CalMode.HIJRI, h.month)} ${h.year}  AH")
    }

    fun gregLabel(d: LocalDate): String = tr("${d.dayOfMonth} ${monthName(CalMode.GREGORIAN, d.monthValue)} ${d.year} م", "${d.dayOfMonth} ${monthName(CalMode.GREGORIAN, d.monthValue)} ${d.year} CE")

    fun weekdayName(d: LocalDate): String = domain(WEEKDAYS[sundayIndex(d)])

    // ---------------------------------------------------------------- months --------------
    fun monthKeyFor(mode: CalMode, d: LocalDate): MonthKey = when (mode) {
        CalMode.HIJRI -> hijri(d).let { MonthKey(it.year, it.month) }
        CalMode.GREGORIAN -> MonthKey(d.year, d.monthValue)
    }

    fun monthIndex(key: MonthKey): Int = key.year * 12 + (key.month - 1)

    fun shift(key: MonthKey, delta: Int): MonthKey {
        val total = monthIndex(key) + delta
        return MonthKey(Math.floorDiv(total, 12), Math.floorMod(total, 12) + 1)
    }

    fun firstDay(mode: CalMode, key: MonthKey): LocalDate = when (mode) {
        CalMode.HIJRI -> fromHijri(key.year, key.month, 1)
        CalMode.GREGORIAN -> LocalDate.of(key.year, key.month, 1)
    }

    fun monthLength(mode: CalMode, key: MonthKey): Int = when (mode) {
        CalMode.HIJRI -> hijriMonthLength(key.year, key.month)
        CalMode.GREGORIAN -> LocalDate.of(key.year, key.month, 1).lengthOfMonth()
    }

    fun monthTitle(mode: CalMode, key: MonthKey): String = when (mode) {
        CalMode.HIJRI -> tr("${monthName(CalMode.HIJRI, key.month)} ${key.year} هـ", "${monthName(CalMode.HIJRI, key.month)} ${key.year}  AH")
        CalMode.GREGORIAN -> tr("${monthName(CalMode.GREGORIAN, key.month)} ${key.year} م", "${monthName(CalMode.GREGORIAN, key.month)} ${key.year} CE")
    }

    /** Subtitle: the span of the *other* calendar that this month covers. */
    fun monthSubtitle(mode: CalMode, key: MonthKey): String {
        val first = firstDay(mode, key)
        val last = first.plusDays((monthLength(mode, key) - 1).toLong())
        return when (mode) {
            CalMode.HIJRI -> {
                if (first.monthValue == last.monthValue)
                    tr("${monthName(CalMode.GREGORIAN, first.monthValue)} ${first.year} م", "${monthName(CalMode.GREGORIAN, first.monthValue)} ${first.year} CE")
                else if (first.year == last.year)
                    tr("${monthName(CalMode.GREGORIAN, first.monthValue)} – ${monthName(CalMode.GREGORIAN, last.monthValue)} ${first.year} م", "${monthName(CalMode.GREGORIAN, first.monthValue)} – ${monthName(CalMode.GREGORIAN, last.monthValue)} ${first.year} CE")
                else
                    tr("${monthName(CalMode.GREGORIAN, first.monthValue)} ${first.year} – ${monthName(CalMode.GREGORIAN, last.monthValue)} ${last.year} م", "${monthName(CalMode.GREGORIAN, first.monthValue)} ${first.year} – ${monthName(CalMode.GREGORIAN, last.monthValue)} ${last.year} CE")
            }
            CalMode.GREGORIAN -> {
                val a = hijri(first.coerceIn(minDate, maxDate)); val b = hijri(last.coerceIn(minDate, maxDate))
                if (a.month == b.month && a.year == b.year) tr("${monthName(CalMode.HIJRI, a.month)} ${a.year} هـ", "${monthName(CalMode.HIJRI, a.month)} ${a.year}  AH")
                else if (a.year == b.year) tr("${monthName(CalMode.HIJRI, a.month)} – ${monthName(CalMode.HIJRI, b.month)} ${a.year} هـ", "${monthName(CalMode.HIJRI, a.month)} – ${monthName(CalMode.HIJRI, b.month)} ${a.year}  AH")
                else tr("${monthName(CalMode.HIJRI, a.month)} ${a.year} – ${monthName(CalMode.HIJRI, b.month)} ${b.year} هـ", "${monthName(CalMode.HIJRI, a.month)} ${a.year} – ${monthName(CalMode.HIJRI, b.month)} ${b.year}  AH")
            }
        }
    }

    /** Always 42 cells (6 weeks, Sunday first); null = padding. */
    fun grid(mode: CalMode, key: MonthKey): List<DayInfo?> {
        val first = firstDay(mode, key)
        val len = monthLength(mode, key)
        val lead = sundayIndex(first)
        val out = ArrayList<DayInfo?>(42)
        repeat(lead) { out.add(null) }
        for (i in 0 until len) {
            val d = first.plusDays(i.toLong())
            out.add(if (d < minDate || d > maxDate) null else dayInfo(mode, d))
        }
        while (out.size < 42) out.add(null)
        return out
    }

    fun dayInfo(mode: CalMode, d: LocalDate): DayInfo {
        val h = hijri(d)
        val (primary, secondary) = if (mode == CalMode.HIJRI) h.day to d.dayOfMonth else d.dayOfMonth to h.day
        val secName = when {
            mode == CalMode.HIJRI && d.dayOfMonth == 1 -> monthName(CalMode.GREGORIAN, d.monthValue)
            mode == CalMode.GREGORIAN && h.day == 1 -> monthName(CalMode.HIJRI, h.month)
            else -> null
        }
        return DayInfo(d, primary, secondary, secName, sundayIndex(d) == 5, occasionsOn(d, h).map(::domain))
    }

    // ------------------------------------------------------------- occasions -------------
    private data class HOcc(val month: Int, val day: Int, val name: String)
    private data class GOcc(val month: Int, val day: Int, val name: String)

    private val H_OCC = listOf(
        HOcc(9, 1, "أول أيام شهر رمضان"),
        HOcc(10, 1, "عيد الفطر المبارك"),
        HOcc(12, 8, "بداية مناسك الحج"),
        HOcc(12, 9, "يوم عرفة"),
        HOcc(12, 10, "عيد الأضحى المبارك"),
    )
    private val G_OCC = listOf(
        GOcc(2, 22, "يوم التأسيس"),
        GOcc(9, 23, "اليوم الوطني السعودي"),
    )

    fun occasionTitles(): List<String> = H_OCC.map {it.name}+G_OCC.map {it.name}

    fun occasionsOn(d: LocalDate, h: HDate = hijri(d)): List<String> {
        val out = ArrayList<String>(2)
        for (o in H_OCC) if (o.month == h.month && o.day == h.day) out.add(o.name)
        for (o in G_OCC) if (o.month == d.monthValue && o.day == d.dayOfMonth) out.add(o.name)
        return out
    }

    /** Occasions from [from] (inclusive) over the next [days] days. */
    fun upcoming(from: LocalDate, days: Int = 400, schoolCalendar: SchoolCalendar = SchoolCalendar.GENERAL, billDays: Map<BillKind,Int?> = MonthlyBills.defaults): List<UpcomingOccasion> {
        val out = ArrayList<UpcomingOccasion>()
        if (days <= 0 || from > maxDate) return out
        var d = maxOf(from, minDate)
        val last = LocalDate.ofEpochDay(minOf(from.toEpochDay() + days.toLong() - 1, maxDate.toEpochDay()))
        while (d <= last) {
            for (n in occasionsOn(d)) out.add(UpcomingOccasion(domain(n), d, n))
            d = d.plusDays(1)
        }
        val start = maxOf(from, minDate)
        if (start <= last) {
            for (kind in PaymentKind.entries) {
                val payment = SaudiPayments.next(start, kind)
                if (payment.date <= last) out.add(UpcomingOccasion(payment.label, payment.date,"payment:${kind.name}"))
            }
        }
        if(start<=last)for(kind in BillKind.entries) {
            val day=billDays[kind] ?: continue
            val bill=MonthlyBills.next(start,day)
            if(bill<=last)out.add(UpcomingOccasion(tr("تذكير ${kind.title}", "${kind.title} reminder"),bill,kind.id))
        }
        if (start <= last) out.addAll(SchoolHolidays.upcoming(start, (last.toEpochDay()-start.toEpochDay()+1).toInt(), schoolCalendar))
        return out.sortedBy { it.date }
    }

    fun relativeDays(today: LocalDate, d: LocalDate): String {
        val n = ChronoUnit.DAYS.between(today, d)
        return when {
            n == 0L -> tr("اليوم", "Today")
            n == 1L -> tr("غدًا", "Tomorrow")
            n == -1L -> tr("أمس", "Yesterday")
            n == 2L -> tr("بعد يومين", "In two days")
            n == -2L -> tr("قبل يومين", "Two days ago")
            n in 3L..10L -> tr("بعد $n أيام", "In $n days")
            n in -10L..-3L -> tr("قبل ${-n} أيام", "${-n} days ago")
            n > 0L -> tr("بعد $n يومًا", "In $n days")
            else -> tr("قبل ${-n} يومًا", "${-n} days ago")
        }
    }
}
