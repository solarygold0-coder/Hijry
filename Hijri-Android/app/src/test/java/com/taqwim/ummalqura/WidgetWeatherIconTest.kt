package com.taqwim.ummalqura
import android.content.Context
import android.view.View
import android.widget.*
import com.taqwim.ummalqura.weather.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class WidgetWeatherIconTest {
    private lateinit var c: Context
    private val now=Instant.parse("2026-11-30T10:00:00Z").toEpochMilli()
    @Before fun setup() {
        c=RuntimeEnvironment.getApplication();AppLanguage.select(c,AppLanguage.ARABIC)
        c.getSharedPreferences("settings",0).edit().clear().commit()
        WeatherStore.prefs(c).edit().clear().commit()
    }
    @Test fun bothCalendarsIncludeMonthNamesAndCanWrap() {
        val options=WidgetOptions(setOf(WidgetField.HIJRI,WidgetField.GREGORIAN))
        val rows=WidgetContent.rows(c,options,now)
        val cal=CoreCal(c.assets.open("ummalqura.bin"))
        val date=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        assertTrue(rows.getValue(WidgetField.HIJRI).contains(CoreCal.H[cal.hijri(date)[1]-1]))
        assertTrue(rows.getValue(WidgetField.GREGORIAN).contains("نوفمبر (11)"))
        assertTrue(rows.getValue(WidgetField.HIJRI).contains("(${cal.hijri(date)[1]})"))
        val view=HijriWidgetProvider.createViews(c,options,rows,now).apply(c,FrameLayout(c))
        assertEquals(2,view.findViewById<TextView>(R.id.widget_hijri_date).maxLines)
        assertEquals(2,view.findViewById<TextView>(R.id.widget_gregorian_date).maxLines)
        assertEquals(View.GONE,view.findViewById<View>(R.id.widget_weather_row).visibility)
    }
    @Test fun iconsFollowFreshConditionsAndBecomeUnknownForStaleData() {
        val pos=WeatherPosition(24.7,46.7,10f,now,"الرياض")
        WeatherStore.savePosition(c,pos)
        val epoch=now/1000
        for((code,symbol) in listOf(0 to WeatherSymbol.SUN,3 to WeatherSymbol.CLOUD,61 to WeatherSymbol.RAIN,95 to WeatherSymbol.THUNDER,71 to WeatherSymbol.SNOW,45 to WeatherSymbol.FOG)) {
            val raw="""{"current":{"is_day":1,"time":$epoch,"temperature_2m":25,"weather_code":$code},"hourly":{"time":[$epoch],"temperature_2m":[25],"weather_code":[$code]}}"""
            WeatherStore.save(c,raw,pos.key,now)
            assertEquals(symbol,WidgetContent.weatherSymbol(c,now))
            val options=WidgetOptions(setOf(WidgetField.WEATHER))
            val view=HijriWidgetProvider.createViews(c,options,WidgetContent.rows(c,options,now),now).apply(c,FrameLayout(c))
            assertEquals(View.VISIBLE,view.findViewById<View>(R.id.widget_weather_row).visibility)
            assertEquals(android.view.ViewGroup.LayoutParams.WRAP_CONTENT,view.findViewById<View>(R.id.widget_weather_row).layoutParams.width)
            assertEquals(0f,view.findViewById<View>(R.id.widget_weather).let {(it.layoutParams as LinearLayout.LayoutParams).weight})
            assertNotNull(view.findViewById<ImageView>(R.id.widget_weather_icon).drawable)
        }
        assertEquals(WeatherSymbol.UNKNOWN,WidgetContent.weatherSymbol(c,now+2*3_600_000L))
        WeatherStore.prefs(c).edit().putBoolean("enabled",false).commit()
        assertEquals(WeatherSymbol.UNKNOWN,WidgetContent.weatherSymbol(c,now))
    }
    @Test fun revokingLocationPermissionLabelsTheSavedLocationWithoutInventingOldWeather() {
        val app=RuntimeEnvironment.getApplication()
        val shadow=Shadows.shadowOf(app)
        val permissions=arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION)
        shadow.grantPermissions(*permissions)
        val pos=WeatherPosition(24.7,46.7,10f,now,"الرياض")
        WeatherStore.savePosition(c,pos)
        val epoch=now/1000
        val raw="""{"current":{"is_day":1,"time":$epoch,"temperature_2m":25,"weather_code":0},"hourly":{"time":[$epoch],"temperature_2m":[25],"weather_code":[0]}}"""
        WeatherStore.save(c,raw,pos.key,now)
        assertFalse(WidgetContent.weatherText(c,now,true).contains("موقع محفوظ"))
        shadow.denyPermissions(*permissions)
        val text=WidgetContent.weatherText(c,now,true)
        assertTrue(text.contains("موقع محفوظ"));assertTrue(text.contains("25°"))
        assertTrue(WidgetContent.weatherText(c,now+2*3_600_000L,true).contains("قديمة"))
    }

}
