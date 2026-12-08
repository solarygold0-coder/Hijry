package com.taqwim.ummalqura.weather
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import com.taqwim.ummalqura.R
object WeatherArtwork {
    fun resource(symbol: WeatherSymbol)=when(symbol) {
        WeatherSymbol.SUN->R.drawable.weather_sun;WeatherSymbol.MOON->R.drawable.weather_moon;WeatherSymbol.CLOUD->R.drawable.weather_cloud
        WeatherSymbol.RAIN->R.drawable.weather_rain;WeatherSymbol.SNOW->R.drawable.weather_snow
        WeatherSymbol.THUNDER->R.drawable.weather_thunder;WeatherSymbol.DUST->R.drawable.weather_dust
        WeatherSymbol.WIND->R.drawable.weather_wind;WeatherSymbol.FOG->R.drawable.weather_fog
        WeatherSymbol.UNKNOWN->R.drawable.weather_unknown
    }
    fun bitmap(context: Context,symbol: WeatherSymbol): Bitmap {
        val bitmap=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
        ContextCompat.getDrawable(context,resource(symbol))?.let {it.setBounds(0,0,96,96);it.draw(Canvas(bitmap))}
        return bitmap
    }
}
