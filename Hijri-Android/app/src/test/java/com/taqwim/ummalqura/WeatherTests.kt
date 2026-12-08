package com.taqwim.ummalqura
import com.taqwim.ummalqura.weather.*
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.util.Locale

class WeatherTests {
    private val now=1_792_500_000_000L
    private fun hour(time: Long=now,temp: Double?=20.0,prob: Double?=0.0,rain: Double?=0.0,code: Int?=0,gust: Double?=10.0,visibility: Double?=10000.0)=WeatherHour(time,temp,prob,rain,code,gust,visibility)
    private fun snap(vararg hours: WeatherHour,fetched: Long=now)=WeatherSnapshot(fetched,now,"18.22,42.50",20.0,20.0,50.0,15.0,0,25.0,10.0,hours.toList())
    private fun risks(vararg hours: WeatherHour)=WeatherPolicy.evaluate(snap(*hours),now).map {it.risk}
    private fun json(): JSONObject=JSONObject("""{"current":{"time":1792500000,"temperature_2m":20,"weather_code":0},"hourly":{"time":[1792500000],"temperature_2m":[20],"precipitation_probability":[0],"precipitation":[0],"weather_code":[0],"wind_gusts_10m":[10],"visibility":[10000]}}""")
    @Test fun clearAndUnknownConditionsHaveNoPhenomenonRow() {
        for(code in listOf(0,1,null,999))assertTrue(WeatherPolicy.currentPhenomena(snap().copy(code=code),now).isEmpty())
    }
    @Test fun currentRainIsShownButFutureRainIsNotAnExistingPhenomenon() {
        assertEquals(listOf("أمطار"),WeatherPolicy.currentPhenomena(snap().copy(code=63),now))
        assertTrue(WeatherPolicy.currentPhenomena(snap(hour(now+3600000,code=95,rain=1.0,prob=100.0)),now).isEmpty())
    }
    @Test fun currentFogSnowAndThunderAreShown() {
        for(code in listOf(3,45,71,95,99))assertEquals(listOf(WeatherPolicy.description(code)),WeatherPolicy.currentPhenomena(snap().copy(code=code),now))
    }
    @Test fun expiredOrFutureConditionsAreHiddenEvenWithRecentFetch() {
        assertTrue(WeatherPolicy.currentPhenomena(snap().copy(code=63,currentAt=now-91*60000),now).isEmpty())
        assertTrue(WeatherPolicy.currentPhenomena(snap().copy(code=63,currentAt=now+6*60000),now).isEmpty())
        assertTrue(WeatherPolicy.currentPhenomena(snap(fetched=now-91*60000).copy(code=63),now).isEmpty())
    }
    @Test fun currentExtremeWindAndTemperatureAppearWithoutForecast() {
        assertEquals(listOf("رياح قوية","حرارة مرتفعة"),WeatherPolicy.currentPhenomena(snap().copy(wind=50.0,temperature=40.0),now))
        assertEquals(listOf("برودة شديدة"),WeatherPolicy.currentPhenomena(snap().copy(temperature=3.0),now))
        assertTrue(WeatherPolicy.currentPhenomena(snap().copy(wind=null,temperature=null,code=null),now).isEmpty())
    }
    @Test fun rainRequiresPrecipitationAndHighProbabilityOrRainCode() {
        assertTrue(WeatherRisk.RAIN in risks(hour(prob=60.0,rain=0.2)))
        assertTrue(WeatherRisk.RAIN in risks(hour(prob=null,rain=0.5,code=61)))
    }
    @Test fun lowProbabilityAndNoRainCannotCreateRainAlert() {
        assertFalse(WeatherRisk.RAIN in risks(hour(prob=50.0,rain=0.2)))
        assertFalse(WeatherRisk.RAIN in risks(hour(prob=90.0,rain=0.0)))
    }
    @Test fun missingTemperatureAndVisibilityAreNotZeroColdOrFog() {
        assertTrue(risks(hour(temp=null,prob=null,rain=null,code=null,gust=null,visibility=null)).isEmpty())
    }
    @Test fun repeatedStormHoursProduceOneEarliestSignal() {
        val signals=WeatherPolicy.evaluate(snap(hour(now+3600000,code=95),hour(now,code=95)),now)
        assertEquals(1,signals.count {it.risk==WeatherRisk.THUNDER});assertEquals(now,signals.first().time)
    }
    @Test fun windowRejectsOldAndDistantForecastHours() {
        assertTrue(risks(hour(now-7200000,temp=45.0),hour(now+7*3600000,temp=45.0)).isEmpty())
        assertTrue(WeatherRisk.HEAT in risks(hour(now-1800000,temp=40.0)))
    }
    @Test fun staleDataCannotNotify() {
        assertTrue(WeatherPolicy.evaluate(snap(hour(code=95),fetched=now-91*60000),now).isEmpty())
    }
    @Test fun FutureFetchTimestampCannotMasqueradeAsFresh() {
        assertFalse(snap(hour(),fetched=now+6*60000).fresh(now))
    }
    @Test fun cooldownAllowsSixHoursAndRejectsRepeats() {
        assertTrue(WeatherPolicy.mayNotify(0,now));assertFalse(WeatherPolicy.mayNotify(now-60000,now))
        assertTrue(WeatherPolicy.mayNotify(now-6*3600000,now))
    }
    @Test fun locationRejectsInvalidAccuracyAgeAndCoordinates() {
        assertTrue(WeatherPolicy.validPosition(18.2,42.5,12f,1000))
        assertFalse(WeatherPolicy.validPosition(Double.NaN,42.5,12f,0))
        assertFalse(WeatherPolicy.validPosition(100.0,42.5,12f,0))
        assertFalse(WeatherPolicy.validPosition(18.2,42.5,0f,0))
        assertFalse(WeatherPolicy.validPosition(18.2,42.5,12f,700000))
    }
    @Test fun positionKeyIsLocaleIndependent() {
        val old=Locale.getDefault()
        try {Locale.setDefault(Locale.forLanguageTag("ar"));assertEquals("18.22,42.50",WeatherPosition(18.22,42.5,10f,now).key)}finally {Locale.setDefault(old)}
    }
    @Test fun jsonNullsRemainUnknownInsteadOfZero() {
        val o=json();o.getJSONObject("current").put("temperature_2m",JSONObject.NULL)
        o.getJSONObject("hourly").getJSONArray("temperature_2m").put(0,JSONObject.NULL)
        val parsed=WeatherJson.parse(o.toString(),now,"p")
        assertNull(parsed.temperature);assertNull(parsed.hours[0].temperature)
        assertFalse(WeatherRisk.COLD in WeatherPolicy.evaluate(parsed,now).map {it.risk})
    }
    @Test fun missingHourlyTimeIsSkippedWithoutInventingEpoch() {
        val o=json();o.getJSONObject("hourly").getJSONArray("time").put(1,JSONObject.NULL)
        assertEquals(1,WeatherJson.parse(o.toString(),now,"p").hours.size)
    }
    @Test(expected=IllegalArgumentException::class) fun apiErrorRejected() {WeatherJson.parse("{\"error\":true}",now,"p")}
    @Test(expected=IllegalArgumentException::class) fun emptyHoursRejected() {
        val o=json();o.getJSONObject("hourly").put("time",org.json.JSONArray());WeatherJson.parse(o.toString(),now,"p")
    }
    @Test fun impossibleValuesBecomeUnknown() {
        val o=json();o.getJSONObject("current").put("temperature_2m",200).put("relative_humidity_2m",120)
        val parsed=WeatherJson.parse(o.toString(),now,"p");assertNull(parsed.temperature);assertNull(parsed.humidity)
    }
    @Test fun liveProviderFixtureParsesCurrentAndForecastWithoutSyntheticNumbers() {
        val raw=javaClass.getResource("/weather_sample.json")!!.readText()
        val data=WeatherJson.parse(raw,now,"p");assertEquals(48,data.hours.size);assertNotNull(data.temperature)
        assertTrue(data.hours.zipWithNext().all {it.first.time<it.second.time})
    }
    @Test fun snowAndColdCanCoexist() {val r=risks(hour(temp=2.0,code=75));assertTrue(r.containsAll(listOf(WeatherRisk.SNOW,WeatherRisk.COLD)))}
    @Test fun windAlertUsesGustThreshold() {
        assertFalse(WeatherRisk.WIND in risks(hour(gust=49.0)));assertTrue(WeatherRisk.WIND in risks(hour(gust=50.0)))
    }
    @Test fun freshnessBoundaryIncludesNinetyMinutes() {
        assertTrue(snap(hour(),fetched=now-90*60000).fresh(now));assertFalse(snap(hour(),fetched=now-90*60000-1).fresh(now))
    }
    @Test fun preciseLocationIsRequiredByInitialSetup() {
        assertFalse(RequiredPermissions(true,true,false).ready)
        assertTrue(RequiredPermissions(true,true,true).ready)
    }
    @Test(expected=IllegalArgumentException::class) fun excessiveHourCountRejected() {
        val o=json();o.getJSONObject("hourly").put("time",org.json.JSONArray((1..401).toList()));WeatherJson.parse(o.toString(),now,"p")
    }
}
