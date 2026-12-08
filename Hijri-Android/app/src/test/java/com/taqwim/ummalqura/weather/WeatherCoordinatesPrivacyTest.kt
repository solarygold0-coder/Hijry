package com.taqwim.ummalqura.weather
import org.junit.Assert.*
import org.junit.Test
class WeatherCoordinatesPrivacyTest {
    private fun at(lat: Double,lon: Double)=WeatherPosition(lat,lon,10f,0L)
    @Test fun outboundCoordinatesAreRoundedToAboutOneKilometre() {
        assertEquals("latitude=18.22&longitude=42.51",WeatherRepository.apiCoordinates(at(18.216437,42.505318)))
    }
    @Test fun outboundCoordinatesMatchTheCacheKey() {
        val p=at(24.713612,46.675296)
        assertEquals("latitude=${p.key.substringBefore(',')}&longitude=${p.key.substringAfter(',')}",WeatherRepository.apiCoordinates(p))
    }
    @Test fun southernAndWesternCoordinatesKeepTheirSignAndUseDotDecimals() {
        assertEquals("latitude=-33.87&longitude=-70.65",WeatherRepository.apiCoordinates(at(-33.868820,-70.650012)))
    }
}
