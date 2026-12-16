package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.remote.EclipseRemoteManager
import com.example.remote.MaintenanceGate
import com.example.ui.AurisShell
import com.example.ui.AurisViewModel
import com.example.ui.theme.AurisTheme
import com.example.update.InAppUpdater

class MainActivity : ComponentActivity() {
    private val pendingSharedLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        EclipseRemoteManager.init(applicationContext)
        EclipseRemoteManager.refresh(force = true)
        InAppUpdater.checkForUpdates(applicationContext, force = true)
        captureIncomingIntent(intent)

        setContent {
            val vm: AurisViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val incoming = pendingSharedLink.value

            LaunchedEffect(incoming) {
                if (!incoming.isNullOrBlank()) {
                    pendingSharedLink.value = null
                    vm.handleIncomingSharedText(incoming)
                }
            }

            LaunchedEffect(settings.fullScreen, settings.themeId) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                val isLightTheme = settings.themeId == "ice_mist"
                controller.isAppearanceLightStatusBars = isLightTheme
                controller.isAppearanceLightNavigationBars = isLightTheme
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.fullScreen) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }

            AurisTheme(
                themeId = settings.themeId,
                fontStyleId = settings.fontStyleId,
                liquidGlass = settings.liquidGlass,
                reduceMotion = settings.reduceMotion,
                hapticsEnabled = settings.hapticsEnabled,
            ) {
                MaintenanceGate {
                    AurisShell(vm = vm)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        EclipseRemoteManager.refresh()
        InAppUpdater.checkForUpdates(applicationContext, force = false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureIncomingIntent(intent)
    }

    private fun captureIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val extracted = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
        if (!extracted.isNullOrBlank()) {
            pendingSharedLink.value = extracted
        }
    }
}
