package com.remotetoggle.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.remotetoggle.app.data.model.AppRole
import com.remotetoggle.app.data.model.PairingCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.remoteToggleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "remotetoggle_prefs"
)

data class AppPreferences(
    val role: AppRole = AppRole.UNSET,
    val targetDeviceId: String = "",
    val targetPin: String = "",
    val pairedDeviceId: String = "",
    val pairedPin: String = ""
) {
    val targetCredentials: PairingCredentials
        get() = PairingCredentials(targetDeviceId, targetPin)

    val pairedCredentials: PairingCredentials
        get() = PairingCredentials(pairedDeviceId, pairedPin)
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ROLE = stringPreferencesKey("app_role")
        val TARGET_DEVICE_ID = stringPreferencesKey("target_device_id")
        val TARGET_PIN = stringPreferencesKey("target_pin")
        val PAIRED_DEVICE_ID = stringPreferencesKey("paired_device_id")
        val PAIRED_PIN = stringPreferencesKey("paired_pin")
    }

    val preferencesFlow: Flow<AppPreferences> = context.remoteToggleDataStore.data.map { prefs ->
        AppPreferences(
            role = AppRole.fromKey(prefs[Keys.ROLE]),
            targetDeviceId = prefs[Keys.TARGET_DEVICE_ID].orEmpty(),
            targetPin = prefs[Keys.TARGET_PIN].orEmpty(),
            pairedDeviceId = prefs[Keys.PAIRED_DEVICE_ID].orEmpty(),
            pairedPin = prefs[Keys.PAIRED_PIN].orEmpty()
        )
    }

    suspend fun getPreferences(): AppPreferences = preferencesFlow.first()

    suspend fun setRole(role: AppRole) {
        context.remoteToggleDataStore.edit { prefs ->
            prefs[Keys.ROLE] = role.key
        }
    }

    suspend fun ensureTargetCredentials(): PairingCredentials {
        val current = getPreferences()
        if (current.targetCredentials.isValid) {
            return current.targetCredentials
        }
        val generatedId = generateDeviceId()
        val generatedPin = generatePin()
        context.remoteToggleDataStore.edit { prefs ->
            prefs[Keys.TARGET_DEVICE_ID] = generatedId
            prefs[Keys.TARGET_PIN] = generatedPin
        }
        return PairingCredentials(generatedId, generatedPin)
    }

    suspend fun savePairedCredentials(deviceId: String, pin: String) {
        context.remoteToggleDataStore.edit { prefs ->
            prefs[Keys.PAIRED_DEVICE_ID] = deviceId.trim().uppercase()
            prefs[Keys.PAIRED_PIN] = pin.trim()
        }
    }

    suspend fun regenerateTargetPin(): String {
        val newPin = generatePin()
        context.remoteToggleDataStore.edit { prefs ->
            prefs[Keys.TARGET_PIN] = newPin
        }
        return newPin
    }

    companion object {
        // Excludes visually ambiguous characters (0, O, 1, I)
        private const val ID_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val secureRandom = SecureRandom()

        fun generateDeviceId(): String = buildString(6) {
            repeat(6) {
                append(ID_ALPHABET[secureRandom.nextInt(ID_ALPHABET.length)])
            }
        }

        fun generatePin(): String = buildString(4) {
            repeat(4) {
                append(secureRandom.nextInt(10))
            }
        }
    }
}
