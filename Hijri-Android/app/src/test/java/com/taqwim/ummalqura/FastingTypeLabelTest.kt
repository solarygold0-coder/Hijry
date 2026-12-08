package com.taqwim.ummalqura

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class FastingTypeLabelTest {
    private val c=RuntimeEnvironment.getApplication()
    @Before fun setup() {Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ARABIC)}
    @Test fun tasuaAndAshuraIdentifyTheirOwnDayRatherThanBothDays() {
        val ninth=FastingDay(Cal.fromHijri(1448,1,9),setOf(FastingType.ASHURA)).title
        val tenth=FastingDay(Cal.fromHijri(1448,1,10),setOf(FastingType.ASHURA)).title
        assertEquals("صيام تاسوعاء — 9 محرم",ninth);assertFalse(ninth.contains("عاشوراء"))
        assertEquals("صيام عاشوراء — 10 محرم",tenth);assertFalse(tenth.contains("تاسوعاء"))
    }
    @Test fun whiteDaysIdentifyTheActualHijriDay() {
        for(d in 13..15) {
            val text=FastingDay(Cal.fromHijri(1448,4,d),setOf(FastingType.WHITE)).title
            assertTrue(text.contains("الأيام البيض"));assertTrue(text.contains("$d ربيع الآخر"))
        }
    }
    @Test fun coincidingReasonsAreAllVisibleAndOrderedConsistently() {
        val s=FastingSettings(enabled=true,types=setOf(FastingType.MONDAY,FastingType.WHITE))
        val day=FastingPlan.upcoming(Cal.fromHijri(1448,1,1),s,365).first {it.types.size==2}
        assertEquals(2,day.typeLabels.size)
        assertEquals("صيام الاثنين",day.typeLabels.first())
        assertTrue(day.typeLabels.last().startsWith("الأيام البيض"))
        assertEquals(day.typeLabels,day.copy(types=day.types.toList().reversed().toSet()).typeLabels)
    }
    @Test fun arafahAndFirstNineRemainDistinctWhenBothWereSelected() {
        val day=FastingDay(Cal.fromHijri(1448,12,9),setOf(FastingType.ARAFAH,FastingType.DHUL_HIJJAH))
        assertEquals(2,day.typeLabels.size)
        assertTrue(day.title.contains("عرفة لغير الحاج"));assertTrue(day.title.contains("ذي الحجة — اليوم 9"))
    }
    @Test fun englishTypeTextUsesTheSelectedLanguage() {
        try {
            AppLanguage.select(c,AppLanguage.ENGLISH)
            assertEquals("Ashura fasting — 10 Muharram",FastingDay(Cal.fromHijri(1448,1,10),setOf(FastingType.ASHURA)).title)
            assertEquals("Six days of Shawwal fasting",FastingDay(Cal.fromHijri(1448,10,2),setOf(FastingType.SHAWWAL)).title)
        } finally {AppLanguage.select(c,AppLanguage.ARABIC)}
    }
}
