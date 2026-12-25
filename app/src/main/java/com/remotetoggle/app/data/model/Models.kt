package com.remotetoggle.app.data.model

import com.google.firebase.database.IgnoreExtraProperties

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
    WIFI("WIFI", "Toggle Wi-Fi"),
    BLUETOOTH("BLUETOOTH", "Toggle Bluetooth"),
    HOTSPOT("HOTSPOT", "Toggle Hotspot"),
    MOBILE_DATA("MOBILE_DATA", "Toggle Mobile Data"),
    NETWORK_RESET("NETWORK_RESET", "Network Reset"),
    RINGER_MODE("RINGER_MODE", "Set Ringer"),
    BRIGHTNESS("BRIGHTNESS", "Set Brightness");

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
    MAX_RING("MAX_RING", "Max Ring");

    companion object {
        fun fromWireName(value: String?): RingerPreset =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: NORMAL
    }
}

@IgnoreExtraProperties
data class DeviceStatus(
    val online: Boolean = false,
    val deviceName: String = "Target Phone",
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val wifiEnabled: Boolean = false,
    val mobileDataEnabled: Boolean = false,
    val hotspotEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val airplaneModeEnabled: Boolean = false,
    val ringerMode: String = RingerPreset.NORMAL.wireName,
    val brightnessPercent: Int = 50,
    val lastSeen: Long = 0L,
    val networkType: String = ""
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
        return when (act) {
            CommandAction.WIFI -> "Toggle Wi-Fi: ${if (value.toBoolean()) "ON" else "OFF"}"
            CommandAction.BLUETOOTH -> "Toggle Bluetooth: ${if (value.toBoolean()) "ON" else "OFF"}"
            CommandAction.HOTSPOT -> "Toggle Hotspot: ${if (value.toBoolean()) "ON" else "OFF"}"
            CommandAction.MOBILE_DATA -> "Toggle Mobile Data: ${if (value.toBoolean()) "ON" else "OFF"}"
            CommandAction.NETWORK_RESET -> "Network Reset (Airplane 5s)"
            CommandAction.RINGER_MODE -> "Set Ringer: ${RingerPreset.fromWireName(value).label}"
            CommandAction.BRIGHTNESS -> "Set Brightness: ${value}%"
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
