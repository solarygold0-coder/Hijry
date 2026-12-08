package com.taqwim.ummalqura

/** Preserve IDs for the existing designs, independently of appearance. */
enum class DesignTheme(val id: String,private val titleText: Bilingual,private val subtitleText: Bilingual,val prefersDark: Boolean = false) {
    ROYAL("royal",Bilingual("ملكي ليلي", "Royal Night"),Bilingual("عجلتان منفصلتان وبطاقات مشطوفة", "Separate date wheels and cut-corner cards"),true),
    EMERALD("emerald",Bilingual("زمردي نباتي", "Botanical Emerald"),Bilingual("المناسبة والموعد أولًا، ثم عجلتا التاريخ", "Upcoming event and appointment above the wheels")),
    MINIMAL("minimal",Bilingual("مبسّط تحريري", "Editorial Minimal"),Bilingual("تاريخان مختصران وزر إدخال تاريخ الميلاد", "Compact dates and a birth-date entry button")),
    LAVENDER("lavender",Bilingual("شفق زجاجي", "Glass Twilight"),Bilingual("العجلتان داخل بطاقة واحدة", "Both wheels grouped in a single card"),true),
    SKY("sky",Bilingual("سماء عائمة", "Floating Sky"),Bilingual("تقويم شهري هجري وميلادي موحّد", "Unified Hijri and Gregorian monthly calendar")),
    ROSE("rose", Bilingual("حرير وردي", "Rose Silk"),
        Bilingual("عجلتا التاريخ بإطار وردي ولمسات ذهبية", "Rose-gold frames and paired date wheels"));

    val title: String get() = titleText.text
    val subtitle: String get() = subtitleText.text


    companion object {
        fun fromId(id: String?): DesignTheme = when (id) {
            "aurora" -> LAVENDER
            "ocean" -> SKY
            "paper", "desert", "slate" -> MINIMAL
            else -> entries.firstOrNull { it.id == id } ?: ROYAL
        }
    }
}
