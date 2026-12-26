package com.remotetoggle.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remotetoggle.app.data.model.CommandAction
import com.remotetoggle.app.data.model.CommandStatus
import com.remotetoggle.app.data.model.DeviceStatus
import com.remotetoggle.app.data.model.FontScalePreset
import com.remotetoggle.app.data.model.LaunchAppTarget
import com.remotetoggle.app.data.model.RemoteCommand
import com.remotetoggle.app.data.model.RingerPreset
import com.remotetoggle.app.data.model.ScreenTimeoutPreset
import com.remotetoggle.app.ui.components.AmoledCard
import com.remotetoggle.app.ui.components.FirebaseNoticeBanner
import com.remotetoggle.app.ui.components.StatusPill
import com.remotetoggle.app.ui.components.SwitchRoleButton
import com.remotetoggle.app.ui.components.ToggleSwitchPill
import com.remotetoggle.app.ui.theme.AmoledColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ControllerDashboardScreen(
    deviceId: String,
    deviceStatus: DeviceStatus?,
    commandHistory: List<RemoteCommand>,
    isFirebaseConfigured: Boolean,
    onSendCommand: (CommandAction, String) -> Unit,
    onSwitchRole: () -> Unit
) {
    val status = deviceStatus ?: DeviceStatus(online = false, deviceName = "Target Phone")
    val isOnline = status.online
    val activeRinger = RingerPreset.fromWireName(status.ringerMode)

    var ringSlider by remember { mutableFloatStateOf(status.ringVolumePercent.toFloat()) }
    var mediaSlider by remember { mutableFloatStateOf(status.mediaVolumePercent.toFloat()) }
    var callSlider by remember { mutableFloatStateOf(status.callVolumePercent.toFloat()) }
    var alarmSlider by remember { mutableFloatStateOf(status.alarmVolumePercent.toFloat()) }
    var brightnessSlider by remember { mutableFloatStateOf(status.brightnessPercent.toFloat()) }

    var draggingRing by remember { mutableStateOf(false) }
    var draggingMedia by remember { mutableStateOf(false) }
    var draggingCall by remember { mutableStateOf(false) }
    var draggingAlarm by remember { mutableStateOf(false) }
    var draggingBrightness by remember { mutableStateOf(false) }

    var isRingingOptimistic by remember { mutableStateOf(status.isEmergencyRinging) }
    LaunchedEffect(status.isEmergencyRinging) { isRingingOptimistic = status.isEmergencyRinging }

    var ttsInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    LaunchedEffect(status.ringVolumePercent, draggingRing) {
        if (!draggingRing) ringSlider = status.ringVolumePercent.toFloat()
    }
    LaunchedEffect(status.mediaVolumePercent, draggingMedia) {
        if (!draggingMedia) mediaSlider = status.mediaVolumePercent.toFloat()
    }
    LaunchedEffect(status.callVolumePercent, draggingCall) {
        if (!draggingCall) callSlider = status.callVolumePercent.toFloat()
    }
    LaunchedEffect(status.alarmVolumePercent, draggingAlarm) {
        if (!draggingAlarm) alarmSlider = status.alarmVolumePercent.toFloat()
    }
    LaunchedEffect(status.brightnessPercent, draggingBrightness) {
        if (!draggingBrightness) brightnessSlider = status.brightnessPercent.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = status.deviceName.ifBlank { "Target Phone" },
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPill(
                        text = if (isOnline) "Online" else "Offline",
                        textColor = if (isOnline) AmoledColors.Primary else AmoledColors.Error,
                        backgroundColor = if (isOnline) AmoledColors.PrimaryContainer else AmoledColors.ErrorContainer,
                        dotColor = if (isOnline) AmoledColors.Primary else AmoledColors.Error
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ID: $deviceId · Last seen ${formatLastSeen(status.lastSeen, isOnline)}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            SwitchRoleButton(onClick = onSwitchRole)
        }

        if (!isFirebaseConfigured) {
            FirebaseNoticeBanner()
        }

        // Expanded Live Diagnostics Header
        AmoledCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TelemetryItem(
                    icon = if (status.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    label = if (status.isCharging) "${status.batteryPercent}% ⚡" else "${status.batteryPercent}%",
                    active = status.batteryPercent > 20 || status.isCharging
                )
                TelemetryItem(
                    icon = if (status.wifiEnabled) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    label = status.wifiSsid.takeIf { it.isNotBlank() && status.wifiEnabled }
                        ?: if (status.networkType.isNotBlank()) status.networkType
                        else if (status.wifiEnabled) "Wi-Fi" else "Offline",
                    active = status.wifiEnabled || status.mobileDataEnabled
                )
                TelemetryItem(
                    icon = Icons.Rounded.SignalCellularAlt,
                    label = status.signalStrength.ifBlank { if (status.mobileDataEnabled) "On" else "No Sig" },
                    active = status.signalStrength.isNotBlank()
                )
                TelemetryItem(
                    icon = Icons.Rounded.Storage,
                    label = if (status.freeStorageGb > 0.0) "${status.freeStorageGb} GB" else "-- GB",
                    active = status.freeStorageGb > 2.0
                )
            }
        }

        // Emergency Ring / Find Phone — always provides both Ring and Stop Ringing actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    isRingingOptimistic = true
                    onSendCommand(CommandAction.EMERGENCY_RING, "true")
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRingingOptimistic) AmoledColors.WarningContainer else AmoledColors.Warning,
                    contentColor = if (isRingingOptimistic) AmoledColors.Warning else Color(0xFF1A1100)
                )
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    if (isRingingOptimistic) "Ringing..." else "Ring Phone",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
            Button(
                onClick = {
                    isRingingOptimistic = false
                    onSendCommand(CommandAction.STOP_RINGING, "true")
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRingingOptimistic) AmoledColors.Error else AmoledColors.ErrorContainer,
                    contentColor = if (isRingingOptimistic) Color.White else AmoledColors.OnErrorContainer
                )
            ) {
                Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Stop Ringing", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
            }
        }

        // --- Connectivity & Diagnostics ---
        SectionLabel("Connectivity & Diagnostics")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Wi-Fi",
                subtitle = if (status.wifiEnabled) (status.wifiSsid.ifBlank { "On" }) else "Off",
                icon = Icons.Rounded.Wifi,
                checked = status.wifiEnabled,
                onClick = { onSendCommand(CommandAction.WIFI, (!status.wifiEnabled).toString()) }
            )
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Bluetooth",
                subtitle = if (status.bluetoothEnabled) "On" else "Off",
                icon = Icons.Rounded.Bluetooth,
                checked = status.bluetoothEnabled,
                onClick = { onSendCommand(CommandAction.BLUETOOTH, (!status.bluetoothEnabled).toString()) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Hotspot",
                subtitle = if (status.hotspotEnabled) "Active" else "Off",
                icon = Icons.Rounded.WifiTethering,
                checked = status.hotspotEnabled,
                onClick = { onSendCommand(CommandAction.HOTSPOT, (!status.hotspotEnabled).toString()) }
            )
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Mobile Data",
                subtitle = if (status.mobileDataEnabled) "Active" else "Off",
                icon = Icons.Rounded.CellTower,
                checked = status.mobileDataEnabled,
                onClick = { onSendCommand(CommandAction.MOBILE_DATA, (!status.mobileDataEnabled).toString()) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Location (GPS)",
                subtitle = if (status.locationEnabled) "On" else "Off",
                icon = Icons.Rounded.LocationOn,
                checked = status.locationEnabled,
                onClick = { onSendCommand(CommandAction.LOCATION, (!status.locationEnabled).toString()) }
            )
            AmoledCard(
                modifier = Modifier.weight(1f),
                onClick = { onSendCommand(CommandAction.NETWORK_RESET, "true") }
            ) {
                Icon(
                    imageVector = Icons.Rounded.AirplanemodeActive,
                    contentDescription = null,
                    tint = AmoledColors.Warning,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Network Reset", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text("Airplane 5s cycle", color = AmoledColors.Warning, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        // --- Audio & Volume Controls ---
        SectionLabel("Audio & Volume")
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            // Ringer Mode Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = AmoledColors.Primary, modifier = Modifier.size(20.dp))
                    Text("Ringer Mode", style = MaterialTheme.typography.titleMedium)
                }
                Text(activeRinger.label, color = AmoledColors.Primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            SegmentedPresetRow(
                items = RingerPreset.entries.map { it.label to (activeRinger == it) },
                onSelect = { idx -> onSendCommand(CommandAction.RINGER_MODE, RingerPreset.entries[idx].wireName) }
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = AmoledColors.OutlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // DND Toggle Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSendCommand(CommandAction.DND, (!status.dndEnabled).toString()) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DoNotDisturbOn,
                        contentDescription = null,
                        tint = if (status.dndEnabled) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Do Not Disturb (DND)", color = AmoledColors.OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                ToggleSwitchPill(checked = status.dndEnabled)
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = AmoledColors.OutlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            VolumeSliderRow(
                icon = Icons.Rounded.RingVolume,
                label = "Ring Volume",
                value = ringSlider,
                onValueChange = { draggingRing = true; ringSlider = it },
                onCommit = { target ->
                    draggingRing = false
                    ringSlider = target
                    onSendCommand(CommandAction.RING_VOLUME, target.roundToInt().toString())
                }
            )
            VolumeSliderRow(
                icon = Icons.Rounded.MusicNote,
                label = "Media Volume",
                value = mediaSlider,
                onValueChange = { draggingMedia = true; mediaSlider = it },
                onCommit = { target ->
                    draggingMedia = false
                    mediaSlider = target
                    onSendCommand(CommandAction.MEDIA_VOLUME, target.roundToInt().toString())
                }
            )
            VolumeSliderRow(
                icon = Icons.Rounded.Call,
                label = "In-Call Volume",
                value = callSlider,
                onValueChange = { draggingCall = true; callSlider = it },
                onCommit = { target ->
                    draggingCall = false
                    callSlider = target
                    onSendCommand(CommandAction.CALL_VOLUME, target.roundToInt().toString())
                }
            )
            VolumeSliderRow(
                icon = Icons.Rounded.Alarm,
                label = "Alarm Volume",
                value = alarmSlider,
                onValueChange = { draggingAlarm = true; alarmSlider = it },
                onCommit = { target ->
                    draggingAlarm = false
                    alarmSlider = target
                    onSendCommand(CommandAction.ALARM_VOLUME, target.roundToInt().toString())
                }
            )
        }

        // --- Display & Readability Controls ---
        SectionLabel("Display & Readability")
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            VolumeSliderRow(
                icon = Icons.Rounded.WbSunny,
                label = "Brightness",
                value = brightnessSlider,
                valueRange = 5f..100f,
                onValueChange = { draggingBrightness = true; brightnessSlider = it },
                onCommit = { target ->
                    draggingBrightness = false
                    brightnessSlider = target
                    onSendCommand(CommandAction.BRIGHTNESS, target.roundToInt().toString())
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
            InlineToggleRow("Auto-Brightness", Icons.Rounded.WbSunny, status.autoBrightnessEnabled) {
                onSendCommand(CommandAction.AUTO_BRIGHTNESS, (!status.autoBrightnessEnabled).toString())
            }
            InlineToggleRow("Auto-Rotate", Icons.Rounded.ScreenRotation, status.autoRotateEnabled) {
                onSendCommand(CommandAction.AUTO_ROTATE, (!status.autoRotateEnabled).toString())
            }
            InlineToggleRow("Dark Mode", Icons.Rounded.DarkMode, status.darkModeEnabled) {
                onSendCommand(CommandAction.DARK_MODE, (!status.darkModeEnabled).toString())
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = AmoledColors.OutlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = AmoledColors.Primary, modifier = Modifier.size(18.dp))
                Text("Screen Timeout", color = AmoledColors.OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedPresetRow(
                items = ScreenTimeoutPreset.entries.map { it.label to (status.screenTimeoutMs == it.ms) },
                onSelect = { idx -> onSendCommand(CommandAction.SCREEN_TIMEOUT, ScreenTimeoutPreset.entries[idx].ms.toString()) }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FormatSize, contentDescription = null, tint = AmoledColors.Primary, modifier = Modifier.size(18.dp))
                Text("Font Size Scale", color = AmoledColors.OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedPresetRow(
                items = FontScalePreset.entries.map { "${it.label}\n${it.scale}x" to (abs(status.fontScale - it.scale) < 0.05f) },
                height = 46,
                onSelect = { idx -> onSendCommand(CommandAction.FONT_SCALE, FontScalePreset.entries[idx].scale.toString()) }
            )
        }

        // --- Quick-Help Utilities ---
        SectionLabel("Quick-Help Utilities")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Flashlight",
                subtitle = if (status.flashlightEnabled) "On" else "Off",
                icon = if (status.flashlightEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                checked = status.flashlightEnabled,
                onClick = { onSendCommand(CommandAction.FLASHLIGHT, (!status.flashlightEnabled).toString()) }
            )
            AmoledCard(
                modifier = Modifier.weight(1f),
                onClick = { onSendCommand(CommandAction.LOCK_SCREEN, "true") }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = AmoledColors.Primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Lock Screen", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text("Instant lock", color = AmoledColors.OnSurfaceVariant, fontSize = 12.sp)
            }
        }

        // Speak a Message (TTS)
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = AmoledColors.Primary, modifier = Modifier.size(18.dp))
                Text("Speak a Message (TTS)", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            MessageActionRow(
                value = ttsInput,
                onValueChange = { ttsInput = it },
                placeholder = "e.g., Mom, call me when free",
                onSend = {
                    val msg = ttsInput.trim()
                    if (msg.isNotEmpty()) {
                        onSendCommand(CommandAction.SPEAK_TTS, msg)
                        ttsInput = ""
                    }
                }
            )
        }

        // Full-Screen Popup Note
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AmoledColors.Primary, modifier = Modifier.size(18.dp))
                Text("Full-Screen Popup Note", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            MessageActionRow(
                value = noteInput,
                onValueChange = { noteInput = it },
                placeholder = "e.g., Take medicine at 8 PM",
                onSend = {
                    val msg = noteInput.trim()
                    if (msg.isNotEmpty()) {
                        onSendCommand(CommandAction.POPUP_NOTE, msg)
                        noteInput = ""
                    }
                }
            )
        }

        // Remote App Launcher
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Text("Remote App Launcher", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLauncherButton(Modifier.weight(1f), "WhatsApp", Icons.Rounded.Chat) {
                    onSendCommand(CommandAction.LAUNCH_APP, LaunchAppTarget.WHATSAPP.wireName)
                }
                AppLauncherButton(Modifier.weight(1f), "Phone", Icons.Rounded.Call) {
                    onSendCommand(CommandAction.LAUNCH_APP, LaunchAppTarget.PHONE.wireName)
                }
                AppLauncherButton(Modifier.weight(1f), "YouTube", Icons.Rounded.PlayCircle) {
                    onSendCommand(CommandAction.LAUNCH_APP, LaunchAppTarget.YOUTUBE.wireName)
                }
                AppLauncherButton(Modifier.weight(1f), "Settings", Icons.Rounded.Settings) {
                    onSendCommand(CommandAction.LAUNCH_APP, LaunchAppTarget.SETTINGS.wireName)
                }
            }
        }

        // Command History Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Text("Command History", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))

            if (commandHistory.isEmpty()) {
                Text(
                    text = "No commands sent yet. Tap a control above to send a live command.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp
                )
            } else {
                val recent = commandHistory.take(12)
                recent.forEachIndexed { index, cmd ->
                    CommandHistoryRow(cmd)
                    if (index < recent.lastIndex) {
                        HorizontalDivider(
                            color = AmoledColors.OutlineVariant,
                            thickness = 1.dp,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = AmoledColors.OnSurfaceVariant,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
private fun TelemetryItem(icon: ImageVector, label: String, active: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = if (active) AmoledColors.OnSurface else AmoledColors.OnSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ToggleTileCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onClick: () -> Unit
) {
    AmoledCard(
        modifier = modifier,
        borderColor = if (checked) AmoledColors.Primary else AmoledColors.OutlineVariant,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            ToggleSwitchPill(checked = checked)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = if (checked) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InlineToggleRow(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(label, color = AmoledColors.OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        ToggleSwitchPill(checked = checked)
    }
}

@Composable
private fun VolumeSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = AmoledColors.Primary, modifier = Modifier.size(18.dp))
                Text(label, color = AmoledColors.OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Text(
                text = "${value.roundToInt()}%",
                color = AmoledColors.OnSurface,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StepButton(text = "−") {
                val next = (value - 10f).coerceIn(valueRange.start, valueRange.endInclusive)
                onCommit(next)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = { onCommit(value) },
                valueRange = valueRange,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = AmoledColors.Primary,
                    activeTrackColor = AmoledColors.Primary,
                    inactiveTrackColor = AmoledColors.SurfaceContainerHigh
                )
            )
            StepButton(text = "+") {
                val next = (value + 10f).coerceIn(valueRange.start, valueRange.endInclusive)
                onCommit(next)
            }
        }
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(AmoledColors.SurfaceContainerHigh)
            .border(1.dp, AmoledColors.OutlineVariant, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = AmoledColors.Primary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SegmentedPresetRow(
    items: List<Pair<String, Boolean>>,
    height: Int = 38,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEachIndexed { idx, (label, selected) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) AmoledColors.Primary else AmoledColors.SurfaceContainerHigh)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) AmoledColors.OnPrimary else AmoledColors.OnSurface,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AmoledColors.SurfaceContainerHigh)
                .border(1.dp, AmoledColors.OutlineVariant, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = AmoledColors.OnSurfaceVariant.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(AmoledColors.Primary),
                textStyle = TextStyle(color = AmoledColors.OnSurface, fontSize = 13.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AmoledColors.Primary)
                .clickable(onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Send",
                tint = AmoledColors.OnPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AppLauncherButton(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AmoledColors.SurfaceContainerHigh)
            .border(1.dp, AmoledColors.OutlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = AmoledColors.Primary, modifier = Modifier.size(20.dp))
        Text(label, color = AmoledColors.OnSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun CommandHistoryRow(command: RemoteCommand) {
    val statusEnum = command.statusEnum()
    val (pillText, pillTextColor, pillBgColor) = when (statusEnum) {
        CommandStatus.EXECUTED -> Triple("Executed", AmoledColors.Primary, AmoledColors.PrimaryContainer)
        CommandStatus.EXECUTING -> Triple("Running", AmoledColors.Warning, AmoledColors.WarningContainer)
        CommandStatus.PENDING -> Triple("Pending", AmoledColors.Warning, AmoledColors.WarningContainer)
        CommandStatus.FAILED -> {
            val reason = command.reason.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            Triple("Failed$reason", AmoledColors.Error, AmoledColors.ErrorContainer)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = command.summaryTitle(),
                color = AmoledColors.OnSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatTime(command.createdAt),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp
            )
        }
        StatusPill(
            text = pillText,
            textColor = pillTextColor,
            backgroundColor = pillBgColor
        )
    }
}

private fun formatTime(timestamp: Long): String {
    if (timestamp <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
}

private fun formatLastSeen(timestamp: Long, online: Boolean): String {
    if (online) return "Just now"
    if (timestamp <= 0L) return "Never"
    val diffSec = ((System.currentTimeMillis() - timestamp) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "${diffSec}s ago"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86400 -> "${diffSec / 3600}h ago"
        else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
}
