package dev.lowbattery.countdown;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

/**
 * Optional vibration and sound (both off by default; the app is silent unless asked otherwise):
 * a longer cue when an alert starts, and a short tick every second in the last 10 seconds.
 */
final class AlertFeedback {
    static final String PREF_VIBRATE = "vibrate";
    static final String PREF_SOUND = "sound";
    static final int LAST_SECONDS = 10;

    private static ToneGenerator tone;

    private AlertFeedback() {}

    static boolean vibrate(Context c) { return Monitor.prefs(c).getBoolean(PREF_VIBRATE, false); }
    static boolean sound(Context c) { return Monitor.prefs(c).getBoolean(PREF_SOUND, false); }

    private static final AudioAttributes ALARM = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();

    /** The warning or the countdown just appeared. */
    static void alertStarted(Context c) {
        if (vibrate(c)) vib(c, VibrationEffect.createWaveform(new long[]{0, 500, 250, 500}, -1));
        if (sound(c)) beep(ToneGenerator.TONE_PROP_BEEP2, 400);
    }

    /** Called once per second of the countdown with the seconds left. */
    static void tick(Context c, int secondsLeft) {
        if (secondsLeft <= 0 || secondsLeft > LAST_SECONDS) return;
        if (vibrate(c)) vib(c, VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE));
        if (sound(c)) beep(ToneGenerator.TONE_PROP_BEEP, 120);
    }

    /** The alert was closed or the charger plugged in. */
    static void stop(Context c) {
        try {
            Vibrator v = c.getSystemService(Vibrator.class);
            if (v != null) v.cancel();
        } catch (Exception ignored) {}
        if (tone != null) {
            tone.release();
            tone = null;
        }
    }

    private static void vib(Context c, VibrationEffect e) {
        try {
            Vibrator v = c.getSystemService(Vibrator.class);
            if (v != null && v.hasVibrator()) v.vibrate(e, ALARM);
        } catch (Exception ex) {
            Log.w(WatchService.TAG, "vibrate", ex);
        }
    }

    private static void beep(int toneType, int ms) {
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_ALARM, 90);
            tone.startTone(toneType, ms);
        } catch (Exception ex) {
            Log.w(WatchService.TAG, "beep", ex);
        }
    }
}
