package com.remotetoggle.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.remotetoggle.app.data.local.PreferencesRepository
import com.remotetoggle.app.data.model.AppRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val supported = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON"
        )
        if (action !in supported) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context.applicationContext).getPreferences()
                if (prefs.role == AppRole.TARGET) {
                    TargetKeepAliveService.start(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
