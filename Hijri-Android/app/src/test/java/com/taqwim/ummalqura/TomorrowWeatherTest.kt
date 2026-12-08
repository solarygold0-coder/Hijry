package com.taqwim.ummalqura

import com.taqwim.ummalqura.weather.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class TomorrowWeatherTest {
    private val zone=ZoneId.of("Asia/Riyadh")
    private val day=LocalDate.of(2026,10,24)
    private fun time(date: LocalDate=day,hour: Int=18,minute: Int=0,z: ZoneId=zone)=date.atTime(hour,minute).atZone(z).toInstant().toEpochMilli()
    private val now=time()
    private fun hour(date: LocalDate=day.plusDays(1),h: Int=12,code: Int?=0,gust: Double?=10.0,visibility: Double?=10000.0)=WeatherHour(time(date,h),20.0,0.0,0.0,code,gust,visibility)
    private fun snapshot(hours: List<WeatherHour> = listOf(hour()),code: Int?=0)=WeatherSnapshot(now,now,"p",20.0,20.0,50.0,10.0,0,28.0,15.0,hours,
        listOf(WeatherDay(day,15.0,28.0,0,0.0),WeatherDay(day.plusDays(1),12.0,27.0,code,50.0),WeatherDay(day.plusDays(2),10.0,25.0,0,0.0)),zone.id)
    @Test fun tomorrowIncludesLateEveningOutsideSixHourWindow() {
        val w=snapshot(listOf(hour(h=23,code=63)),63)
        assertTrue(WeatherPolicy.evaluate(w,now).isEmpty())
        val forecast=WeatherForecast.tomorrow(w,now)!!
        assertEquals(WeatherSymbol.RAIN,forecast.condition.symbol)
        assertTrue(forecast.signals.any {it.risk==WeatherRisk.RAIN})
        assertEquals(day.plusDays(1),forecast.day.date)
    }
    @Test fun todayRainDoesNotBecomeTomorrowsRain() {
        val w=snapshot(listOf(hour(date=day,h=20,code=63),hour()))
        assertFalse(WeatherForecast.tomorrow(w,now)!!.signals.any {it.risk==WeatherRisk.RAIN})
        assertEquals(WeatherSymbol.SUN,WeatherForecast.tomorrow(w,now)!!.condition.symbol)
    }
    @Test fun dailyNotificationWaitsForConfiguredTime() {
        assertNull(WeatherForecast.due(snapshot().copy(fetchedAt=time(hour=17,minute=59)),time(hour=17,minute=59),1080,null))
        assertNotNull(WeatherForecast.due(snapshot(),now,1080,null))
    }
    @Test fun alreadyDeliveredTargetDateDoesNotRepeat() {
        assertNull(WeatherForecast.due(snapshot(),now,1080,day.plusDays(1).toString()))
        assertNotNull(WeatherForecast.due(snapshot(),now,1080,day.toString()))
    }
    @Test fun midnightSelectsNextCivilDateInsteadOfArraySecondElement() {
        val midnight=time(day.plusDays(1),0)
        val w=snapshot().copy(fetchedAt=midnight,currentAt=midnight)
        assertEquals(day.plusDays(2),WeatherForecast.tomorrow(w,midnight)!!.day.date)
        assertNull(WeatherForecast.due(w,midnight,1080,null))
    }
    @Test fun locationTimezoneControlsTomorrowWhenUtcIsPreviousDate() {
        val instant=time(day,1)
        assertEquals(day.minusDays(1),Instant.ofEpochMilli(instant).atZone(ZoneOffset.UTC).toLocalDate())
        assertEquals(day.plusDays(1),WeatherForecast.tomorrow(snapshot().copy(fetchedAt=instant,currentAt=instant),instant)!!.day.date)
    }
    @Test fun daylightSavingDayIncludesAllActualLocalHours() {
        val z=ZoneId.of("Europe/Berlin");val date=LocalDate.of(2027,3,27);val t=time(date,18,z=z)
        val last=time(date.plusDays(1),23,z=z)
        val w=snapshot().copy(fetchedAt=t,currentAt=t,zoneId=z.id,
            days=listOf(WeatherDay(date.plusDays(1),2.0,10.0,71,null)),hours=listOf(WeatherHour(last,3.0,null,null,71,null,null)))
        assertTrue(WeatherForecast.tomorrow(w,t)!!.signals.any {it.risk==WeatherRisk.SNOW})
    }
    @Test fun staleForecastIsNeverSentOrDisplayedAsTomorrow() {
        assertNull(WeatherForecast.tomorrow(snapshot().copy(fetchedAt=now-91*60000),now))
    }
    @Test fun missingTemperatureDoesNotInventZeroDegrees() {
        assertNull(WeatherForecast.tomorrow(snapshot().copy(days=listOf(WeatherDay(day.plusDays(1),null,25.0,61,null))),now))
    }
    @Test fun missingCodeDoesNotInventClearWeather() {
        assertEquals(WeatherSymbol.UNKNOWN,WeatherForecast.tomorrow(snapshot(code=null),now)!!.condition.symbol)
    }
    @Test fun dustAndWindAloneCannotAssertSandstorm() {
        assertFalse(WeatherForecast.sandstorm(null,80.0,100.0))
        assertFalse(WeatherForecast.sandstorm(600.0,80.0,null))
        assertFalse(WeatherForecast.sandstorm(600.0,20.0,500.0))
        assertFalse(WeatherForecast.sandstorm(600.0,80.0,3000.0))
        assertEquals(WeatherSymbol.DUST,WeatherForecast.condition(0,150.0).symbol)
        assertEquals("غبار محتمل",WeatherForecast.condition(0,150.0).title)
    }
    @Test fun coincidentDustWindAndPoorVisibilityProduceStormIndicator() {
        val h=hour(h=12,gust=60.0,visibility=500.0)
        val w=snapshot(listOf(h)).copy(dust=listOf(WeatherDust(h.time,600.0)))
        assertTrue(WeatherForecast.tomorrow(w,now)!!.signals.any {it.risk==WeatherRisk.SANDSTORM})
        assertEquals("مؤشرات عاصفة رملية",WeatherForecast.tomorrow(w,now)!!.condition.title)
    }
    @Test fun unrelatedDailyMaximaCannotCreateSandstorm() {
        val a=hour(h=9,gust=10.0,visibility=500.0);val b=hour(h=17,gust=80.0,visibility=10000.0)
        val w=snapshot(listOf(a,b)).copy(dust=listOf(WeatherDust(a.time,600.0),WeatherDust(b.time,600.0)))
        assertFalse(WeatherForecast.tomorrow(w,now)!!.signals.any {it.risk==WeatherRisk.SANDSTORM})
    }
    @Test fun dustReadingsOlderThanThreeHoursAreNotReused() {
        val h=hour(h=12)
        assertNull(WeatherForecast.dustAt(snapshot().copy(dust=listOf(WeatherDust(h.time-3*3600000,600.0))),h.time))
    }
    @Test fun invalidAndNullAirDataCannotCreateDust() {
        val raw="""{"hourly":{"time":[1792857600,1792861200,1792864800],"dust":[null,-1,120]}}"""
        assertEquals(listOf(120.0),WeatherAirJson.attach(snapshot(),raw).dust.map {it.amount})
        assertTrue(WeatherAirJson.attach(snapshot(),"{\"error\":true}").dust.isEmpty())
    }
    @Test fun optionalAirFailurePreservesWeatherForecast() {
        val w=WeatherAirJson.attach(snapshot(code=71),null)
        assertEquals(WeatherSymbol.SNOW,WeatherForecast.tomorrow(w,now)!!.condition.symbol)
    }
    @Test fun rainCodeAndDrizzleNotifyEvenWhenPrecipitationFieldIsMissing() {
        for(code in listOf(51,61,80)) {
            val h=hour(date=day,h=19,code=code).copy(precipitation=null,probability=null)
            assertTrue(WeatherPolicy.evaluate(snapshot(listOf(h)),now).any {it.risk==WeatherRisk.RAIN})
        }
    }
    @Test fun currentConditionUsesRainSnowAndThunderSymbols() {
        assertEquals(WeatherSymbol.RAIN,WeatherForecast.current(snapshot().copy(code=63),now).symbol)
        assertEquals(WeatherSymbol.SNOW,WeatherForecast.current(snapshot().copy(code=71),now).symbol)
        assertEquals(WeatherSymbol.THUNDER,WeatherForecast.current(snapshot().copy(code=95),now).symbol)
        assertEquals(WeatherSymbol.UNKNOWN,WeatherForecast.current(snapshot().copy(currentAt=now-91*60000),now).symbol)
    }
    @Test fun liveThreeDayApiFixtureParsesTomorrowAndDust() {
        val raw=javaClass.getResource("/weather53_forecast.json")!!.readText()
        val air=javaClass.getResource("/weather53_air.json")!!.readText()
        val t=org.json.JSONObject(raw).getJSONObject("current").getLong("time")*1000
        val w=WeatherAirJson.attach(WeatherJson.parse(raw,t,"p"),air)
        assertEquals(3,w.days.size);assertEquals(72,w.hours.size);assertTrue(w.dust.isNotEmpty())
        assertNotNull(WeatherForecast.tomorrow(w,t))
        assertTrue(w.days.all {it.minimum!=null && it.maximum!=null})
    }
}
