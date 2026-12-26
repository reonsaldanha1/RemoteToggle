package com.remotetoggle.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.remotetoggle.app.data.model.CommandAction
import com.remotetoggle.app.data.model.DeviceStatus
import com.remotetoggle.app.data.model.LaunchAppTarget
import com.remotetoggle.app.data.model.RemoteCommand
import com.remotetoggle.app.data.model.RingerPreset
import com.remotetoggle.app.service.QsTileTarget
import com.remotetoggle.app.service.QuickSettingsAccessibilityService
import com.remotetoggle.app.ui.PopupNoteActivity
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class ExecutionResult(
    val success: Boolean,
    val message: String = ""
)

class SettingsExecutor(private val context: Context) {

    suspend fun execute(command: RemoteCommand): ExecutionResult {
        val action = command.actionEnum()
            ?: return ExecutionResult(false, "Unknown action: ${command.action}")

        return when (action) {
            // Connectivity
            CommandAction.WIFI -> toggleWifi(command.value.toBoolean())
            CommandAction.BLUETOOTH -> toggleBluetooth(command.value.toBoolean())
            CommandAction.HOTSPOT -> toggleHotspot(command.value.toBoolean())
            CommandAction.MOBILE_DATA -> toggleMobileData(command.value.toBoolean())
            CommandAction.LOCATION -> toggleLocation(command.value.toBoolean())
            CommandAction.NETWORK_RESET -> performNetworkReset()

            // Audio & Volume
            CommandAction.RINGER_MODE -> setRingerMode(RingerPreset.fromWireName(command.value))
            CommandAction.RING_VOLUME -> setStreamVolume(AudioManager.STREAM_RING, command.value.toIntOrNull() ?: 70, "Ring")
            CommandAction.MEDIA_VOLUME -> setStreamVolume(AudioManager.STREAM_MUSIC, command.value.toIntOrNull() ?: 50, "Media")
            CommandAction.CALL_VOLUME -> setStreamVolume(AudioManager.STREAM_VOICE_CALL, command.value.toIntOrNull() ?: 70, "In-Call")
            CommandAction.ALARM_VOLUME -> setStreamVolume(AudioManager.STREAM_ALARM, command.value.toIntOrNull() ?: 80, "Alarm")
            CommandAction.DND -> setDndMode(command.value.toBoolean())
            CommandAction.EMERGENCY_RING -> {
                val res = RingtoneAlarmManager.startRinging(context)
                res.fold(
                    onSuccess = { ExecutionResult(true, it) },
                    onFailure = { ExecutionResult(false, it.message ?: "Emergency ring failed") }
                )
            }
            CommandAction.STOP_RINGING -> {
                RingtoneAlarmManager.stopRinging(context)
                ExecutionResult(true, "Ringing stopped")
            }

            // Display & Readability
            CommandAction.BRIGHTNESS -> setBrightness(command.value.toIntOrNull() ?: 50)
            CommandAction.AUTO_BRIGHTNESS -> setAutoBrightness(command.value.toBoolean())
            CommandAction.SCREEN_TIMEOUT -> setScreenTimeout(command.value.toIntOrNull() ?: 60_000)
            CommandAction.FONT_SCALE -> setFontScale(command.value.toFloatOrNull() ?: 1.0f)
            CommandAction.AUTO_ROTATE -> setAutoRotate(command.value.toBoolean())
            CommandAction.DARK_MODE -> setDarkMode(command.value.toBoolean())

            // Quick-Help Utilities
            CommandAction.FLASHLIGHT -> setFlashlight(command.value.toBoolean())
            CommandAction.SPEAK_TTS -> {
                val res = TtsSpeaker.speak(context, command.value)
                res.fold(
                    onSuccess = { ExecutionResult(true, it) },
                    onFailure = { ExecutionResult(false, it.message ?: "TTS failed") }
                )
            }
            CommandAction.POPUP_NOTE -> {
                PopupNoteActivity.launch(context, command.value)
                ExecutionResult(true, "Popup note shown")
            }
            CommandAction.LAUNCH_APP -> launchApp(LaunchAppTarget.fromWireName(command.value))
            CommandAction.LOCK_SCREEN -> lockScreen()
        }
    }

    // --- Connectivity ---

