package com.taqwim.ummalqura
import com.taqwim.ummalqura.weather.*
import org.junit.Test
import org.junit.Assert.*
import java.time.*
class WeatherDayBoundaryTest {
 private val fetched=Instant.parse("2026-11-10T20:30:00Z").toEpochMilli()
 private fun model()=WeatherSnapshot(fetched,fetched,"24.70,46.70",25.0,null,null,null,0,30.0,20.0,emptyList(),
  listOf(WeatherDay(LocalDate.of(2026,11,10),20.0,30.0,0,0.0),WeatherDay(LocalDate.of(2026,11,11),22.0,33.0,0,0.0)))
 @Test fun freshCacheUsesTodayBeforeMidnight() {assertEquals(30.0,WeatherForecast.today(model(),fetched)!!.maximum!!,0.0)}
 @Test fun midnightChangesDailyTemperaturesWithoutWaitingForFetch() {
  val today=WeatherForecast.today(model(),fetched+60*60_000L)!!
  assertEquals(LocalDate.of(2026,11,11),today.date);assertEquals(33.0,today.maximum!!,0.0);assertEquals(22.0,today.minimum!!,0.0)
 }
 @Test fun daySelectionUsesForecastLocationTimeZone() {
  assertEquals(30.0,WeatherForecast.today(model().copy(zoneId="UTC"),fetched+60*60_000L)!!.maximum!!,0.0)
 }
 @Test fun missingDayCannotFallBackToYesterday() {assertNull(WeatherForecast.today(model().copy(days=model().days.take(1)),fetched+60*60_000L))}
 @Test fun staleCacheCannotDisplayTodaysValues() {assertNull(WeatherForecast.today(model(),fetched+91*60_000L))}
}
