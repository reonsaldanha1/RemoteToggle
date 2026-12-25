package com.remotetoggle.app.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Speaks a text message aloud on the Target phone at clear volume using Android TextToSpeech.
 */
object TtsSpeaker {

    suspend fun speak(context: Context, message: String): Result<String> {
        val clean = message.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message is empty"))
        }

        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am?.let {
            val maxMusic = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (maxMusic * 0.85f).roundToInt().coerceAtLeast(1)
            if (it.getStreamVolume(AudioManager.STREAM_MUSIC) < target) {
                runCatching { it.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
            }
        }

        var engine: TextToSpeech? = null
        val initOk = withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine { cont ->
                engine = TextToSpeech(appCtx) { status ->
                    if (cont.isActive) {
                        cont.resume(status == TextToSpeech.SUCCESS)
                    }
                }
                cont.invokeOnCancellation {
                    runCatching { engine?.shutdown() }
                }
            }
        } ?: false

        val tts = engine ?: return Result.failure(IllegalStateException("TTS engine failed to initialize"))
        if (!initOk) {
            runCatching { tts.shutdown() }
            return Result.failure(IllegalStateException("TTS initialization failed"))
        }

        return try {
            tts.language = Locale.getDefault()
            tts.setSpeechRate(0.95f)
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            val code = tts.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "remotetoggle_tts_${System.currentTimeMillis()}")
            if (code == TextToSpeech.SUCCESS) {
                Result.success("Speaking message")
            } else {
                Result.failure(IllegalStateException("TTS speak failed ($code)"))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
