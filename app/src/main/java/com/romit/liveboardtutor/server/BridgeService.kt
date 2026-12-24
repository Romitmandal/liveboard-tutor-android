package com.romit.liveboardtutor.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.romit.liveboardtutor.LiveBoardApp
import com.romit.liveboardtutor.MainActivity
import com.romit.liveboardtutor.R
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.ServerRunState
import fi.iki.elonen.NanoHTTPD
import java.io.IOException

class BridgeService : Service() {
    private var server: LocalBridgeServer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as LiveBoardApp
        when (intent?.action) {
            ACTION_STOP -> {
                app.setBridgeEnabledFlag(false)
                stopServer(app)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESTART -> {
                val requestedPort = intent.getIntExtra(EXTRA_PORT, app.preferences.port)
                app.preferences.port = requestedPort
                app.setBridgeEnabledFlag(true)
                promoteToForeground(app.preferences.port, "Restarting bridge on :${app.preferences.port}")
                startServer(app, app.preferences.port)
            }
            else -> {
                if (intent == null && !app.preferences.bridgeEnabled) {
                    stopServer(app)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val port = intent?.getIntExtra(EXTRA_PORT, app.preferences.port) ?: app.preferences.port
                app.preferences.port = port
                app.setBridgeEnabledFlag(true)
                promoteToForeground(port, "Bridge ON · http://127.0.0.1:$port")
                if (server == null || server?.listeningPort != port || server?.isAlive != true) {
                    startServer(app, port)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val app = application as LiveBoardApp
        stopServer(app)
        super.onDestroy()
    }

    private fun startServer(app: LiveBoardApp, port: Int) {
        stopServerInternal()
        app.updateBridgeStatus {
            BridgeStatus(
                state = ServerRunState.STARTING,
                host = LocalBridgeServer.LOCAL_HOST,
                port = port,
                requestCount = it.requestCount,
                lastEndpointHit = it.lastEndpointHit,
            )
        }
        try {
            val newServer = LocalBridgeServer(
                port = port,
                controller = app.tutorController,
                repository = app.lessonRepository,
                preferences = app.preferences,
                anchorStore = app.diagramAnchorStore,
                onEndpointHit = { endpoint ->
                    app.updateBridgeStatus { current ->
                        current.copy(
                            lastEndpointHit = endpoint,
                            requestCount = current.requestCount + 1,
                        )
                    }
                },
            )
            newServer.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true)
            server = newServer
            app.updateBridgeStatus {
                BridgeStatus(
                    state = ServerRunState.RUNNING,
                    host = LocalBridgeServer.LOCAL_HOST,
                    port = newServer.listeningPort,
                    errorMessage = null,
                    lastEndpointHit = it.lastEndpointHit,
                    requestCount = it.requestCount,
                )
            }
            updateNotification(newServer.listeningPort, "Listening on http://127.0.0.1:${newServer.listeningPort}")
        } catch (ex: IOException) {
            server = null
            val message = ex.message ?: "Port $port unavailable"
            app.updateBridgeStatus {
                BridgeStatus(
                    state = ServerRunState.ERROR,
                    host = LocalBridgeServer.LOCAL_HOST,
                    port = port,
                    errorMessage = message,
                    lastEndpointHit = it.lastEndpointHit,
                    requestCount = it.requestCount,
                )
            }
            updateNotification(port, "Port :$port error — tap to configure")
        }
    }

    private fun stopServer(app: LiveBoardApp) {
        stopServerInternal()
        app.updateBridgeStatus {
            it.copy(
                state = ServerRunState.STOPPED,
                errorMessage = null,
            )
        }
    }

    private fun stopServerInternal() {
        server?.let { runCatching { it.stop() } }
        server = null
    }

    private fun promoteToForeground(port: Int, text: String) {
        val notification = buildNotification(port, text)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun updateNotification(port: Int, text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(port, text)) }
    }

    private fun buildNotification(port: Int, contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, BridgeService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bridge)
            .setContentTitle("LiveBoard Bridge :$port")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "liveboard_bridge_channel"
        private const val NOTIFICATION_ID = 1085

        const val ACTION_START = "com.romit.liveboardtutor.action.START"
        const val ACTION_STOP = "com.romit.liveboardtutor.action.STOP"
        const val ACTION_RESTART = "com.romit.liveboardtutor.action.RESTART"
        const val EXTRA_PORT = "extra_port"

        fun start(context: Context, port: Int) {
            val intent = Intent(context, BridgeService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun restart(context: Context, port: Int) {
            val intent = Intent(context, BridgeService::class.java).apply {
                action = ACTION_RESTART
                putExtra(EXTRA_PORT, port)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BridgeService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
