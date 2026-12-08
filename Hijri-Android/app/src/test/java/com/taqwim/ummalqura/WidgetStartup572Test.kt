package com.taqwim.ummalqura

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,31])
class WidgetStartup572Test {
    @Test fun firstUpdateUsesDeliveredIdsEvenBeforeLauncherListsThem() {
        val c: Context = RuntimeEnvironment.getApplication()
        val manager=AppWidgetManager.getInstance(c)
        val shadow=Shadows.shadowOf(manager)
        val id=shadow.createWidget(HijriWidgetProvider::class.java,R.layout.widget_hijri)
        HijriWidgetProvider().onUpdate(c,manager,intArrayOf(id))
        val view=shadow.getViewFor(id)
        assertTrue(view.findViewById<TextView>(R.id.widget_hijri_date).text.isNotBlank())
        assertTrue(view.findViewById<TextView>(R.id.widget_gregorian_date).text.isNotBlank())
        assertTrue(WidgetPinning.request(c).contains("already") || WidgetPinning.request(c).contains("موجود"))
    }
    @Test fun bothBackgroundModesInflateAsRemoteViews() {
        val c: Context = RuntimeEnvironment.getApplication()
        for(dark in listOf(false,true)) {
            val options=WidgetOptions(setOf(WidgetField.HIJRI),darkBackground=dark)
            val view=HijriWidgetProvider.createViews(c,options,mapOf(WidgetField.HIJRI to "1448 test")).apply(c,FrameLayout(c))
            assertEquals("1448 test",view.findViewById<TextView>(R.id.widget_hijri_date).text.toString())
        }
    }
}
