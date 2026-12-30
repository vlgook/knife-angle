package io.github.vlgook.knifeangle

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    private lateinit var meter: Meter

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        meter = Meter(applicationContext)
        val updater = Updater(applicationContext)
        updater.check()
        setContent {
            AppTheme {
                MeterScreen(meter)
                UpdateDialog(updater)
            }
        }
    }

    override fun onResume() { super.onResume(); meter.start() }
    override fun onPause() { meter.stop(); super.onPause() }
}
