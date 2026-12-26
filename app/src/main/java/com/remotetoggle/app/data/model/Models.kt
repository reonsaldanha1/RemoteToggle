package com.remotetoggle.app.data.model

import com.google.firebase.database.IgnoreExtraProperties
import com.google.firebase.database.PropertyName

enum class AppRole(val key: String) {
    UNSET("UNSET"),
    CONTROLLER("CONTROLLER"),
    TARGET("TARGET");

    companion object {
        fun fromKey(key: String?): AppRole =
            entries.firstOrNull { it.key == key } ?: UNSET
    }
}

enum class CommandAction(val wireName: String, val displayLabel: String) {
    // Connectivity
    WIFI("WIFI", "Toggle Wi-Fi"),
    BLUETOOTH("BLUETOOTH", "Toggle Bluetooth"),
    HOTSPOT("HOTSPOT", "Toggle Hotspot"),
    MOBILE_DATA("MOBILE_DATA", "Toggle Mobile Data"),
    LOCATION("LOCATION", "Toggle Location"),
    NETWORK_RESET("NETWORK_RESET", "Network Reset"),

    // Audio & Volume
    RINGER_MODE("RINGER_MODE", "Set Ringer"),
    RING_VOLUME("RING_VOLUME", "Ring Volume"),
    MEDIA_VOLUME("MEDIA_VOLUME", "Media Volume"),
    CALL_VOLUME("CALL_VOLUME", "In-Call Volume"),
    ALARM_VOLUME("ALARM_VOLUME", "Alarm Volume"),
    DND("DND", "Do Not Disturb"),
    EMERGENCY_RING("EMERGENCY_RING", "Emergency Ring"),
    STOP_RINGING("STOP_RINGING", "Stop Ringing"),

    // Display & Readability
    BRIGHTNESS("BRIGHTNESS", "Set Brightness"),
    AUTO_BRIGHTNESS("AUTO_BRIGHTNESS", "Auto-Brightness"),
    SCREEN_TIMEOUT("SCREEN_TIMEOUT", "Screen Timeout"),
    FONT_SCALE("FONT_SCALE", "Font Size"),
    AUTO_ROTATE("AUTO_ROTATE", "Auto-Rotate"),
    DARK_MODE("DARK_MODE", "Dark Mode"),

    // Quick-Help Utilities
    FLASHLIGHT("FLASHLIGHT", "Flashlight"),
    SPEAK_TTS("SPEAK_TTS", "Speak Message"),
    POPUP_NOTE("POPUP_NOTE", "Popup Note"),
    LAUNCH_APP("LAUNCH_APP", "Launch App"),
    LOCK_SCREEN("LOCK_SCREEN", "Lock Screen");

    companion object {
        fun fromWireName(value: String?): CommandAction? =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) }
    }
}

enum class CommandStatus(val wireName: String) {
    PENDING("PENDING"),
    EXECUTING("EXECUTING"),
    EXECUTED("EXECUTED"),
    FAILED("FAILED");

    companion object {
        fun fromWireName(value: String?): CommandStatus =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: PENDING
    }
}

enum class RingerPreset(val wireName: String, val label: String) {
    NORMAL("NORMAL", "Normal"),
    VIBRATE("VIBRATE", "Vibrate"),
    SILENT("SILENT", "Silent");

    companion object {
        fun fromWireName(value: String?): RingerPreset = when {
            value.equals("MAX_RING", ignoreCase = true) -> NORMAL
            else -> entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: NORMAL
        }
    }
}

enum class ScreenTimeoutPreset(val ms: Int, val label: String) {
    S30(30_000, "30s"),
    M1(60_000, "1m"),
    M2(120_000, "2m"),
    M5(300_000, "5m"),
    M10(600_000, "10m")
}

enum class FontScalePreset(val scale: Float, val label: String) {
    SMALL(0.85f, "Small"),
    DEFAULT(1.0f, "Default"),
    LARGE(1.15f, "Large"),
    XL(1.30f, "XL")
}

enum class LaunchAppTarget(val wireName: String, val label: String) {
    WHATSAPP("WHATSAPP", "WhatsApp"),
    PHONE("PHONE", "Phone"),
    YOUTUBE("YOUTUBE", "YouTube"),
    SETTINGS("SETTINGS", "Settings");

    companion object {
        fun fromWireName(value: String?): LaunchAppTarget? =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) }
    }
}