    @Suppress("DEPRECATION")
    private suspend fun toggleWifi(enable: Boolean): ExecutionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return try {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val ok = wm.setWifiEnabled(enable)
                if (ok) ExecutionResult(true, "Wi-Fi ${if (enable) "enabled" else "disabled"}")
                else ExecutionResult(false, "WifiManager rejected change")
            } catch (t: Throwable) {
                ExecutionResult(false, t.message ?: "Wi-Fi toggle error")
            }
        }
        return toggleViaAccessibility(QsTileTarget.WIFI, enable)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun toggleBluetooth(enable: Boolean): ExecutionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val adapter = bm?.adapter
                if (adapter != null) {
                    val ok = if (enable) adapter.enable() else adapter.disable()
                    if (ok) {
                        return ExecutionResult(true, "Bluetooth ${if (enable) "enabled" else "disabled"}")
                    }
                }
            } catch (_: Throwable) {
                // Fall through to Accessibility fallback
            }
        }
        return toggleViaAccessibility(QsTileTarget.BLUETOOTH, enable)
    }

    private suspend fun toggleHotspot(enable: Boolean): ExecutionResult =
        toggleViaAccessibility(QsTileTarget.HOTSPOT, enable)

    private suspend fun toggleMobileData(enable: Boolean): ExecutionResult =
        toggleViaAccessibility(QsTileTarget.MOBILE_DATA, enable)

    private suspend fun toggleLocation(enable: Boolean): ExecutionResult {
        if (PermissionHelper.isWriteSecureSettingsGranted(context)) {
            return try {
                val mode = if (enable) {
                    Settings.Secure.LOCATION_MODE_HIGH_ACCURACY
                } else {
                    Settings.Secure.LOCATION_MODE_OFF
                }
                Settings.Secure.putInt(context.contentResolver, Settings.Secure.LOCATION_MODE, mode)
                ExecutionResult(true, "Location ${if (enable) "ON" else "OFF"}")
            } catch (_: Throwable) {
                toggleViaAccessibility(QsTileTarget.LOCATION, enable)
            }
        }
        return toggleViaAccessibility(QsTileTarget.LOCATION, enable)
    }

    private suspend fun performNetworkReset(): ExecutionResult {
        val turnOn = setAirplaneMode(true)
        if (!turnOn.success) return turnOn
        delay(5_000L)
        val turnOff = setAirplaneMode(false)
        return if (turnOff.success) {
            ExecutionResult(true, "Network reset completed")
        } else {
            ExecutionResult(false, "Could not disable Airplane Mode: ${turnOff.message}")
        }
    }

    private suspend fun setAirplaneMode(enable: Boolean): ExecutionResult {
        if (PermissionHelper.isWriteSecureSettingsGranted(context)) {
            return try {
                Settings.Global.putInt(
                    context.contentResolver,
                    Settings.Global.AIRPLANE_MODE_ON,
                    if (enable) 1 else 0
                )
                try {
                    val intent = Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED).apply {
                        putExtra("state", enable)
                    }
                    context.sendBroadcast(intent)
                } catch (_: SecurityException) {
                    // System protected broadcast on non-root Android; Global setting still updates
                }
                ExecutionResult(true, "Airplane Mode ${if (enable) "ON" else "OFF"}")
            } catch (t: Throwable) {
                ExecutionResult(false, t.message ?: "WRITE_SECURE_SETTINGS failed")
            }
        }
        return toggleViaAccessibility(QsTileTarget.AIRPLANE_MODE, enable)
    }

    // --- Audio & Volume ---

    private fun setRingerMode(preset: RingerPreset): ExecutionResult {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (preset == RingerPreset.SILENT && !nm.isNotificationPolicyAccessGranted) {
                return ExecutionResult(false, "DND Access Required")
            }

            if (nm.isNotificationPolicyAccessGranted && preset == RingerPreset.NORMAL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }

            when (preset) {
                RingerPreset.NORMAL -> am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                RingerPreset.VIBRATE -> am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                RingerPreset.SILENT -> am.ringerMode = AudioManager.RINGER_MODE_SILENT
            }
            ExecutionResult(true, "Ringer set to ${preset.label}")
        } catch (_: SecurityException) {
            ExecutionResult(false, "DND Access Required")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "AudioManager error")
        }
    }

    private fun setStreamVolume(streamType: Int, percent: Int, label: String): ExecutionResult {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val clamped = percent.coerceIn(0, 100)

            // If raising Ring volume while in Vibrate/Silent/DND, switch to Normal mode first
            if (streamType == AudioManager.STREAM_RING && clamped > 0) {
                if (nm.isNotificationPolicyAccessGranted &&
                    nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                ) {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                }
                if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                    runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }
                }
            }

            val minVol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { am.getStreamMinVolume(streamType) }.getOrDefault(0)
            } else 0
            val maxVol = am.getStreamMaxVolume(streamType).coerceAtLeast(minVol + 1)
            val targetVol = (minVol + (clamped / 100f * (maxVol - minVol))).roundToInt()
                .coerceIn(minVol, maxVol)
            am.setStreamVolume(streamType, targetVol, AudioManager.FLAG_SHOW_UI)
            val actualPct = ((targetVol - minVol) * 100f / (maxVol - minVol)).roundToInt().coerceIn(0, 100)
            ExecutionResult(true, "$label volume set to $actualPct%")
        } catch (_: SecurityException) {
            ExecutionResult(false, "DND Access Required")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "$label volume error")
        }
    }

    private fun setDndMode(enable: Boolean): ExecutionResult {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            return ExecutionResult(false, "DND Access Required")
        }
        return try {
            nm.setInterruptionFilter(
                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            ExecutionResult(true, "DND ${if (enable) "ON" else "OFF"}")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "DND toggle failed")
        }
    }

    // --- Display & Readability ---

    private fun setBrightness(percent: Int): ExecutionResult {
        if (!Settings.System.canWrite(context)) {
            return ExecutionResult(false, "WRITE_SETTINGS Required")
        }
        return try {
            val clamped = percent.coerceIn(5, 100)
            val brightnessValue = (clamped / 100f * 255f).roundToInt().coerceIn(10, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                brightnessValue
            )
            ExecutionResult(true, "Brightness set to $clamped%")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "Brightness update failed")
        }
    }

    private fun setAutoBrightness(enable: Boolean): ExecutionResult {
        if (!Settings.System.canWrite(context)) {
            return ExecutionResult(false, "WRITE_SETTINGS Required")
        }
        return try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (enable) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            ExecutionResult(true, "Auto-Brightness ${if (enable) "ON" else "OFF"}")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "Auto-brightness failed")
        }
    }

    private fun setScreenTimeout(timeoutMs: Int): ExecutionResult {
        if (!Settings.System.canWrite(context)) {
            return ExecutionResult(false, "WRITE_SETTINGS Required")
        }
        return try {
            val clamped = timeoutMs.coerceIn(15_000, 1_800_000)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_OFF_TIMEOUT,
                clamped
            )
            ExecutionResult(true, "Screen timeout updated")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "Screen timeout failed")
        }
    }

    private fun setFontScale(scale: Float): ExecutionResult {
        if (!Settings.System.canWrite(context)) {
            return ExecutionResult(false, "WRITE_SETTINGS Required")
        }
        return try {
            val clamped = scale.coerceIn(0.85f, 1.35f)
            Settings.System.putFloat(
                context.contentResolver,
                Settings.System.FONT_SCALE,
                clamped
            )
            ExecutionResult(true, "Font scale set to ${clamped}x")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "Font scale failed")
        }
    }

    private suspend fun setAutoRotate(enable: Boolean): ExecutionResult {
        if (Settings.System.canWrite(context)) {
            return try {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    if (enable) 1 else 0
                )
                ExecutionResult(true, "Auto-Rotate ${if (enable) "ON" else "OFF"}")
            } catch (_: Throwable) {
                toggleViaAccessibility(QsTileTarget.AUTO_ROTATE, enable)
            }
        }
        return toggleViaAccessibility(QsTileTarget.AUTO_ROTATE, enable)
    }

    private suspend fun setDarkMode(enable: Boolean): ExecutionResult {
        if (PermissionHelper.isWriteSecureSettingsGranted(context)) {
            return try {
                Settings.Secure.putInt(
                    context.contentResolver,
                    "ui_night_mode",
                    if (enable) 2 else 1
                )
                ExecutionResult(true, "Dark Mode ${if (enable) "ON" else "OFF"}")
            } catch (_: Throwable) {
                toggleViaAccessibility(QsTileTarget.DARK_MODE, enable)
            }
        }
        return toggleViaAccessibility(QsTileTarget.DARK_MODE, enable)
    }

    // --- Quick-Help Utilities ---

    private fun setFlashlight(enable: Boolean): ExecutionResult {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ExecutionResult(false, "No flash hardware")
            cm.setTorchMode(cameraId, enable)
            flashlightEnabledCache = enable
            ExecutionResult(true, "Flashlight ${if (enable) "ON" else "OFF"}")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "Torch failed")
        }
    }

    private fun launchApp(target: LaunchAppTarget?): ExecutionResult {
        if (target == null) return ExecutionResult(false, "Unknown app")
        return try {
            val intent = when (target) {
                LaunchAppTarget.WHATSAPP ->
                    context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                        ?: return ExecutionResult(false, "WhatsApp not installed")
                LaunchAppTarget.PHONE ->
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))
                LaunchAppTarget.YOUTUBE ->
                    context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
                LaunchAppTarget.SETTINGS ->
                    Intent(Settings.ACTION_SETTINGS)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "Opened ${target.label}")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "Launch failed")
        }
    }

    private fun lockScreen(): ExecutionResult {
        val service = QuickSettingsAccessibilityService.getInstance()
            ?: return ExecutionResult(false, "A11y Off")
        val res = service.lockScreen()
        return res.fold(
            onSuccess = { ExecutionResult(true, it) },
            onFailure = { ExecutionResult(false, it.message ?: "Lock screen failed") }
        )
    }

    private suspend fun toggleViaAccessibility(target: QsTileTarget, enable: Boolean): ExecutionResult {
        val service = QuickSettingsAccessibilityService.getInstance()
            ?: return ExecutionResult(false, "A11y Off")

        val result = service.toggleTile(target, enable)
        return result.fold(
            onSuccess = { msg -> ExecutionResult(true, msg) },
            onFailure = { err -> ExecutionResult(false, err.message ?: "Tile click failed") }
        )
    }

    companion object {
        @Volatile
        private var flashlightEnabledCache: Boolean = false

        @SuppressLint("MissingPermission")
        fun collectDeviceStatus(context: Context, online: Boolean): DeviceStatus {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val batteryPercent = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
            val statusInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING ||
                statusInt == BatteryManager.BATTERY_STATUS_FULL

            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val wifiEnabled = runCatching { wm?.isWifiEnabled == true }.getOrDefault(false)

            val hotspotEnabled = runCatching {
                val method = wm?.javaClass?.getDeclaredMethod("isWifiApEnabled")
                method?.isAccessible = true
                method?.invoke(wm) as? Boolean == true
            }.getOrDefault(false)

            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val btEnabled = runCatching { bm?.adapter?.isEnabled == true }.getOrDefault(false)

            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val locationEnabled = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    lm?.isLocationEnabled == true
                } else {
                    @Suppress("DEPRECATION")
                    Settings.Secure.getInt(context.contentResolver, Settings.Secure.LOCATION_MODE, 0) != 0
                }
            }.getOrDefault(false)

            val airplaneOn = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
            }.getOrDefault(false)

            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            val hasCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val mobileDataOn = hasCellular || runCatching {
                Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
            }.getOrDefault(false)

            val wifiInfo: WifiInfo? = if (hasWifi) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        caps?.transportInfo as? WifiInfo ?: wm?.connectionInfo
                    } else {
                        @Suppress("DEPRECATION")
                        wm?.connectionInfo
                    }
                }.getOrNull()
            } else null

            val wifiSsid = wifiInfo?.ssid
                ?.removePrefix("\"")
                ?.removeSuffix("\"")
                ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                .orEmpty()

            val signalStrength = if (hasWifi && wifiInfo != null) {
                val rssi = wifiInfo.rssi
                when {
                    rssi >= -55 -> "Excellent"
                    rssi >= -67 -> "Good"
                    rssi >= -78 -> "Fair"
                    else -> "Weak"
                }
            } else if (hasCellular) {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val levelIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { tm?.signalStrength?.level ?: -1 }.getOrDefault(-1)
                } else -1
                when (levelIdx) {
                    4 -> "Excellent"
                    3 -> "Good"
                    2 -> "Fair"
                    1 -> "Weak"
                    0 -> "Poor"
                    else -> "Active"
                }
            } else {
                ""
            }

            val networkType = when {
                hasWifi -> "Wi-Fi"
                hasCellular -> detectCellularGeneration(context)
                airplaneOn -> "Airplane"
                else -> "None"
            }

            val freeStorageGb = runCatching {
                val stat = StatFs(Environment.getDataDirectory().path)
                val bytes = stat.availableBytes
                ((bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
            }.getOrDefault(0.0)

            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val ringerPreset = when (am?.ringerMode) {
                AudioManager.RINGER_MODE_VIBRATE -> RingerPreset.VIBRATE
                AudioManager.RINGER_MODE_SILENT -> RingerPreset.SILENT
                else -> RingerPreset.NORMAL
            }

            fun volPercent(stream: Int): Int {
                val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { am?.getStreamMinVolume(stream) ?: 0 }.getOrDefault(0)
                } else 0
                val max = (am?.getStreamMaxVolume(stream) ?: 1).coerceAtLeast(min + 1)
                val cur = (am?.getStreamVolume(stream) ?: min).coerceIn(min, max)
                return ((cur - min) * 100f / (max - min)).roundToInt().coerceIn(0, 100)
            }

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val dndOn = runCatching {
                nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            }.getOrDefault(false)

            val rawBrightness = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            }.getOrDefault(128)
            val brightnessPercent = (rawBrightness / 255f * 100f).roundToInt().coerceIn(0, 100)

            val autoBrightness = runCatching {
                Settings.System.getInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            }.getOrDefault(false)

            val screenTimeoutMs = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
            }.getOrDefault(60_000)

            val fontScale = runCatching {
                Settings.System.getFloat(context.contentResolver, Settings.System.FONT_SCALE, 1.0f)
            }.getOrDefault(1.0f)

            val autoRotate = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            }.getOrDefault(false)

            val darkMode = runCatching {
                val secureNight = Settings.Secure.getInt(context.contentResolver, "ui_night_mode", -1)
                if (secureNight == 2) true
                else if (secureNight == 1) false
                else (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }.getOrDefault(false)

            val deviceModel = listOfNotNull(
                Build.MANUFACTURER?.replaceFirstChar { it.uppercase() },
                Build.MODEL
            ).joinToString(" ").ifBlank { "Target Phone" }

            return DeviceStatus(
                online = online,
                deviceName = deviceModel,
                batteryPercent = batteryPercent,
                isCharging = isCharging,
                wifiEnabled = wifiEnabled,
                wifiSsid = wifiSsid,
                mobileDataEnabled = mobileDataOn,
                hotspotEnabled = hotspotEnabled,
                bluetoothEnabled = btEnabled,
                locationEnabled = locationEnabled,
                airplaneModeEnabled = airplaneOn,
                networkType = networkType,
                signalStrength = signalStrength,
                freeStorageGb = freeStorageGb,
                ringerMode = ringerPreset.wireName,
                ringVolumePercent = volPercent(AudioManager.STREAM_RING),
                mediaVolumePercent = volPercent(AudioManager.STREAM_MUSIC),
                callVolumePercent = volPercent(AudioManager.STREAM_VOICE_CALL),
                alarmVolumePercent = volPercent(AudioManager.STREAM_ALARM),
                dndEnabled = dndOn,
                isEmergencyRinging = RingtoneAlarmManager.isRinging.value,
                brightnessPercent = brightnessPercent,
                autoBrightnessEnabled = autoBrightness,
                screenTimeoutMs = screenTimeoutMs,
                fontScale = fontScale,
                autoRotateEnabled = autoRotate,
                darkModeEnabled = darkMode,
                flashlightEnabled = flashlightEnabledCache,
                lastSeen = System.currentTimeMillis()
            )
        }

        @SuppressLint("MissingPermission")
        private fun detectCellularGeneration(context: Context): String {
            val hasPhoneState = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPhoneState) return "Mobile"
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return "Mobile"
            return when (runCatching { tm.dataNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G"
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
                else -> "Mobile"
            }
        }
    }
}
