package com.taqwim.ummalqura.security

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.util.Locale

/** The weather API endpoints are fixed; no untrusted redirects or arbitrary destinations. */
object WeatherTransport {
    const val MAX_BYTES=2_000_000
    private val hosts=setOf("api.open-meteo.com","air-quality-api.open-meteo.com")
    fun allowed(uri: URI): Boolean = uri.scheme?.lowercase(Locale.ROOT)=="https" &&
        uri.host?.lowercase(Locale.ROOT) in hosts && uri.port in setOf(-1,443) &&
        uri.rawUserInfo==null && uri.rawFragment==null
    fun readBounded(input: InputStream,limit: Int=MAX_BYTES): String {
        require(limit in 1..MAX_BYTES)
        val output=ByteArrayOutputStream(minOf(limit,16_384));val buffer=ByteArray(8192)
        var size=0
        while(true) {
            check(!Thread.currentThread().isInterrupted)
            val count=input.read(buffer,0,minOf(buffer.size,limit-size+1))
            if(count<0)break
            require(size+count<=limit) {"Weather response is too large"}
            output.write(buffer,0,count);size+=count
        }
        return output.toString(Charsets.UTF_8.name())
    }
}
