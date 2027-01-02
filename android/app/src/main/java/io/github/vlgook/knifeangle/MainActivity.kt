package io.github.vlgook.knifeangle

import android.app.Application
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.AndroidViewModel

/** Переживає перестворення екрана: зміна теми чи шрифту не скидає вимір і відповідь «Пізніше». */
class AppState(app: Application) : AndroidViewModel(app) {
    val meter = Meter(app)
    val updater = Updater(app).also { it.check() }
}

class MainActivity : ComponentActivity() {
    private val state: AppState by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            AppTheme {
                val measuring = state.meter.measuring
                // горизонтально лише тоді, коли телефон стоїть ребром на точилці
                LaunchedEffect(measuring) {
                    requestedOrientation = if (measuring) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                MeterScreen(state.meter)
                UpdateDialog(state.updater, state.meter)
            }
        }
    }

    override fun onResume() { super.onResume(); state.meter.start() }
    override fun onPause() { state.meter.stop(); super.onPause() }
}
