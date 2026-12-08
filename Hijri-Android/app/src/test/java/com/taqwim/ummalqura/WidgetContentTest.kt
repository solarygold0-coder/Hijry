package com.taqwim.ummalqura

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.taqwim.ummalqura.appointments.*
import com.taqwim.ummalqura.weather.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class WidgetContentTest {
    private lateinit var c: Context
    private val now=Instant.parse("2026-11-30T10:00:00Z").toEpochMilli()
    @Before fun setup() {
        c=RuntimeEnvironment.getApplication();AppLanguage.select(c,AppLanguage.ARABIC)
        c.getSharedPreferences("widget_content",0).edit().clear().commit()
        c.getSharedPreferences("settings",0).edit().clear().commit()
        WeatherStore.prefs(c).edit().clear().commit()
        OccasionPreferences.prefs(c).edit().clear().commit()
        AlarmStorage.prefs(c,"appointments").edit().clear().commit()
        Cal.initialize(c.assets.open("ummalqura.bin"))
    }
    @Test fun existingWidgetsKeepDateDefaultsAndCannotSaveEmptyContent() {
        assertEquals(WidgetOptions(),WidgetPreferences.read(c))
        assertFalse(WidgetPreferences.save(c,WidgetOptions(emptySet())))
        assertEquals(WidgetOptions(),WidgetPreferences.read(c))
        val custom=WidgetOptions(setOf(WidgetField.WEATHER),false,true)
        assertTrue(WidgetPreferences.save(c,custom));assertEquals(custom,WidgetPreferences.read(c))
    }
    @Test fun oldCachedViewsAreClearedWhenAFieldIsHidden() {
        val all=WidgetOptions(WidgetField.entries.toSet(),darkBackground=true)
        val rows=WidgetField.entries.associateWith {"value-${it.key}"}
        val parent=FrameLayout(c)
        val view=HijriWidgetProvider.createViews(c,all,rows).apply(c,parent)
        assertEquals(View.VISIBLE,view.findViewById<View>(R.id.widget_weather).visibility)
        val justHijri=WidgetOptions(setOf(WidgetField.HIJRI))
        HijriWidgetProvider.createViews(c,justHijri,mapOf(WidgetField.HIJRI to "new Hijri")).reapply(c,view)
        assertEquals(View.GONE,view.findViewById<View>(R.id.widget_weather).visibility)
        assertEquals("",view.findViewById<TextView>(R.id.widget_weather).text.toString())
        assertEquals("new Hijri",view.findViewById<TextView>(R.id.widget_hijri_date).text.toString())
        assertEquals(View.GONE,view.findViewById<View>(R.id.widget_gregorian_date).visibility)
    }
    @Test fun weatherStatesAreHonestAndNeverReuseADifferentLocation() {
        assertTrue(WidgetContent.weatherText(c,now,true).contains("فعّله"))
        val pos=WeatherPosition(24.7,46.7,10f,now,"الرياض")
        assertTrue(WeatherStore.savePosition(c,pos))
        c.noBackupFilesDir.resolve("weather_cache.json").delete()
        assertTrue(WidgetContent.weatherText(c,now,true).contains("بانتظار"))
        val epoch=now/1000
        val raw="""{"current":{"time":$epoch,"temperature_2m":25,"weather_code":0},"hourly":{"time":[$epoch],"temperature_2m":[25],"weather_code":[0]}}"""
        WeatherStore.save(c,raw,pos.key,now)
        assertTrue(WidgetContent.weatherText(c,now,true).contains("25°"))
        assertTrue(WidgetContent.weatherText(c,now,true).contains("الرياض"))
        assertFalse(WidgetContent.weatherText(c,now,false).contains("الرياض"))
        val stale=WidgetContent.weatherText(c,now+2*3_600_000L,true)
        assertTrue(stale.contains("قديمة"));assertFalse(stale.contains("25°"))
        WeatherStore.savePosition(c,pos.copy(latitude=22.0))
        assertTrue(WidgetContent.weatherText(c,now,true).contains("بانتظار"))
    }
    @Test fun requestedRowsRespectLanguageAndArabicDigits() {
        c.getSharedPreferences("settings",0).edit().putBoolean("arabic_digits",true).commit()
        val options=WidgetOptions(setOf(WidgetField.GREGORIAN))
        val ar=WidgetContent.rows(c,options,now)
        assertEquals(setOf(WidgetField.GREGORIAN),ar.keys)
        assertTrue(ar.values.single().contains("٢٠٢٦"))
        AppLanguage.select(c,AppLanguage.ENGLISH)
        val en=WidgetContent.rows(c,options,now).values.single()
        assertTrue(en.contains("2026"));assertTrue(en.contains("November"))
    }
    @Test fun nextAppointmentIgnoresPastItemsAndShowsFutureTime() {
        val date=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        assertTrue(AppointmentStore.save(c,Appointment("past","past",epochDay=date.minusDays(1).toEpochDay(),minuteOfDay=600)))
        assertTrue(AppointmentStore.save(c,Appointment("future","طبيب",epochDay=date.plusDays(1).toEpochDay(),minuteOfDay=900)))
        val text=WidgetContent.rows(c,WidgetOptions(setOf(WidgetField.APPOINTMENT)),now).values.single()
        assertTrue(text.contains("طبيب"));assertFalse(text.contains("past"))
    }
    @Test fun hiddenOccasionIsNotRevealedInTheWidget() {
        val date=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val all=Cal.upcoming(date,400,OccasionPreferences.schoolCalendar(c),OccasionPreferences.billDays(c))
        val first=all.first()
        OccasionPreferences.prefs(c).edit().putStringSet("hidden_events",all.map {it.id}.toSet()).commit()
        val text=WidgetContent.rows(c,WidgetOptions(setOf(WidgetField.OCCASION)),now).values.single()
        assertEquals("لا توجد مناسبة قادمة",text)
        assertFalse(text.contains(first.name))
    }
}
