package app.hijry.plus.core

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate

/** A day in the Hijri calendar. [month] runs 1..12. */
data class HijriDate(val year: Int, val month: Int, val day: Int)

/** A Hijri month, used to step through months without touching days. */
data class HijriMonth(val year: Int, val month: Int) {
    val index: Int get() = (year - UmmAlQura.FIRST_YEAR) * 12 + month - 1
    fun plus(months: Int): HijriMonth = fromIndex(index + months)

    companion object {
        fun fromIndex(index: Int) = HijriMonth(UmmAlQura.FIRST_YEAR + Math.floorDiv(index, 12), Math.floorMod(index, 12) + 1)
    }
}

/**
 * The official Umm al-Qura calendar, read from a table of month starts (days since 1970-01-01)
 * covering 1 Muharram 1300 to the end of 1600 AH. Every month is checked to be 29 or 30 days.
 */
class UmmAlQura private constructor(private val starts: IntArray) {

    val firstDay: LocalDate get() = LocalDate.ofEpochDay(starts.first().toLong())
    val lastDay: LocalDate get() = LocalDate.ofEpochDay(starts.last().toLong() - 1)
    val monthCount: Int get() = starts.size - 1

    operator fun contains(date: LocalDate): Boolean = date.toEpochDay() in starts.first() until starts.last()

    fun toHijri(date: LocalDate): HijriDate {
        val epoch = date.toEpochDay()
        require(epoch >= starts.first() && epoch < starts.last()) { "التاريخ خارج نطاق تقويم أم القرى" }
        var lo = 0
        var hi = starts.size - 2
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (starts[mid] > epoch) hi = mid - 1 else lo = mid + 1
        }
        val month = HijriMonth.fromIndex(hi)
        return HijriDate(month.year, month.month, (epoch - starts[hi]).toInt() + 1)
    }

    fun hasMonth(month: HijriMonth): Boolean = month.month in 1..12 && month.index in 0 until monthCount

    fun monthLength(month: HijriMonth): Int {
        require(hasMonth(month)) { "السنة الهجرية يجب أن تكون بين $FIRST_YEAR و$LAST_YEAR" }
        return starts[month.index + 1] - starts[month.index]
    }

    fun monthStart(month: HijriMonth): LocalDate {
        require(hasMonth(month)) { "السنة الهجرية يجب أن تكون بين $FIRST_YEAR و$LAST_YEAR" }
        return LocalDate.ofEpochDay(starts[month.index].toLong())
    }

    fun isValid(date: HijriDate): Boolean {
        val month = HijriMonth(date.year, date.month)
        return hasMonth(month) && date.day in 1..monthLength(month)
    }

    fun toGregorian(date: HijriDate): LocalDate {
        require(isValid(date)) { "التاريخ الهجري غير صحيح" }
        return monthStart(HijriMonth(date.year, date.month)).plusDays(date.day - 1L)
    }

    /** The same day [months] later (or earlier), moved back to the month's last day when it is shorter. */
    fun plusMonths(date: HijriDate, months: Int): HijriDate {
        val target = HijriMonth(date.year, date.month).plus(months)
        return HijriDate(target.year, target.month, minOf(date.day, monthLength(target)))
    }

    companion object {
        const val FIRST_YEAR = 1300
        const val LAST_YEAR = 1600
        private const val MONTHS = (LAST_YEAR - FIRST_YEAR + 1) * 12 + 1

        fun read(input: InputStream): UmmAlQura = DataInputStream(input).use { data ->
            val count = data.readInt()
            if (count != MONTHS) throw IOException("جدول التقويم غير صالح")
            val starts = IntArray(count) { data.readInt() }
            for (i in 1 until count) {
                if (starts[i] - starts[i - 1] !in 29..30) throw IOException("طول شهر غير صالح في جدول التقويم")
            }
            UmmAlQura(starts)
        }
    }
}
