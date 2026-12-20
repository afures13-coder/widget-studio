package com.widgetstudio.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import com.widgetstudio.app.ui.AppRoot
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WidgetStudioTheme
import com.widgetstudio.app.widget.Intents

class MainActivity : ComponentActivity() {
    /** Widget'tan gelen hedef ekran (ör. "weather", "note/3"). */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingRoute.value = intent?.getStringExtra(Intents.EXTRA_ROUTE)
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            WidgetStudioTheme(settings.theme) {
                AppRoot(vm, pendingRoute.value) { pendingRoute.value = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Intents.EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }
}
