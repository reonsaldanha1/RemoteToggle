package com.remotetoggle.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remotetoggle.app.data.model.AppRole
import com.remotetoggle.app.ui.components.AmoledCard
import com.remotetoggle.app.ui.components.FirebaseNoticeBanner
import com.remotetoggle.app.ui.components.StatusPill
import com.remotetoggle.app.ui.theme.AmoledColors

@Composable
fun RoleSelectorScreen(
    initialRole: AppRole,
    initialDeviceId: String,
    initialPin: String,
    isFirebaseConfigured: Boolean,
    onConnectController: (deviceId: String, pin: String) -> Unit,
    onStartTargetMode: () -> Unit
) {
    var selectedRole by remember {
        mutableStateOf(if (initialRole == AppRole.TARGET) AppRole.TARGET else AppRole.CONTROLLER)
    }
    var deviceId by remember { mutableStateOf(initialDeviceId) }
    var pin by remember { mutableStateOf(initialPin) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AmoledColors.PrimaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ToggleOn,
                    contentDescription = null,
                    tint = AmoledColors.Primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "RemoteToggle",
                style = MaterialTheme.typography.headlineLarge
            )
        }

        Text(
            text = "Choose how this Android device will operate. You can switch roles later in settings.",
            style = MaterialTheme.typography.bodyMedium
        )

        if (!isFirebaseConfigured) {
            FirebaseNoticeBanner()
        }

        // Controller Mode card
        val controllerSelected = selectedRole == AppRole.CONTROLLER
        AmoledCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (controllerSelected) AmoledColors.Primary else AmoledColors.OutlineVariant,
            onClick = {
                selectedRole = AppRole.CONTROLLER
                validationError = null
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Smartphone,
                        contentDescription = null,
                        tint = if (controllerSelected) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Controller Mode",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                StatusPill(
                    text = "My Phone",
                    textColor = if (controllerSelected) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                    backgroundColor = if (controllerSelected) AmoledColors.PrimaryContainer else AmoledColors.SurfaceContainerHigh
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Send Wi-Fi, Bluetooth, Hotspot, Ringer, and Brightness commands and monitor live target status.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Target Mode card
        val targetSelected = selectedRole == AppRole.TARGET
        AmoledCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (targetSelected) AmoledColors.Primary else AmoledColors.OutlineVariant,
            onClick = {
                selectedRole = AppRole.TARGET
                validationError = null
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhonelinkSetup,
                        contentDescription = null,
                        tint = if (targetSelected) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Target Mode",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                StatusPill(
                    text = "Mom's Phone",
                    textColor = if (targetSelected) AmoledColors.Primary else AmoledColors.OnSurfaceVariant,
                    backgroundColor = if (targetSelected) AmoledColors.PrimaryContainer else AmoledColors.SurfaceContainerHigh
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Runs a persistent Foreground Service with auto-start on boot and executes incoming commands.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Pairing form for Controller Mode
        if (controllerSelected) {
            AmoledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pair with Target Device",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Saved locally",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "6-Char Device ID",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AmoledInputBox(
                            value = deviceId,
                            onValueChange = { raw ->
                                deviceId = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                validationError = null
                            },
                            placeholder = "K7M4P2",
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii
                            ),
                            isPin = false
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "4-Digit PIN",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AmoledInputBox(
                            value = pin,
                            onValueChange = { raw ->
                                pin = raw.filter { it.isDigit() }.take(4)
                                validationError = null
                            },
                            placeholder = "••••",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isPin = true
                        )
                    }
                }

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = validationError.orEmpty(),
                        color = AmoledColors.Error,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        when {
                            deviceId.length != 6 -> validationError = "Enter a 6-character Device ID"
                            pin.length != 4 -> validationError = "Enter the 4-digit Pairing PIN"
                            else -> onConnectController(deviceId, pin)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmoledColors.Primary,
                        contentColor = AmoledColors.OnPrimary
                    )
                ) {
                    Text(
                        text = "Connect to Target",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Button(
                onClick = onStartTargetMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmoledColors.Primary,
                    contentColor = AmoledColors.OnPrimary
                )
            ) {
                Text(
                    text = "Start Target Mode",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudDone,
                contentDescription = null,
                tint = AmoledColors.OnSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = "Synced via Firebase Realtime Database",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun AmoledInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardOptions: KeyboardOptions,
    isPin: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AmoledColors.SurfaceContainerHigh)
            .border(1.dp, AmoledColors.OutlineVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = AmoledColors.OnSurfaceVariant.copy(alpha = 0.5f),
                fontFamily = FontFamily.Monospace,
                fontSize = 16.sp,
                letterSpacing = 2.sp
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(AmoledColors.Primary),
            keyboardOptions = keyboardOptions,
            visualTransformation = if (isPin) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            textStyle = TextStyle(
                color = AmoledColors.OnSurface,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                letterSpacing = 2.sp
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
