package com.example

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.remote.EclipseRemoteManager
import com.example.remote.MaintenanceGate
import com.example.ui.AurisShell
import com.example.ui.AurisViewModel
import com.example.ui.screens.SplashOverlay
import com.example.ui.theme.AurisTheme
import com.example.update.InAppUpdater

class MainActivity : ComponentActivity() {
    private val pendingSharedLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        window.setBackgroundDrawable(ColorDrawable(0xFF09132B.toInt()))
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
                val isLightTheme = false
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

            val splashDurationMs = remember {
                EclipseRemoteManager.getVar("splash_duration_ms", "2150")
                    .trim()
                    .toLongOrNull()
                    ?.coerceIn(1400L, 2600L)
                    ?: 2150L
            }
            val splashTrigger by vm.splashTrigger.collectAsStateWithLifecycle()
            var showSplash by remember {
                val shouldShow = !AurisApp.hasPlayedSplash &&
                    settings.splashAnimationEnabled &&
                    EclipseRemoteManager.isFeatureEnabled("splash_animation_enabled", true)
                AurisApp.hasPlayedSplash = true
                mutableStateOf(shouldShow)
            }
            LaunchedEffect(splashTrigger) {
                if (splashTrigger > 0) {
                    showSplash = true
                }
            }

            AurisTheme(
                themeId = settings.themeId,
                fontStyleId = settings.fontStyleId,
                liquidGlass = settings.liquidGlass,
                reduceMotion = settings.reduceMotion,
                hapticsEnabled = settings.hapticsEnabled,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(com.example.ui.theme.AurisColors.AlyaCanvasGradient),
                ) {
                    MaintenanceGate {
                        AurisShell(vm = vm)
                    }
                    if (showSplash) {
                        key(splashTrigger) {
                            SplashOverlay(
                                durationMs = splashDurationMs,
                                onFinished = { showSplash = false },
                            )
                        }
                    }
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
            Intent.ACTION_VIEW -> intent.dataString ?: intent.data?.toString()
            else -> intent.dataString ?: intent.data?.toString()
        }
        if (!extracted.isNullOrBlank()) {
            pendingSharedLink.value = extracted
        }
    }
}
