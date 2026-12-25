package com.remotetoggle.app.data.remote

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.remotetoggle.app.data.model.CommandAction
import com.remotetoggle.app.data.model.CommandStatus
import com.remotetoggle.app.data.model.DeviceStatus
import com.remotetoggle.app.data.model.RemoteCommand
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseRepository(private val context: Context) {

    val isConfigured: Boolean by lazy {
        checkFirebaseConfigured(context)
    }

    private val database: FirebaseDatabase? by lazy {
        if (!isConfigured) {
            null
        } else {
            try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    FirebaseApp.initializeApp(context)
                }
                FirebaseDatabase.getInstance().apply {
                    try {
                        setPersistenceEnabled(false)
                    } catch (_: Throwable) {
                        // Ignore if already initialized
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Firebase initialization skipped: ${t.message}")
                null
            }
        }
    }

    private fun deviceRef(deviceId: String): DatabaseReference? =
        database?.getReference("devices")?.child(deviceId.trim().uppercase())

    fun observeConnectionState(): Flow<Boolean> {
        val db = database ?: return flowOf(false)
        return callbackFlow {
            val connectedRef = db.getReference(".info/connected")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    trySend(snapshot.getValue(Boolean::class.java) == true)
                }

                override fun onCancelled(error: DatabaseError) {
                    trySend(false)
                }
            }
            connectedRef.addValueEventListener(listener)
            awaitClose { connectedRef.removeEventListener(listener) }
        }
    }

    /**
     * Registers Firebase `.info/connected` + `onDisconnect()` presence for the Target device.
     */
    fun attachPresence(deviceId: String, initialStatus: () -> DeviceStatus): (() -> Unit) {
        val db = database ?: return {}
        val statusRef = deviceRef(deviceId)?.child("status") ?: return {}
        val connectedRef = db.getReference(".info/connected")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) == true
                if (connected) {
                    statusRef.child("online").onDisconnect().setValue(false)
                    statusRef.child("lastSeen").onDisconnect().setValue(ServerValue.TIMESTAMP)
                    val current = initialStatus().copy(
                        online = true,
                        lastSeen = System.currentTimeMillis()
                    )
                    statusRef.setValue(current)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Presence listener cancelled: ${error.message}")
            }
        }
        connectedRef.addValueEventListener(listener)
        return {
            connectedRef.removeEventListener(listener)
        }
    }

    suspend fun publishStatus(deviceId: String, status: DeviceStatus) {
        val statusRef = deviceRef(deviceId)?.child("status") ?: return
        try {
            statusRef.setValue(status.copy(lastSeen = System.currentTimeMillis())).await()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to publish status: ${t.message}")
        }
    }

    suspend fun markOffline(deviceId: String) {
        val statusRef = deviceRef(deviceId)?.child("status") ?: return
        try {
            statusRef.updateChildren(
                mapOf(
                    "online" to false,
                    "lastSeen" to ServerValue.TIMESTAMP
                )
            ).await()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to mark offline: ${t.message}")
        }
    }

    fun observeDeviceStatus(deviceId: String): Flow<DeviceStatus?> {
        val statusRef = deviceRef(deviceId)?.child("status") ?: return flowOf(null)
        return callbackFlow {
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val status = snapshot.getValue(DeviceStatus::class.java)
                    trySend(status)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "observeDeviceStatus cancelled: ${error.message}")
                }
            }
            statusRef.addValueEventListener(listener)
            awaitClose { statusRef.removeEventListener(listener) }
        }
    }

    fun observeCommandHistory(deviceId: String, limit: Int = 20): Flow<List<RemoteCommand>> {
        val commandsRef = deviceRef(deviceId)?.child("commands") ?: return flowOf(emptyList())
        return callbackFlow {
            val query = commandsRef.orderByChild("createdAt").limitToLast(limit)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = snapshot.children.mapNotNull { child ->
                        child.getValue(RemoteCommand::class.java)?.let { cmd ->
                            if (cmd.id.isBlank()) cmd.copy(id = child.key.orEmpty()) else cmd
                        }
                    }.sortedByDescending { it.createdAt }
                    trySend(list)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "observeCommandHistory cancelled: ${error.message}")
                }
            }
            query.addValueEventListener(listener)
            awaitClose { query.removeEventListener(listener) }
        }
    }

    suspend fun sendCommand(
        deviceId: String,
        pin: String,
        action: CommandAction,
        value: String
    ): Result<RemoteCommand> {
        val commandsRef = deviceRef(deviceId)?.child("commands")
            ?: return Result.failure(IllegalStateException("Firebase is not configured. Replace app/google-services.json."))

        val cmdId = commandsRef.push().key ?: UUID.randomUUID().toString()
        val command = RemoteCommand(
            id = cmdId,
            action = action.wireName,
            value = value,
            pin = pin.trim(),
            status = CommandStatus.PENDING.wireName,
            reason = "",
            createdAt = System.currentTimeMillis(),
            executedAt = 0L
        )
        return try {
            commandsRef.child(cmdId).setValue(command).await()
            Result.success(command)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun listenForPendingCommands(
        deviceId: String,
        onCommand: (RemoteCommand) -> Unit
    ): (() -> Unit) {
        val commandsRef = deviceRef(deviceId)?.child("commands") ?: return {}
        val query = commandsRef.orderByChild("status").equalTo(CommandStatus.PENDING.wireName)
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val cmd = snapshot.getValue(RemoteCommand::class.java) ?: return
                val resolved = if (cmd.id.isBlank()) cmd.copy(id = snapshot.key.orEmpty()) else cmd
                if (resolved.statusEnum() == CommandStatus.PENDING) {
                    onCommand(resolved)
                }
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                val cmd = snapshot.getValue(RemoteCommand::class.java) ?: return
                val resolved = if (cmd.id.isBlank()) cmd.copy(id = snapshot.key.orEmpty()) else cmd
                if (resolved.statusEnum() == CommandStatus.PENDING) {
                    onCommand(resolved)
                }
            }

            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "listenForPendingCommands cancelled: ${error.message}")
            }
        }
        query.addChildEventListener(listener)
        return { query.removeEventListener(listener) }
    }

    suspend fun updateCommandResult(
        deviceId: String,
        commandId: String,
        status: CommandStatus,
        reason: String = ""
    ) {
        val cmdRef = deviceRef(deviceId)?.child("commands")?.child(commandId) ?: return
        try {
            cmdRef.updateChildren(
                mapOf(
                    "status" to status.wireName,
                    "reason" to reason,
                    "executedAt" to System.currentTimeMillis()
                )
            ).await()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to update command result: ${t.message}")
        }
    }

    companion object {
        private const val TAG = "FirebaseRepository"

        fun checkFirebaseConfigured(context: Context): Boolean {
            return try {
                val options = FirebaseOptions.fromResource(context) ?: return false
                val projectId = options.projectId.orEmpty()
                val dbUrl = options.databaseUrl.orEmpty()
                val apiKey = options.apiKey
                projectId.isNotBlank() &&
                    !projectId.contains("your-project-id", ignoreCase = true) &&
                    !apiKey.contains("PLACEHOLDER", ignoreCase = true) &&
                    dbUrl.startsWith("https://") &&
                    !dbUrl.contains("your-project-id", ignoreCase = true)
            } catch (_: Throwable) {
                false
            }
        }
    }
}
