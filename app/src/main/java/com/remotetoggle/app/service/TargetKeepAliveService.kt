package com.remotetoggle.app.service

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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.remotetoggle.app.MainActivity
import com.remotetoggle.app.R
import com.remotetoggle.app.RemoteToggleApp
import com.remotetoggle.app.data.model.CommandStatus
import com.remotetoggle.app.data.model.RemoteCommand
import com.remotetoggle.app.system.RingtoneAlarmManager
import com.remotetoggle.app.system.SettingsExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections

class TargetKeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var executor: SettingsExecutor
    private var removePresence: (() -> Unit)? = null
    private var removeCommandListener: (() -> Unit)? = null
    private var heartbeatJob: Job? = null
    private val processedCommandIds = Collections.synchronizedSet(mutableSetOf<String>())
    private var activeDeviceId: String = ""

    override fun onCreate() {
        super.onCreate()
        executor = SettingsExecutor(this)
        createNotificationChannel()
        RingtoneAlarmManager.setStateListener { ringing ->
            val label = if (ringing) {
                "Emergency Ring Active — Tap Stop Ringing"
            } else {
                "Connected & Listening · ID: $activeDeviceId"
            }
            updateNotification(label, showStopRinging = ringing)
            if (activeDeviceId.isNotBlank()) {
                val app = application as RemoteToggleApp
                serviceScope.launch {
                    val status = SettingsExecutor.collectDeviceStatus(
                        this@TargetKeepAliveService,
                        online = true
                    )
                    app.firebaseRepository.publishStatus(activeDeviceId, status)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopGracefully()
                return START_NOT_STICKY
            }
            ACTION_STOP_RINGING -> {
                RingtoneAlarmManager.stopRinging(this)
                return START_STICKY
            }
        }

        startForegroundCompat(buildNotification("Starting remote listener...", showStopRinging = false))
        startListening()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startListening() {
        if (heartbeatJob?.isActive == true) return

        val app = application as RemoteToggleApp
        serviceScope.launch {
            val creds = app.preferencesRepository.ensureTargetCredentials()
            activeDeviceId = creds.deviceId

            if (!app.firebaseRepository.isConfigured) {
                updateNotification("Waiting for Firebase config (google-services.json)", showStopRinging = false)
                return@launch
            }

            updateNotification(
                "Connected & Listening · ID: ${creds.deviceId}",
                showStopRinging = RingtoneAlarmManager.isRinging.value
            )

            removePresence?.invoke()
            removePresence = app.firebaseRepository.attachPresence(creds.deviceId) {
                SettingsExecutor.collectDeviceStatus(this@TargetKeepAliveService, online = true)
            }

            removeCommandListener?.invoke()
            removeCommandListener = app.firebaseRepository.listenForPendingCommands(creds.deviceId) { cmd ->
                handleIncomingCommand(creds.deviceId, cmd)
            }

            heartbeatJob = serviceScope.launch {
                while (isActive) {
                    val status = SettingsExecutor.collectDeviceStatus(
                        this@TargetKeepAliveService,
                        online = true
                    )
                    app.firebaseRepository.publishStatus(creds.deviceId, status)
                    delay(HEARTBEAT_INTERVAL_MS)
                }
            }
        }
    }

    private fun handleIncomingCommand(deviceId: String, command: RemoteCommand) {
        if (command.id.isBlank() || !processedCommandIds.add(command.id)) return
        val app = application as RemoteToggleApp

        serviceScope.launch {
            val currentPin = app.preferencesRepository.getPreferences().targetPin
            if (currentPin.isBlank() || command.pin.trim() != currentPin.trim()) {
                app.firebaseRepository.updateCommandResult(
                    deviceId = deviceId,
                    commandId = command.id,
                    status = CommandStatus.FAILED,
                    reason = "Invalid PIN"
                )
                return@launch
            }

            app.firebaseRepository.updateCommandResult(
                deviceId = deviceId,
                commandId = command.id,
                status = CommandStatus.EXECUTING
            )

            Log.i(TAG, "Executing command: ${command.action}=${command.value}")
            val result = executor.execute(command)

            app.firebaseRepository.updateCommandResult(
                deviceId = deviceId,
                commandId = command.id,
                status = if (result.success) CommandStatus.EXECUTED else CommandStatus.FAILED,
                reason = if (result.success) "" else result.message
            )

            // Report updated device state immediately after execution
            delay(350)
            val updatedStatus = SettingsExecutor.collectDeviceStatus(
                this@TargetKeepAliveService,
                online = true
            )
            app.firebaseRepository.publishStatus(deviceId, updatedStatus)
        }
    }

    private fun stopGracefully() {
        val app = application as RemoteToggleApp
        val idToMark = activeDeviceId
        RingtoneAlarmManager.stopRinging(this)
        heartbeatJob?.cancel()
        removeCommandListener?.invoke()
        removePresence?.invoke()
        if (idToMark.isNotBlank()) {
            serviceScope.launch {
                app.firebaseRepository.markOffline(idToMark)
                stopSelf()
            }
        } else {
            stopSelf()
        }
    }

    override fun onDestroy() {
        RingtoneAlarmManager.setStateListener(null)
        RingtoneAlarmManager.stopRinging(this)
        heartbeatJob?.cancel()
        removeCommandListener?.invoke()
        removePresence?.invoke()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(contentText: String, showStopRinging: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(contentText, showStopRinging))
    }

    private fun buildNotification(contentText: String, showStopRinging: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RemoteToggle Target Mode")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setOngoing(true)
            .setPriority(if (showStopRinging) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)

        if (showStopRinging) {
            val stopIntent = Intent(this, TargetKeepAliveService::class.java).apply {
                action = ACTION_STOP_RINGING
            }
            val stopPendingIntent = PendingIntent.getService(
                this,
                1,
                stopIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop Ringing",
                stopPendingIntent
            )
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "TargetKeepAliveService"
        private const val CHANNEL_ID = "remotetoggle_target_channel"
        private const val NOTIFICATION_ID = 4041
        private const val HEARTBEAT_INTERVAL_MS = 60_000L

        const val ACTION_START = "com.remotetoggle.app.action.START_TARGET"
        const val ACTION_STOP = "com.remotetoggle.app.action.STOP_TARGET"
        const val ACTION_STOP_RINGING = "com.remotetoggle.app.action.STOP_RINGING"

        fun start(context: Context) {
            val intent = Intent(context, TargetKeepAliveService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TargetKeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
