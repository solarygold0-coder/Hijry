package app.hijry.plus

import android.app.Application
import android.content.Context
import app.hijry.plus.core.UmmAlQura

class HijriPlusApp : Application() {
    val calendar: UmmAlQura by lazy { assets.open("ummalqura.bin").use(UmmAlQura::read) }
    val settings: Settings by lazy { Settings(this) }

    companion object {
        fun of(context: Context): HijriPlusApp = context.applicationContext as HijriPlusApp
    }
}
