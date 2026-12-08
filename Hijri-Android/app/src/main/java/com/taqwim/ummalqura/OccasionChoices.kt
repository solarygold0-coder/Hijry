package com.taqwim.ummalqura

object OccasionChoices {
    fun catalog(): Map<String,String> = buildMap {
        put(FASTING_KEY,tr("الصيام المستحب", "Voluntary fasting"))
        put(STUDY_KEY,tr("تعليق الدراسة", "School announcements"))
        put("season",tr("الموسم والمنازل", "Seasons and lunar mansions"))
        PaymentKind.entries.forEach {put("payment:${it.name}",it.title)}
        CompanyPay.entries.forEach {put("company:${it.name}",it.title)}
        BillKind.entries.forEach {put(it.id,it.title)}
        Cal.occasionTitles().forEach {put(it,domain(it))}
        SchoolCalendar.entries.flatMap {SchoolHolidays.all(it)}.forEach {putIfAbsent(it.id,it.name)}
    }
    fun visible(ids: List<String>,hidden: Set<String>)=ids.filterNot {it in hidden}
    fun notifiable(events: List<OccasionCandidate>,muted: Set<String>)=events.filterNot {it.id in muted}
}
