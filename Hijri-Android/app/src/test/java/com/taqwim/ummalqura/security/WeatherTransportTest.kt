package com.taqwim.ummalqura.security
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.URI

class WeatherTransportTest {
    @Test fun permitsOnlyKnownHttpsDestinations() {
        assertTrue(WeatherTransport.allowed(URI("https://api.open-meteo.com/v1/forecast?latitude=18&longitude=42")))
        assertTrue(WeatherTransport.allowed(URI("https://air-quality-api.open-meteo.com:443/v1/air-quality")))
        assertTrue(WeatherTransport.allowed(URI("HTTPS://API.OPEN-METEO.COM/v1/forecast")))
    }
    @Test fun rejectsCleartextAndHostConfusion() {
        listOf("http://api.open-meteo.com/v1/forecast","https://api.open-meteo.com.evil.test/",
            "https://api.open-meteo.com@evil.test/","https://user@api.open-meteo.com/",
            "https://api.open-meteo.com:444/","https://api.open-meteo.com/#other",
            "https://127.0.0.1/","file:///etc/passwd","//api.open-meteo.com/v1/forecast").forEach {
            assertFalse(it,WeatherTransport.allowed(URI(it)))
        }
    }
    @Test fun exactByteLimitIsAccepted() {
        assertEquals("1234",WeatherTransport.readBounded(ByteArrayInputStream("1234".toByteArray()),4))
    }
    @Test fun declaredUnknownSizeStillCannotExceedLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            WeatherTransport.readBounded(ByteArrayInputStream("12345".toByteArray()),4)
        }
    }
    @Test fun limitCountsUtf8BytesRatherThanCharacters() {
        val text="أب"
        assertEquals(4,text.toByteArray(Charsets.UTF_8).size)
        assertEquals(text,WeatherTransport.readBounded(ByteArrayInputStream(text.toByteArray()),4))
        assertThrows(IllegalArgumentException::class.java) {
            WeatherTransport.readBounded(ByteArrayInputStream(text.toByteArray()),3)
        }
    }
    @Test fun cancelledFetchDoesNotContinueReading() {
        Thread.currentThread().interrupt()
        try {
            assertThrows(IllegalStateException::class.java) {
                WeatherTransport.readBounded(ByteArrayInputStream(byteArrayOf(1)),4)
            }
        } finally {Thread.interrupted()}
    }
}
