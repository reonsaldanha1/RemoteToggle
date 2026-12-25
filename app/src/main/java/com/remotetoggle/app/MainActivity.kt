package com.remotetoggle.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.remotetoggle.app.data.local.AppPreferences
import com.remotetoggle.app.data.model.AppRole
import com.remotetoggle.app.service.TargetKeepAliveService
import com.remotetoggle.app.system.PermissionHelper
import com.remotetoggle.app.system.RingtoneAlarmManager
import com.remotetoggle.app.ui.screens.ControllerDashboardScreen
import com.remotetoggle.app.ui.screens.RoleSelectorScreen
import com.remotetoggle.app.ui.screens.TargetModeScreen
import com.remotetoggle.app.ui.theme.AmoledColors
import com.remotetoggle.app.ui.theme.RemoteToggleTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Black.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Black.toArgb())
        )

        val app = application as RemoteToggleApp

        setContent {
            RemoteToggleTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AmoledColors.Background)
                        .safeDrawingPadding()
                ) {
                    RemoteToggleRoot(app)
                }
            }
        }
    }
}

@Composable
private fun RemoteToggleRoot(app: RemoteToggleApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferences())
    val isConnected by app.firebaseRepository.observeConnectionState().collectAsState(initial = false)
    val isFirebaseConfigured = remember { app.firebaseRepository.isConfigured }

    var showRoleSelectorOverride by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val currentRole = if (showRoleSelectorOverride) AppRole.UNSET else prefs.role

    when (currentRole) {
        AppRole.UNSET -> {
            RoleSelectorScreen(
                initialRole = prefs.role,
                initialDeviceId = prefs.pairedDeviceId,
                initialPin = prefs.pairedPin,
                isFirebaseConfigured = isFirebaseConfigured,
                onConnectController = { deviceId, pin ->
                    scope.launch {
                        TargetKeepAliveService.stop(context)
                        app.preferencesRepository.savePairedCredentials(deviceId, pin)
                        app.preferencesRepository.setRole(AppRole.CONTROLLER)
                        showRoleSelectorOverride = false
                    }
                },
                onStartTargetMode = {
                    scope.launch {
                        app.preferencesRepository.ensureTargetCredentials()
                        app.preferencesRepository.setRole(AppRole.TARGET)
                        showRoleSelectorOverride = false
                        TargetKeepAliveService.start(context)
                    }
                }
            )
        }

        AppRole.CONTROLLER -> {
            val pairedId = prefs.pairedDeviceId
            val pairedPin = prefs.pairedPin
            val deviceStatus by app.firebaseRepository
                .observeDeviceStatus(pairedId)
                .collectAsState(initial = null)
            val commandHistory by app.firebaseRepository
                .observeCommandHistory(pairedId)
                .collectAsState(initial = emptyList())

            ControllerDashboardScreen(
                deviceId = pairedId,
                deviceStatus = deviceStatus,
                commandHistory = commandHistory,
                isFirebaseConfigured = isFirebaseConfigured,
                onSendCommand = { action, value ->
                    scope.launch {
                        val result = app.firebaseRepository.sendCommand(
                            deviceId = pairedId,
                            pin = pairedPin,
                            action = action,
                            value = value
                        )
                        result.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Failed to send command",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onSwitchRole = { showRoleSelectorOverride = true }
            )
        }

        AppRole.TARGET -> {
            var checklist by remember { mutableStateOf(PermissionHelper.getChecklistState(context)) }
            val isRinging by RingtoneAlarmManager.isRinging.collectAsState()
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(Unit) {
                app.preferencesRepository.ensureTargetCredentials()
                TargetKeepAliveService.start(context)
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        checklist = PermissionHelper.getChecklistState(context)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            TargetModeScreen(
                deviceId = prefs.targetDeviceId,
                pin = prefs.targetPin,
                isConnected = isConnected,
                isFirebaseConfigured = isFirebaseConfigured,
                isEmergencyRinging = isRinging,
                checklist = checklist,
                onStopRinging = { RingtoneAlarmManager.stopRinging(context) },
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !PermissionHelper.isNotificationPermissionGranted(context)
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        runCatching { context.startActivity(PermissionHelper.openAppNotificationSettingsIntent(context)) }
                    }
                },
                onOpenBatteryOptimization = {
                    runCatching {
                        context.startActivity(PermissionHelper.requestIgnoreBatteryOptimizationIntent(context))
                    }
                },
                onOpenAccessibilitySettings = {
                    runCatching {
                        context.startActivity(PermissionHelper.openAccessibilitySettingsIntent())
                    }
                },
                onOpenWriteSettings = {
                    runCatching {
                        context.startActivity(PermissionHelper.openWriteSettingsIntent(context))
                    }
                },
                onOpenDndSettings = {
                    runCatching {
                        context.startActivity(PermissionHelper.openDndAccessSettingsIntent())
                    }
                },
                onRegeneratePin = {
                    scope.launch {
                        app.preferencesRepository.regenerateTargetPin()
                        Toast.makeText(context, "New Pairing PIN generated", Toast.LENGTH_SHORT).show()
                    }
                },
                onSwitchRole = { showRoleSelectorOverride = true }
            )
        }
    }
}
