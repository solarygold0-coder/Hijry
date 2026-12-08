package com.taqwim.ummalqura
import org.junit.Assert.*
import org.junit.Test
class OccasionSearchTest {
    @Test fun matchesFullNameAndPartialName() {
        assertTrue(OccasionSearch.matches("رواتب المتقاعدين", "رواتب المتقاعدين"))
        assertTrue(OccasionSearch.matches("رواتب المتقاعدين", "متقاعد"))
        assertFalse(OccasionSearch.matches("رواتب المتقاعدين", "رمضان"))
    }
    @Test fun arabicDiacriticsTatweelAndAlefDoNotPreventMatching() {
        assertTrue(OccasionSearch.matches("إجازة الخريف للمدارس", "اجازه"))
        assertTrue(OccasionSearch.matches("رواتب أرامكو", "ارامكو"))
        assertTrue(OccasionSearch.matches("الصِّيام المُستحب", "صيـام"))
    }
    @Test fun matchesWordsInAnyOrderAndIgnoresExtraSpaces() {
        assertTrue(OccasionSearch.matches("إجازة الخريف للمدارس", "  مدارس   خريف "))
        assertFalse(OccasionSearch.matches("إجازة الخريف للمدارس", "مدارس رمضان"))
    }
    @Test fun emptyQueryKeepsAllEventsAndEnglishIsCaseInsensitive() {
        assertTrue(OccasionSearch.matches("Ramadan", "  "))
        assertTrue(OccasionSearch.matches("Aramco salaries", "ARAMCO"))
        assertTrue(OccasionSearch.matches("School holidays", "HOLI"))
    }
}
