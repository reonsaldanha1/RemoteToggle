package com.remotetoggle.app.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Plays the default ringtone at 100% alarm volume even when the device is on Silent/Vibrate,
 * and restores the previous alarm volume once stopped.
 */
object RingtoneAlarmManager {

    private var ringtone: Ringtone? = null
    private var previousAlarmVolume: Int? = null
    private var onStateChanged: ((Boolean) -> Unit)? = null

    private val _isRinging = MutableStateFlow(false)
    val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

    fun setStateListener(listener: ((Boolean) -> Unit)?) {
        onStateChanged = listener
    }

    @Synchronized
    fun startRinging(context: Context): Result<String> {
        return try {
            stopRinging(context)
            val appCtx = context.applicationContext
            val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

            previousAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val maxAlarm = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            am.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0)

            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            val rt = RingtoneManager.getRingtone(appCtx, uri)
                ?: return Result.failure(IllegalStateException("No default ringtone available"))

            rt.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rt.isLooping = true
            }
            rt.play()
            ringtone = rt
            _isRinging.value = true
            onStateChanged?.invoke(true)
            Result.success("Emergency ring started")
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    @Synchronized
    fun stopRinging(context: Context) {
        val wasRinging = _isRinging.value
        try {
            ringtone?.stop()
        } catch (_: Throwable) {
            // Ignore
        }
        ringtone = null

        previousAlarmVolume?.let { prev ->
            try {
                val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
            } catch (_: Throwable) {
                // Ignore
            }
        }
        previousAlarmVolume = null
        _isRinging.value = false
        if (wasRinging) {
            onStateChanged?.invoke(false)
        }
    }
}