@IgnoreExtraProperties
data class DeviceStatus(
    val online: Boolean = false,
    val deviceName: String = "Target Phone",
    val batteryPercent: Int = 0,
    @get:PropertyName("isCharging")
    @set:PropertyName("isCharging")
    var isCharging: Boolean = false,
    val wifiEnabled: Boolean = false,
    val wifiSsid: String = "",
    val mobileDataEnabled: Boolean = false,
    val hotspotEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val locationEnabled: Boolean = false,
    val airplaneModeEnabled: Boolean = false,
    val networkType: String = "",
    val signalStrength: String = "",
    val freeStorageGb: Double = 0.0,
    // Audio & Volume
    val ringerMode: String = RingerPreset.NORMAL.wireName,
    val ringVolumePercent: Int = 70,
    val mediaVolumePercent: Int = 50,
    val callVolumePercent: Int = 70,
    val alarmVolumePercent: Int = 80,
    val dndEnabled: Boolean = false,
    @get:PropertyName("isEmergencyRinging")
    @set:PropertyName("isEmergencyRinging")
    var isEmergencyRinging: Boolean = false,
    // Display & Readability
    val brightnessPercent: Int = 50,
    val autoBrightnessEnabled: Boolean = false,
    val screenTimeoutMs: Int = 60_000,
    val fontScale: Float = 1.0f,
    val autoRotateEnabled: Boolean = false,
    val darkModeEnabled: Boolean = false,
    // Quick-Help
    val flashlightEnabled: Boolean = false,
    val lastSeen: Long = 0L
)

@IgnoreExtraProperties
data class RemoteCommand(
    val id: String = "",
    val action: String = "",
    val value: String = "",
    val pin: String = "",
    val status: String = CommandStatus.PENDING.wireName,
    val reason: String = "",
    val createdAt: Long = 0L,
    val executedAt: Long = 0L
) {
    fun actionEnum(): CommandAction? = CommandAction.fromWireName(action)
    fun statusEnum(): CommandStatus = CommandStatus.fromWireName(status)

    fun summaryTitle(): String {
        val act = actionEnum()
        val onOff = if (value.toBoolean()) "ON" else "OFF"
        return when (act) {
            CommandAction.WIFI -> "Wi-Fi: $onOff"
            CommandAction.BLUETOOTH -> "Bluetooth: $onOff"
            CommandAction.HOTSPOT -> "Hotspot: $onOff"
            CommandAction.MOBILE_DATA -> "Mobile Data: $onOff"
            CommandAction.LOCATION -> "Location: $onOff"
            CommandAction.NETWORK_RESET -> "Network Reset (Airplane 5s)"
            CommandAction.RINGER_MODE -> "Ringer: ${RingerPreset.fromWireName(value).label}"
            CommandAction.RING_VOLUME -> "Ring Volume: $value%"
            CommandAction.MEDIA_VOLUME -> "Media Volume: $value%"
            CommandAction.CALL_VOLUME -> "In-Call Volume: $value%"
            CommandAction.ALARM_VOLUME -> "Alarm Volume: $value%"
            CommandAction.DND -> "Do Not Disturb: $onOff"
            CommandAction.EMERGENCY_RING -> "Emergency Ring / Find Phone"
            CommandAction.STOP_RINGING -> "Stop Ringing"
            CommandAction.BRIGHTNESS -> "Brightness: $value%"
            CommandAction.AUTO_BRIGHTNESS -> "Auto-Brightness: $onOff"
            CommandAction.SCREEN_TIMEOUT -> {
                val ms = value.toIntOrNull() ?: 60_000
                val label = ScreenTimeoutPreset.entries.firstOrNull { it.ms == ms }?.label ?: "${ms / 1000}s"
                "Screen Timeout: $label"
            }
            CommandAction.FONT_SCALE -> "Font Size: ${value}x"
            CommandAction.AUTO_ROTATE -> "Auto-Rotate: $onOff"
            CommandAction.DARK_MODE -> "Dark Mode: $onOff"
            CommandAction.FLASHLIGHT -> "Flashlight: $onOff"
            CommandAction.SPEAK_TTS -> "Speak: ${value.take(28)}"
            CommandAction.POPUP_NOTE -> "Popup Note: ${value.take(28)}"
            CommandAction.LAUNCH_APP -> "Open ${LaunchAppTarget.fromWireName(value)?.label ?: value}"
            CommandAction.LOCK_SCREEN -> "Lock Screen"
            null -> action.ifBlank { "Unknown Command" }
        }
    }
}

data class PairingCredentials(
    val deviceId: String = "",
    val pin: String = ""
) {
    val isValid: Boolean
        get() = deviceId.trim().length == 6 && pin.trim().length == 4
}

data class PermissionChecklistState(
    val notificationGranted: Boolean = false,
    val batteryOptimizationExempt: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val writeSecureSettingsGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val dndAccessGranted: Boolean = false
)
