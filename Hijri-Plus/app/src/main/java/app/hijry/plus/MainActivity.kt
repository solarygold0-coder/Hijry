package app.hijry.plus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import app.hijry.plus.ui.AppRoot
import app.hijry.plus.widget.TodayWidget
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val today = mutableStateOf(LocalDate.now())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = HijriPlusApp.of(this)
        setContent { AppRoot(app.calendar, app.settings, today) }
    }

    override fun onResume() {
        super.onResume()
        today.value = LocalDate.now()
    }

    override fun onPause() {
        super.onPause()
        // Settings such as the digit style also show on the home-screen widget.
        TodayWidget.refreshAll(this)
    }
}
