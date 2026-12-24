package com.romit.liveboardtutor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.server.BridgeService
import com.romit.liveboardtutor.ui.TutorScreen
import com.romit.liveboardtutor.ui.theme.LiveBoardTheme

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Bridge runs cleanly regardless of notification permission outcome.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as LiveBoardApp
        requestNotificationPermissionIfNeeded()
        runCatching { BridgeService.start(this, app.preferences.port) }

        setContent {
            val themeMode by app.themeMode.collectAsStateWithLifecycle()
            val tutorState by app.tutorController.uiState.collectAsStateWithLifecycle()
            val bridgeStatus by app.bridgeStatus.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(tutorState.isPlaying) {
                if (tutorState.isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LiveBoardTheme(darkTheme = darkTheme) {
                TutorScreen(
                    uiState = tutorState,
                    bridgeStatus = bridgeStatus,
                    themeMode = themeMode,
                    autoPlayOnDraw = app.preferences.autoPlayOnDraw,
                    repository = app.lessonRepository,
                    controller = app.tutorController,
                    onCycleTheme = { app.cycleThemeMode() },
                    onSetAutoPlayOnDraw = { app.preferences.autoPlayOnDraw = it },
                    onStartBridge = { port -> BridgeService.start(this, port) },
                    onRestartBridge = { port -> BridgeService.restart(this, port) },
                    onStopBridge = { BridgeService.stop(this) },
                )
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
