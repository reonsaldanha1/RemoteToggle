package com.remotetoggle.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remotetoggle.app.data.model.PermissionChecklistState
import com.remotetoggle.app.system.PermissionHelper
import com.remotetoggle.app.ui.components.AmoledCard
import com.remotetoggle.app.ui.components.FirebaseNoticeBanner
import com.remotetoggle.app.ui.components.SwitchRoleButton
import com.remotetoggle.app.ui.theme.AmoledColors

@Composable
fun TargetModeScreen(
    deviceId: String,
    pin: String,
    isConnected: Boolean,
    isFirebaseConfigured: Boolean,
    isEmergencyRinging: Boolean,
    checklist: PermissionChecklistState,
    onStopRinging: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatteryOptimization: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRegeneratePin: () -> Unit,
    onSwitchRole: () -> Unit
) {
    val context = LocalContext.current
    val adbCommand = PermissionHelper.adbGrantCommand(context.packageName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Target Mode",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dotColor = when {
                        !isFirebaseConfigured -> AmoledColors.Warning
                        isConnected -> AmoledColors.Primary
                        else -> AmoledColors.Error
                    }
                    val label = when {
                        !isFirebaseConfigured -> "Waiting for Firebase config"
                        isConnected -> "Connected & Listening"
                        else -> "Reconnecting..."
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = label,
                        color = dotColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            SwitchRoleButton(onClick = onSwitchRole)
        }

        // Stop Ringing Alert Banner
        if (isEmergencyRinging) {
            Button(
                onClick = onStopRinging,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmoledColors.Error,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Stop Ringing",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (!isFirebaseConfigured) {
            FirebaseNoticeBanner()
        }

        // Pairing Credentials Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Enter on Controller Phone",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRegeneratePin,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Regenerate PIN",
                            tint = AmoledColors.OnSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.size(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = AmoledColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CredentialBox(
                    modifier = Modifier.weight(1f),
                    label = "Device ID",
                    value = deviceId.ifBlank { "------" },
                    valueColor = AmoledColors.OnSurface
                )
                CredentialBox(
                    modifier = Modifier.weight(1f),
                    label = "Pairing PIN",
                    value = pin.ifBlank { "----" },
                    valueColor = AmoledColors.Primary
                )
            }
        }

        // Setup Checklist Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Setup Checklist",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(12.dp))

            ChecklistRow(
                label = "Notification Permission",
                granted = checklist.notificationGranted,
                grantedText = "Granted",
                missingText = "Grant",
                onClick = onRequestNotificationPermission
            )
            ChecklistDivider()
            ChecklistRow(
                label = "Battery Optimization Exempt",
                granted = checklist.batteryOptimizationExempt,
                grantedText = "Exempt",
                missingText = "Allow",
                onClick = onOpenBatteryOptimization
            )
            ChecklistDivider()
            ChecklistRow(
                label = "Accessibility Service",
                granted = checklist.accessibilityEnabled,
                grantedText = "Active",
                missingText = "Enable",
                onClick = onOpenAccessibilitySettings
            )
            ChecklistDivider()
            ChecklistRow(
                label = "WRITE_SETTINGS (Display)",
                granted = checklist.writeSettingsGranted,
                grantedText = "Granted",
                missingText = "Grant",
                onClick = onOpenWriteSettings
            )
            ChecklistDivider()
            ChecklistRow(
                label = "Do Not Disturb Access",
                granted = checklist.dndAccessGranted,
                grantedText = "Granted",
                missingText = "Allow",
                onClick = onOpenDndSettings
            )
            ChecklistDivider()
            ChecklistRow(
                label = "WRITE_SECURE_SETTINGS",
                granted = checklist.writeSecureSettingsGranted,
                grantedText = "Granted",
                missingText = "Copy ADB",
                onClick = { copyToClipboard(context, adbCommand) }
            )
        }

        // Grant via ADB Card
        AmoledCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Grant via ADB (Once)",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledColors.PrimaryContainer)
                        .clickable { copyToClipboard(context, adbCommand) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy",
                        tint = AmoledColors.Primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Copy",
                        color = AmoledColors.Primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmoledColors.Background)
                    .border(1.dp, AmoledColors.OutlineVariant, RoundedCornerShape(10.dp))
                    .clickable { copyToClipboard(context, adbCommand) }
                    .padding(12.dp)
            ) {
                Text(
                    text = adbCommand,
                    color = AmoledColors.OnSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun CredentialBox(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AmoledColors.SurfaceContainer)
            .border(1.dp, AmoledColors.OutlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun ChecklistRow(
    label: String,
    granted: Boolean,
    grantedText: String,
    missingText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = null,
                tint = if (granted) AmoledColors.Success else AmoledColors.Error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = AmoledColors.OnSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = if (granted) grantedText else missingText,
            color = if (granted) AmoledColors.Success else AmoledColors.Error,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ChecklistDivider() {
    HorizontalDivider(
        color = AmoledColors.OutlineVariant,
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ADB Command", text))
    Toast.makeText(context, "ADB command copied", Toast.LENGTH_SHORT).show()
}
