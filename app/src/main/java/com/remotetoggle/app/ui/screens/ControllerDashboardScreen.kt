package com.remotetoggle.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remotetoggle.app.data.model.CommandAction
import com.remotetoggle.app.data.model.CommandStatus
import com.remotetoggle.app.data.model.DeviceStatus
import com.remotetoggle.app.data.model.RemoteCommand
import com.remotetoggle.app.data.model.RingerPreset
import com.remotetoggle.app.ui.components.AmoledCard
import com.remotetoggle.app.ui.components.FirebaseNoticeBanner
import com.remotetoggle.app.ui.components.StatusPill
import com.remotetoggle.app.ui.components.SwitchRoleButton
import com.remotetoggle.app.ui.components.ToggleSwitchPill
import com.remotetoggle.app.ui.theme.AmoledColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    var sliderBrightness by remember { mutableFloatStateOf(status.brightnessPercent.toFloat()) }
    LaunchedEffect(status.brightnessPercent) {
        sliderBrightness = status.brightnessPercent.toFloat()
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

        // Top Telemetry Bar
        AmoledCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TelemetryItem(
                    icon = if (status.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    label = "${status.batteryPercent}%",
                    active = status.batteryPercent > 20 || status.isCharging
                )
                TelemetryItem(
                    icon = if (status.wifiEnabled) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    label = if (status.wifiEnabled) "Wi-Fi On" else "Wi-Fi Off",
                    active = status.wifiEnabled
                )
                TelemetryItem(
                    icon = Icons.Rounded.SignalCellularAlt,
                    label = if (status.mobileDataEnabled) "Data On" else "Data Off",
                    active = status.mobileDataEnabled
                )
                TelemetryItem(
                    icon = if (status.bluetoothEnabled) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                    label = if (status.bluetoothEnabled) "BT On" else "BT Off",
                    active = status.bluetoothEnabled
                )
            }
        }

        // 2x2 Toggle Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ToggleTileCard(
                modifier = Modifier.weight(1f),
                title = "Wi-Fi",
                subtitle = if (status.wifiEnabled) "Connected" else "Off",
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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

        // Network Reset Card
        AmoledCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSendCommand(CommandAction.NETWORK_RESET, "true") }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmoledColors.WarningContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AirplanemodeActive,
                        contentDescription = null,
                        tint = AmoledColors.Warning,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Network Reset",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Airplane Mode ON for 5s, then OFF",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = AmoledColors.OnSurfaceVariant
                )
            }
        }

        // Ringer / Volume Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = AmoledColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Ringer / Volume",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = activeRinger.label,
                    color = AmoledColors.Primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RingerPreset.entries.forEach { preset ->
                    val selected = activeRinger == preset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) AmoledColors.Primary else AmoledColors.SurfaceContainerHigh)
                            .clickable {
                                onSendCommand(CommandAction.RINGER_MODE, preset.wireName)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            color = if (selected) AmoledColors.OnPrimary else AmoledColors.OnSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Brightness Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = AmoledColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Brightness",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "${sliderBrightness.roundToInt()}%",
                    color = AmoledColors.OnSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Slider(
                value = sliderBrightness,
                onValueChange = { sliderBrightness = it },
                onValueChangeFinished = {
                    onSendCommand(
                        CommandAction.BRIGHTNESS,
                        sliderBrightness.roundToInt().toString()
                    )
                },
                valueRange = 5f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = AmoledColors.Primary,
                    activeTrackColor = AmoledColors.Primary,
                    inactiveTrackColor = AmoledColors.SurfaceContainerHigh
                )
            )
        }

        // Command History Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Command History",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (commandHistory.isEmpty()) {
                Text(
                    text = "No commands sent yet. Tap a control above to send a live command.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp
                )
            } else {
                commandHistory.take(10).forEachIndexed { index, cmd ->
                    CommandHistoryRow(cmd)
                    if (index < commandHistory.take(10).lastIndex) {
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
private fun TelemetryItem(
    icon: ImageVector,
    label: String,
    active: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = if (active) AmoledColors.OnSurface else AmoledColors.OnSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = if (checked) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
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
                fontSize = 14.sp,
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
