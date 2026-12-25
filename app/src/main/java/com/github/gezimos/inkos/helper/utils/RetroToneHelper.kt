package com.github.gezimos.inkos.helper.utils

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import com.github.gezimos.inkos.data.Prefs

/**
 * Lightweight 1990s piezo buzzer / PDA key-click generator using Android's ToneGenerator.
 * Requires zero audio assets or permissions and automatically stays silent when the device
 * is in Silent or Vibrate ringer mode.
 */
object RetroToneHelper {
    private const val TAG = "RetroToneHelper"
    private var lastToneMs: Long = 0L

    enum class ToneType(val toneId: Int, val durationMs: Int, val volume: Int) {
        KEY_CLICK(ToneGenerator.TONE_PROP_BEEP, 22, 32),
        PAGE_CHIRP(ToneGenerator.TONE_PROP_ACK, 30, 36),
        PAGER_ALERT(ToneGenerator.TONE_PROP_BEEP2, 55, 42)
    }

    fun playIfEnabled(context: Context?, type: ToneType) {
        val ctx = context?.applicationContext ?: return
        if (!Prefs(ctx).retroPagerBeepsEnabled) return
        playNow(ctx, type)
    }

    fun playPreview(context: Context?, type: ToneType = ToneType.PAGER_ALERT) {
        val ctx = context?.applicationContext ?: return
        playNow(ctx, type)
    }

    private fun playNow(ctx: Context, type: ToneType) {
        val now = System.currentTimeMillis()
        if (now - lastToneMs < 40L) return
        lastToneMs = now

        try {
            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return
            }
            val generator = ToneGenerator(AudioManager.STREAM_SYSTEM, type.volume)
            generator.startTone(type.toneId, type.durationMs)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try {
                    generator.release()
                } catch (_: Exception) {}
            }, type.durationMs + 80L)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play retro tone", e)
        }
    }
}
