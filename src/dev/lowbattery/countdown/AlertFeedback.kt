package dev.lowbattery.countdown

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log

/**
 * Optional vibration and sound (both off by default; the app is silent unless asked otherwise):
 * a longer cue when an alert starts, and a short tick every second in the last 10 seconds.
 */
object AlertFeedback {
    const val PREF_VIBRATE = "vibrate"
    const val PREF_SOUND = "sound"
    const val LAST_SECONDS = 10

    private var tone: ToneGenerator? = null

    private val ALARM: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun vibrate(c: Context) = Monitor.prefs(c).getBoolean(PREF_VIBRATE, false)
    fun sound(c: Context) = Monitor.prefs(c).getBoolean(PREF_SOUND, false)

    /** The warning or the countdown just appeared. */
    fun alertStarted(c: Context) {
        if (vibrate(c)) vib(c, VibrationEffect.createWaveform(longArrayOf(0, 500, 250, 500), -1))
        if (sound(c)) beep(ToneGenerator.TONE_PROP_BEEP2, 400)
    }

    /** Called once per second of the countdown with the seconds left. */
    fun tick(c: Context, secondsLeft: Int) {
        if (secondsLeft <= 0 || secondsLeft > LAST_SECONDS) return
        if (vibrate(c)) vib(c, VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
        if (sound(c)) beep(ToneGenerator.TONE_PROP_BEEP, 120)
    }

    /** The alert was closed or the charger plugged in. */
    fun stop(c: Context) {
        try {
            c.getSystemService(Vibrator::class.java)?.cancel()
        } catch (_: Exception) {
        }
        tone?.release()
        tone = null
    }

    private fun vib(c: Context, e: VibrationEffect) {
        try {
            val v = c.getSystemService(Vibrator::class.java)
            // VibrationAttributes would need API 33; AudioAttributes still works everywhere.
            @Suppress("DEPRECATION")
            if (v != null && v.hasVibrator()) v.vibrate(e, ALARM)
        } catch (ex: Exception) {
            Log.w(WatchService.TAG, "vibrate", ex)
        }
    }

    private fun beep(toneType: Int, ms: Int) {
        try {
            val t = tone ?: ToneGenerator(AudioManager.STREAM_ALARM, 90).also { tone = it }
            t.startTone(toneType, ms)
        } catch (ex: Exception) {
            Log.w(WatchService.TAG, "beep", ex)
        }
    }
}
