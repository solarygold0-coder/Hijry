package com.taqwim.ummalqura.weather
import org.junit.Assert.*
import org.junit.Test
import java.time.*
class CachedWeatherNoticeTest {
    private val now=Instant.parse("2026-10-28T16:00:00Z").toEpochMilli()
    private fun model(age: Long)=WeatherSnapshot(fetchedAt=now-age,currentAt=now-age,positionKey="18.22,42.50",
        temperature=25.0,feelsLike=null,humidity=null,wind=null,code=61,maximum=30.0,minimum=20.0,
        hours=listOf(WeatherHour(now,25.0,80.0,2.0,61,null,null)),
        days=listOf(WeatherDay(LocalDate.parse("2026-10-29"),20.0,30.0,61,80.0)))
    @Test fun savedForecastCanDeliverWhenPeriodicJobWasDeferred() {
        val w=model(8*3_600_000L)
        assertNull(WeatherForecast.tomorrow(w,now))
        assertNotNull(WeatherForecast.tomorrow(w,now,cachedNotice=true))
    }
    @Test fun cachedModelBeyondTwelveHoursIsRejected() {
        assertNull(WeatherForecast.tomorrow(model(WeatherForecast.NOTICE_MAX_AGE+1),now,cachedNotice=true))
    }
    @Test fun futureFetchTimestampIsRejected() {
        assertFalse(WeatherForecast.usableForNotice(model(-300_001),now))
    }
    @Test fun cacheDoesNotMakeStaleHazardsCurrent() {
        assertTrue(WeatherPolicy.evaluate(model(8*3_600_000L),now).isEmpty())
    }
    @Test fun cachedDeliveryStillDeduplicatesTheTargetDate() {
        val w=model(8*3_600_000L)
        assertNotNull(WeatherForecast.due(w,now,1080,null,cachedNotice=true))
        assertNull(WeatherForecast.due(w,now,1080,"2026-10-29",cachedNotice=true))
    }
    @Test fun cachedForecastMustMatchNextCivilDay() {
        assertNull(WeatherForecast.tomorrow(model(8*3_600_000L).copy(days=emptyList()),now,cachedNotice=true))
    }
}
