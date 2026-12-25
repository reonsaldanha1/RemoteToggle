package com.remotetoggle.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class QsTileTarget(val labels: List<String>) {
    WIFI(listOf("wi-fi", "wifi", "internet")),
    MOBILE_DATA(listOf("mobile data", "cellular data", "data", "internet")),
    HOTSPOT(listOf("hotspot", "mobile hotspot", "wi-fi hotspot", "tethering")),
    BLUETOOTH(listOf("bluetooth")),
    AIRPLANE_MODE(listOf("airplane mode", "flight mode", "aeroplane mode")),
    LOCATION(listOf("location", "gps")),
    AUTO_ROTATE(listOf("auto-rotate", "auto rotate", "rotation")),
    DARK_MODE(listOf("dark theme", "dark mode", "night mode"))
}

class QuickSettingsAccessibilityService : AccessibilityService() {

    private val actionMutex = Mutex()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isRunning.value = true
        Log.i(TAG, "QuickSettingsAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Used on demand when toggling Quick Settings tiles
    }

    override fun onInterrupt() {
        Log.w(TAG, "QuickSettingsAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        _isRunning.value = false
    }

    fun lockScreen(): Result<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            if (ok) Result.success("Screen locked")
            else Result.failure(IllegalStateException("GLOBAL_ACTION_LOCK_SCREEN failed"))
        } else {
            Result.failure(IllegalStateException("Lock screen requires Android 9+"))
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun wakeScreenIfNeeded() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!pm.isInteractive) {
                val wakeLock = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "RemoteToggle:ScreenWake"
                )
                wakeLock.acquire(5_000L)
                delay(400)
                if (wakeLock.isHeld) {
                    wakeLock.release()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "WakeLock failed: ${t.message}")
        }
    }

    suspend fun toggleTile(target: QsTileTarget, desiredOn: Boolean?): Result<String> {
        return actionMutex.withLock {
            try {
                // Automatically wake the screen so Quick Settings tiles work even when screen is off
                wakeScreenIfNeeded()

                val expanded = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                if (!expanded) {
                    return@withLock Result.failure(IllegalStateException("Could not expand Quick Settings"))
                }
                delay(650)

                val directNode = findTileNode(target.labels)
                if (directNode == null) {
                    collapseShade()
                    return@withLock Result.failure(
                        IllegalStateException("Tile not found: ${target.name}")
                    )
                }

                // Android 12+ combines Wi-Fi and Mobile Data into an "Internet" tile
                val nodeText = combinedText(directNode)
                if (nodeText.contains("internet") &&
                    (target == QsTileTarget.WIFI || target == QsTileTarget.MOBILE_DATA)
                ) {
                    clickNodeOrParent(directNode)
                    delay(700)
                    val innerLabel = if (target == QsTileTarget.WIFI) {
                        listOf("wi-fi", "wifi")
                    } else {
                        listOf("mobile data", "cellular")
                    }
                    val panelNode = findSwitchInPanel(innerLabel)
                    if (panelNode != null) {
                        val shouldClick = desiredOn == null || isNodeCurrentlyOn(panelNode) != desiredOn
                        if (shouldClick) {
                            clickNodeOrParent(panelNode)
                            delay(350)
                        }
                        collapseShade(steps = 2)
                        return@withLock Result.success("Toggled ${target.name} via Internet panel")
                    } else {
                        collapseShade(steps = 2)
                        return@withLock Result.failure(
                            IllegalStateException("Switch inside Internet panel not found for ${target.name}")
                        )
                    }
                }

                val currentlyOn = isNodeCurrentlyOn(directNode)
                val shouldClick = desiredOn == null || currentlyOn == null || currentlyOn != desiredOn
                if (shouldClick) {
                    val clicked = clickNodeOrParent(directNode)
                    if (!clicked) {
                        collapseShade()
                        return@withLock Result.failure(
                            IllegalStateException("Tile found but not clickable: ${target.name}")
                        )
                    }
                    delay(450)
                }

                collapseShade()
                Result.success(
                    if (shouldClick) "Toggled ${target.name} tile" else "${target.name} already in desired state"
                )
            } catch (t: Throwable) {
                collapseShade()
                Result.failure(t)
            }
        }
    }

    private suspend fun collapseShade(steps: Int = 1) {
        repeat(steps) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(250)
        }
    }

    private fun collectRoots(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { roots.add(it) }
        windows?.forEach { window ->
            window.root?.let { root ->
                if (roots.none { it == root }) roots.add(root)
            }
        }
        return roots
    }

    private fun findTileNode(candidateLabels: List<String>): AccessibilityNodeInfo? {
        for (root in collectRoots()) {
            val found = searchTree(root) { node ->
                val text = combinedText(node)
                if (text.isBlank()) return@searchTree false
                val isClickableLike = node.isClickable || node.parent?.isClickable == true
                isClickableLike && candidateLabels.any { label -> text.contains(label) }
            }
            if (found != null) return found
        }
        return null
    }

    private fun findSwitchInPanel(candidateLabels: List<String>): AccessibilityNodeInfo? {
        for (root in collectRoots()) {
            val found = searchTree(root) { node ->
                val text = combinedText(node)
                if (text.isBlank()) return@searchTree false
                val isSwitchOrClickable =
                    node.className?.toString()?.contains("Switch", ignoreCase = true) == true ||
                        node.isCheckable ||
                        node.isClickable
                isSwitchOrClickable && candidateLabels.any { label -> text.contains(label) }
            }
            if (found != null) return found
        }
        return null
    }

    private fun searchTree(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) {
            val result = searchTree(node.getChild(i), predicate)
            if (result != null) return result
        }
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        var parent = node.parent
        var depth = 0
        while (parent != null && depth < 3) {
            if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            parent = parent.parent
            depth++
        }
        return false
    }

    private fun combinedText(node: AccessibilityNodeInfo): String {
        val parts = mutableListOf<String>()
        node.text?.toString()?.let { parts.add(it) }
        node.contentDescription?.toString()?.let { parts.add(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            node.stateDescription?.toString()?.let { parts.add(it) }
        }
        return parts.joinToString(" ").lowercase()
    }

    private fun isNodeCurrentlyOn(node: AccessibilityNodeInfo): Boolean? {
        val desc = combinedText(node)
        return when {
            desc.contains(" off") || desc.endsWith("off") || desc.contains("inactive") || desc.contains("disabled") -> false
            desc.contains(" on") || desc.endsWith("on") || desc.contains("connected") || desc.contains("active") -> true
            node.isCheckable -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    node.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE
                } else {
                    @Suppress("DEPRECATION")
                    node.isChecked
                }
            }
            else -> null
        }
    }

    companion object {
        private const val TAG = "QsA11yService"

        @Volatile
        private var instance: QuickSettingsAccessibilityService? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun getInstance(): QuickSettingsAccessibilityService? = instance
    }
}
