package com.taqwim.ummalqura

import java.time.LocalDate
import java.time.YearMonth

enum class BillKind(val id: String,private val titleText: Bilingual,val defaultDay: Int?) {
    TELECOM("bill:telecom",Bilingual("فاتورة الاتصالات", "Telecom bill"),null);

    val title: String get() = titleText.text

}
object MonthlyBills {
    val defaults: Map<BillKind,Int?> = BillKind.entries.associateWith {it.defaultDay}
    fun next(from: LocalDate,day: Int): LocalDate {
        require(day in 1..31)
        fun inMonth(month: YearMonth)=month.atDay(minOf(day,month.lengthOfMonth()))
        val month=YearMonth.from(from)
        val thisMonth=inMonth(month)
        return if(thisMonth>=from)thisMonth else inMonth(month.plusMonths(1))
    }
}
