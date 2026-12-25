package com.remotetoggle.app.system

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import com.remotetoggle.app.data.model.CommandAction
import com.remotetoggle.app.data.model.DeviceStatus
import com.remotetoggle.app.data.model.RemoteCommand
import com.remotetoggle.app.data.model.RingerPreset
import com.remotetoggle.app.service.QsTileTarget
import com.remotetoggle.app.service.QuickSettingsAccessibilityService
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
            CommandAction.WIFI -> toggleWifi(command.value.toBoolean())
            CommandAction.BLUETOOTH -> toggleBluetooth(command.value.toBoolean())
            CommandAction.HOTSPOT -> toggleHotspot(command.value.toBoolean())
            CommandAction.MOBILE_DATA -> toggleMobileData(command.value.toBoolean())
            CommandAction.NETWORK_RESET -> performNetworkReset()
            CommandAction.RINGER_MODE -> setRingerMode(RingerPreset.fromWireName(command.value))
            CommandAction.BRIGHTNESS -> setBrightness(command.value.toIntOrNull() ?: 50)
        }
    }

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
            } catch (_: SecurityException) {
                // Fall through to Accessibility fallback
            } catch (_: Throwable) {
                // Fall through to Accessibility fallback
            }
        }
        return toggleViaAccessibility(QsTileTarget.BLUETOOTH, enable)
    }

    private suspend fun toggleHotspot(enable: Boolean): ExecutionResult {
        return toggleViaAccessibility(QsTileTarget.HOTSPOT, enable)
    }

    private suspend fun toggleMobileData(enable: Boolean): ExecutionResult {
        return toggleViaAccessibility(QsTileTarget.MOBILE_DATA, enable)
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

    private fun setRingerMode(preset: RingerPreset): ExecutionResult {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (nm.isNotificationPolicyAccessGranted && preset != RingerPreset.VIBRATE) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }

            when (preset) {
                RingerPreset.NORMAL -> {
                    am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    val maxRing = am.getStreamMaxVolume(AudioManager.STREAM_RING)
                    am.setStreamVolume(AudioManager.STREAM_RING, (maxRing * 0.65f).roundToInt(), 0)
                }
                RingerPreset.VIBRATE -> {
                    am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                }
                RingerPreset.MAX_RING -> {
                    am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    val maxRing = am.getStreamMaxVolume(AudioManager.STREAM_RING)
                    val maxNotif = am.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)
                    am.setStreamVolume(AudioManager.STREAM_RING, maxRing, 0)
                    am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, maxNotif, 0)
                }
            }
            ExecutionResult(true, "Ringer set to ${preset.label}")
        } catch (se: SecurityException) {
            ExecutionResult(false, "DND Access Required")
        } catch (t: Throwable) {
            ExecutionResult(false, t.message ?: "AudioManager error")
        }
    }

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

            val airplaneOn = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
            }.getOrDefault(false)

            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            val hasCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val mobileDataOn = hasCellular || runCatching {
                Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
            }.getOrDefault(false)

            val networkType = when {
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
                hasCellular -> "Cellular"
                airplaneOn -> "Airplane"
                else -> "None"
            }

            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val ringerPreset = when (am?.ringerMode) {
                AudioManager.RINGER_MODE_VIBRATE -> RingerPreset.VIBRATE
                AudioManager.RINGER_MODE_SILENT -> RingerPreset.VIBRATE
                AudioManager.RINGER_MODE_NORMAL -> {
                    val cur = am.getStreamVolume(AudioManager.STREAM_RING)
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
                    if (cur >= max - 1) RingerPreset.MAX_RING else RingerPreset.NORMAL
                }
                else -> RingerPreset.NORMAL
            }

            val rawBrightness = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            }.getOrDefault(128)
            val brightnessPercent = (rawBrightness / 255f * 100f).roundToInt().coerceIn(0, 100)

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
                mobileDataEnabled = mobileDataOn,
                hotspotEnabled = hotspotEnabled,
                bluetoothEnabled = btEnabled,
                airplaneModeEnabled = airplaneOn,
                ringerMode = ringerPreset.wireName,
                brightnessPercent = brightnessPercent,
                lastSeen = System.currentTimeMillis(),
                networkType = networkType
            )
        }
    }
}
