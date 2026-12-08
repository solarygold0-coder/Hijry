package com.taqwim.ummalqura.weather

import com.taqwim.ummalqura.AppLanguage
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.*
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import android.os.CancellationSignal
import kotlinx.coroutines.*
import kotlin.coroutines.resume

object PreciseWeatherLocation {
    fun fine(c: Context)=ContextCompat.checkSelfPermission(c,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
    fun allowed(c: Context)=fine(c) || ContextCompat.checkSelfPermission(c,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
    fun enabled(c: Context)=LocationManagerCompat.isLocationEnabled(c.getSystemService(LocationManager::class.java))
    suspend fun capture(c: Context): WeatherPosition? {
        if(!allowed(c) || !enabled(c))return null
        val manager=c.getSystemService(LocationManager::class.java)
        val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER).filter {
            (it!=LocationManager.GPS_PROVIDER || fine(c)) && runCatching {manager.isProviderEnabled(it)}.getOrDefault(false)
        }
        if(providers.isEmpty())return null
        var best: Location?=null
        withTimeoutOrNull(25_000L) {
            suspendCancellableCoroutine<Unit> {cont->
                val signals=providers.map {CancellationSignal()};var returned=0
                cont.invokeOnCancellation {signals.forEach {it.cancel()}}
                providers.forEachIndexed {index,provider->
                    fun result(location: Location?) {
                        if(!cont.isActive)return
                        returned++
                        if(location!=null) {
                            val age=(SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos)/1_000_000L
                            if(WeatherPolicy.validPosition(location.latitude,location.longitude,location.accuracy,age) && age<=120_000 &&
                                (best==null || location.accuracy<best!!.accuracy))best=location
                        }
                        if(best?.accuracy?.let {it<=75}==true || returned==providers.size) {
                            signals.forEach {it.cancel()};if(cont.isActive)cont.resume(Unit)
                        }
                    }
                    try {
                        if(ContextCompat.checkSelfPermission(c,Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED &&
                            ContextCompat.checkSelfPermission(c,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)result(null)
                        else LocationManagerCompat.getCurrentLocation(manager,provider,signals[index],ContextCompat.getMainExecutor(c)) {result(it)}
                    } catch(_: SecurityException) {result(null)}
                    catch(_: RuntimeException) {result(null)}
                }
            }
        }
        val location=best ?: return null
        val city=city(c,location) ?: "موقعك المحدد"
        return WeatherPosition(location.latitude,location.longitude,location.accuracy,minOf(System.currentTimeMillis(),location.time),city)
    }
    private suspend fun city(c: Context,location: Location): String? {
        if(!Geocoder.isPresent())return null
        val geocoder=Geocoder(c,AppLanguage.locale)
        fun label(address: Address?)=address?.locality ?: address?.subAdminArea ?: address?.adminArea
        return if(Build.VERSION.SDK_INT>=33) withTimeoutOrNull(4000L) {
            suspendCancellableCoroutine {cont->
                runCatching {geocoder.getFromLocation(location.latitude,location.longitude,1,object: Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {if(cont.isActive)cont.resume(label(addresses.firstOrNull()))}
                    override fun onError(errorMessage: String?) {if(cont.isActive)cont.resume(null)}
                })}.onFailure {if(cont.isActive)cont.resume(null)}
            }
        } else withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching {label(geocoder.getFromLocation(location.latitude,location.longitude,1)?.firstOrNull())}.getOrNull()
        }
    }
}
