package com.taqwim.ummalqura
import org.junit.Test
import org.junit.Assert.*
class SearchQualityTest {
    @Test fun bilingualSynonymsFindTheSameOccasion() {
        for(q in listOf("pension","retired salary","retirement salary","راتب متقاعد","رواتب تقاعد"))assertTrue(q,OccasionSearch.matches("رواتب المتقاعدين",q))
        assertTrue(OccasionSearch.matches("Pension salaries","معاش التقاعد"))
        assertTrue(OccasionSearch.matches("إجازة الخريف للمدارس","school autumn holiday"))
        assertTrue(OccasionSearch.matches("School holidays","عطلة مدارس"))
        assertTrue(OccasionSearch.matches("إجازات بالمدارس","school holidays"))
        assertTrue(OccasionSearch.matches("الصيام المستحب","voluntary fasting"))
        assertTrue(OccasionSearch.matches("حساب المواطن","citizen account"))
    }
    @Test fun partialsAndSingleTyposWorkWithoutDroppingOtherQueryWords() {
        assertTrue(OccasionSearch.matches("Ramadan","ramadn"))
        assertTrue(OccasionSearch.matches("رواتب أرامكو","ارامك"))
        assertFalse(OccasionSearch.matches("إجازة الخريف للمدارس","مدارس رمضان"))
        assertFalse(OccasionSearch.matches("حساب المواطن","retirement pension"))
        assertFalse(OccasionSearch.matches("الصيام المستحب","weather"))
    }
    @Test fun predictionsOnlySuggestAvailableNamesAndRespectTheLimit() {
        val names=listOf("رواتب المتقاعدين","رواتب أرامكو","إجازة المدارس","رواتب أرامكو")
        assertEquals(listOf("رواتب المتقاعدين"),OccasionSearch.suggestions(names,"pension"))
        assertEquals(1,OccasionSearch.suggestions(names,"راتب",1).size)
        assertTrue(OccasionSearch.suggestions(names,"zzzzzz").isEmpty())
        assertTrue(OccasionSearch.suggestions(names,"").isEmpty())
    }
    @Test fun authoritySearchWorksAcrossLanguagesAndSouthernRegions() {
        for(q in listOf("Abha","أبها","المنطقة الجنوبية","Aseer education"))assertTrue(q,OccasionSearch.matches(EducationAuthority.ASEER.searchText,q))
        assertTrue(OccasionSearch.matches(EducationAuthority.JAZAN.searchText,"جيزان"))
        assertTrue(OccasionSearch.matches(EducationAuthority.RIYADH.searchText,"Riyadh education"))
        assertFalse(OccasionSearch.matches(EducationAuthority.RIYADH.searchText,"Abha"))
    }
}
