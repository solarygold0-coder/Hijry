package com.taqwim.ummalqura

import com.taqwim.ummalqura.weather.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

/** Regression cases for provider day/night metadata, including older cached payloads. */
class WeatherAudit572Test {
    private val now=Instant.parse("2026-12-01T22:00:00Z").toEpochMilli()
    private fun parsed(flag: Any?=null,code: Int=0): WeatherSnapshot {
        val current=JSONObject().put("time",now/1000).put("temperature_2m",15).put("weather_code",code)
        if(flag!=null)current.put("is_day",flag)
        val raw=JSONObject().put("current",current).put("hourly",JSONObject()
            .put("time",org.json.JSONArray().put(now/1000)).put("weather_code",org.json.JSONArray().put(code)))
        return WeatherJson.parse(raw.toString(),now,"p")
    }
    @Test fun clearLiveConditionsUseTheProviderFlagNotDeviceClock() {
        for(code in listOf(0,1)) {
            assertEquals(WeatherSymbol.MOON,WeatherForecast.current(parsed(0,code),now).symbol)
            // This fixture's timestamp is 22:00 UTC; provider daylight still wins.
            assertEquals(WeatherSymbol.SUN,WeatherForecast.current(parsed(1,code),now).symbol)
        }
    }
    @Test fun oldOrMalformedDayMetadataDoesNotInventASun() {
        for(flag in listOf(null,2,-1,0.5,"night",true,JSONObject.NULL)) {
            val value=parsed(flag)
            assertNull("flag=$flag",value.isDay)
            assertEquals("flag=$flag",WeatherSymbol.UNKNOWN,WeatherForecast.current(value,now).symbol)
            assertEquals(WeatherPolicy.description(0),WeatherForecast.current(value,now).title)
        }
    }
    @Test fun cachedCopyAndFreshnessKeepNightMetadataConsistent() {
        val night=parsed(0)
        assertEquals(false,night.copy(temperature=16.0).isDay)
        assertEquals(WeatherSymbol.UNKNOWN,WeatherForecast.current(night,now+91*60_000L).symbol)
        assertEquals(WeatherSymbol.RAIN,WeatherForecast.current(parsed(0,61),now).symbol)
        assertEquals(WeatherSymbol.THUNDER,WeatherForecast.current(parsed(0,95),now).symbol)
    }
    @Test fun dailyForecastSymbolDoesNotInheritTonightsMoon() {
        assertEquals(WeatherSymbol.SUN,WeatherForecast.condition(0).symbol)
        assertEquals(WeatherSymbol.MOON,WeatherForecast.condition(0,isDay=false).symbol)
        assertEquals(R.drawable.weather_moon,WeatherArtwork.resource(WeatherSymbol.MOON))
        assertEquals(R.drawable.weather_unknown,WeatherArtwork.resource(WeatherSymbol.UNKNOWN))
    }
}
