package com.taqwim.ummalqura
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class AppSearchTest {
    @Before fun setup() {AppLanguage.select(RuntimeEnvironment.getApplication(),AppLanguage.ARABIC);Cal.initialize(RuntimeEnvironment.getApplication().assets.open("ummalqura.bin"))}
    @Test fun featuresAreSearchableInBothLanguages() {
        for((q,id) in listOf("widget" to "widget","حجم الخط" to "font","language" to "language","منبه" to "appointments","صامت" to "tones","مدرستي" to "study"))assertTrue(q,AppSearch.findFeatures(q).any {it.id==id})
    }
    @Test fun hiddenCatalogEntriesRemainSearchableWithoutChangingPreferences() {
        val c=RuntimeEnvironment.getApplication()
        OccasionPreferences.prefs(c).edit().clear().putStringSet("hidden_events",setOf(FASTING_KEY)).commit()
        assertTrue(AppSearch.unavailable("fasting",emptySet()).containsKey(FASTING_KEY))
        assertTrue(AppSearch.inactive(c,"fasting"))
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(c))
    }
}
