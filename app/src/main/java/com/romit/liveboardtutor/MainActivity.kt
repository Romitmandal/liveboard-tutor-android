package com.romit.liveboardtutor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.romit.liveboardtutor.data.BridgePreferences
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

    private val diagramsFolderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
            val app = application as LiveBoardApp
            val label = formatTreeDisplayName(uri)
            app.setDiagramsFolder(uri.toString(), label)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as LiveBoardApp
        requestNotificationPermissionIfNeeded()
        if (app.preferences.bridgeEnabled) {
            runCatching { BridgeService.start(this, app.preferences.port) }
        }

        setContent {
            val themeMode by app.themeMode.collectAsStateWithLifecycle()
            val tutorState by app.tutorController.uiState.collectAsStateWithLifecycle()
            val bridgeStatus by app.bridgeStatus.collectAsStateWithLifecycle()
            val bridgeEnabled by app.bridgeEnabled.collectAsStateWithLifecycle()
            val diagramsFolderUri by app.diagramsFolderUri.collectAsStateWithLifecycle()
            val diagramsFolderLabel by app.diagramsFolderLabel.collectAsStateWithLifecycle()

            val darkTheme = themeMode == ThemeMode.MATTE_SLATE
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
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
                    bridgeEnabled = bridgeEnabled,
                    diagramsFolderUri = diagramsFolderUri,
                    diagramsFolderLabel = diagramsFolderLabel,
                    themeMode = themeMode,
                    autoPlayOnDraw = app.preferences.autoPlayOnDraw,
                    repository = app.lessonRepository,
                    anchorStore = app.diagramAnchorStore,
                    controller = app.tutorController,
                    onCycleTheme = { app.cycleThemeMode() },
                    onSelectTheme = { mode -> app.setThemeMode(mode) },
                    onSetAutoPlayOnDraw = { app.preferences.autoPlayOnDraw = it },
                    onToggleBridge = { enabled ->
                        app.setBridgeEnabledFlag(enabled)
                        if (enabled) {
                            BridgeService.start(this, app.preferences.port)
                        } else {
                            BridgeService.stop(this)
                        }
                    },
                    onRestartBridge = { port ->
                        app.setBridgeEnabledFlag(true)
                        BridgeService.restart(this, port)
                    },
                    onPickDiagramsFolder = {
                        runCatching { diagramsFolderPicker.launch(null) }
                    },
                    onResetDiagramsFolder = {
                        app.diagramsFolderUri.value?.let { oldUri ->
                            runCatching {
                                contentResolver.releasePersistableUriPermission(
                                    Uri.parse(oldUri),
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            }
                        }
                        app.setDiagramsFolder(null, BridgePreferences.DEFAULT_DIAGRAMS_LABEL)
                    },
                )
            }
        }
    }

    private fun formatTreeDisplayName(uri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull().orEmpty()
        val tail = docId.substringAfterLast(':').trim('/').ifBlank { uri.lastPathSegment.orEmpty() }
        return if (tail.isNotBlank()) tail else "Selected folder"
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
