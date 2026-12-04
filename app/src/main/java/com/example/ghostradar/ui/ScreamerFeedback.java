package com.example.ghostradar.ui;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import com.example.ghostradar.domain.config.GameConfig;

/**
 * Retours sensoriels du Screamer : son système et vibration.
 *
 * <p>Le son est un {@link ToneGenerator} sur le canal alarme, borné à la durée
 * configurée du Screamer. La vibration suit le motif pulsé de
 * {@link ScreamerStyle} et est annulée dès la sortie de l'état. Les deux
 * retours sont soumis aux drapeaux de {@link GameConfig} et tolèrent les
 * appareils sans vibreur ou sans audio.</p>
 */
public final class ScreamerFeedback {

    private static final String TAG = "GhostRadar";
    private static final int TONE_VOLUME = 100;

    private final GameConfig config;
    private final Vibrator vibrator;

    private ToneGenerator tone;
    private boolean active;

    public ScreamerFeedback(Context context, GameConfig config) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        this.config = config;
        this.vibrator = (Vibrator) context.getApplicationContext()
                .getSystemService(Context.VIBRATOR_SERVICE);
    }

    /** Démarre le son et la vibration si les drapeaux l'autorisent. */
    public void start() {
        if (active) {
            return;
        }
        active = true;
        startVibration();
        startTone();
    }

    /** Arrête immédiatement le son et la vibration. */
    public void stop() {
        active = false;
        stopTone();
        if (vibrator != null) {
            vibrator.cancel();
        }
    }

    /** Libère les ressources audio ; identique à {@link #stop()}. */
    public void release() {
        stop();
    }

    private void startVibration() {
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        if (!config.isVibrationEnabled() || !config.isScreamerVibrationEnabled()) {
            return;
        }
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(
                    ScreamerStyle.vibrationPattern(),
                    ScreamerStyle.VIBRATION_REPEAT_INDEX));
        } catch (RuntimeException e) {
            Log.w(TAG, "Vibration du Screamer indisponible", e);
        }
    }

    private void startTone() {
        int durationMs = (int) Math.max(1L,
                Math.round(config.getScreamerDurationS() * 1_000.0));
        try {
            tone = new ToneGenerator(AudioManager.STREAM_ALARM, TONE_VOLUME);
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, durationMs);
        } catch (RuntimeException e) {
            Log.w(TAG, "Son du Screamer indisponible", e);
            stopTone();
        }
    }

    private void stopTone() {
        if (tone == null) {
            return;
        }
        try {
            tone.stopTone();
        } catch (RuntimeException e) {
            Log.w(TAG, "Arrêt du son du Screamer impossible", e);
        } finally {
            tone.release();
            tone = null;
        }
    }
}
