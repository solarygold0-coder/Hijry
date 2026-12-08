package com.taqwim.ummalqura

import java.time.LocalDate

enum class SchoolCalendar(private val titleText: Bilingual) {
    GENERAL(Bilingual("عموم المناطق", "All other regions")),
    WESTERN(Bilingual("مكة والمدينة وجدة والطائف", "Makkah, Madinah, Jeddah and Taif"));

    val title: String get() = titleText.text

}

/** Published 1448–1449 AH school dates only. Never repeat these dates annually. */
object SchoolHolidays {
    val YEAR: String get() = tr("1448–1449 هـ", "1448–1449 AH")
    private fun date(value: String)=LocalDate.parse(value)
    fun all(calendar: SchoolCalendar): List<UpcomingOccasion> {
        val western=calendar==SchoolCalendar.WESTERN
        fun holiday(id: String,name: String,start: String,end: String?=null)=UpcomingOccasion(
            name,date(start),"school:$id",end?.let(::date))
        return buildList {
            add(holiday("national",tr("إجازة اليوم الوطني للمدارس", "National Day school holiday"),"2026-09-23","2026-09-26"))
            add(holiday("extra1",tr("إجازة مدرسية إضافية الأولى", "First additional school holiday"),"2026-10-25","2026-10-25"))
            add(holiday("autumn",tr("إجازة الخريف للمدارس", "Autumn school break"),"2026-11-20","2026-11-28"))
            if(!western)add(holiday("extra2",tr("إجازة مدرسية إضافية الثانية", "Second additional school holiday"),"2026-11-29","2026-11-29"))
            if(!western)add(holiday("extra3",tr("إجازة مدرسية إضافية الثالثة", "Third additional school holiday"),"2027-01-07","2027-01-07"))
            add(holiday("midyear",tr("إجازة منتصف العام الدراسي", "Midyear school break"),"2027-01-08","2027-01-16"))
            add(holiday("founding",tr("إجازة يوم التأسيس للمدارس", "Founding Day school holiday"),"2027-02-19","2027-02-22"))
            add(holiday("fitr",tr("إجازة عيد الفطر للمدارس", "Eid al-Fitr school break"),"2027-02-26","2027-03-13"))
            if(!western)add(holiday("extra4",tr("إجازة مدرسية إضافية الرابعة", "Fourth additional school holiday"),"2027-04-11","2027-04-11"))
            add(holiday("adha",tr("إجازة عيد الأضحى للمدارس", "Eid al-Adha school break"),if(western)"2027-04-30" else "2027-05-07","2027-05-22"))
            add(holiday("summer",tr("بداية إجازة نهاية العام الدراسي (نهاية الدوام)", "End of school year and start of summer break"),if(western)"2027-07-01" else "2027-06-24"))
        }.sortedBy {it.date}
    }
    fun upcoming(from: LocalDate,days: Int,calendar: SchoolCalendar): List<UpcomingOccasion> {
        if(days<=0)return emptyList()
        val last=from.plusDays(days.toLong()-1)
        return all(calendar).filter {it.date<=last && (it.endDate ?: it.date)>=from}
    }
}
