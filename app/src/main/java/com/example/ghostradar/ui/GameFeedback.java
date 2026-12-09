package com.example.ghostradar.ui;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import com.example.ghostradar.domain.config.GameConfig;

/**
 * Retours sonores et vibratoires courts des événements de jeu.
 *
 * <p>Chaque appel à {@link #play(FeedbackEvent)} déclenche une tonalité système
 * one-shot et, si les drapeaux l'autorisent, le motif de vibration de
 * {@link FeedbackStyle}. Le son est libéré automatiquement après sa durée ; un
 * nouvel événement remplace le précédent. Le Screamer conserve son propre
 * retour sensoriel et n'utilise pas cette classe.</p>
 */
public final class GameFeedback {

    private static final String TAG = "GhostRadar";
    private static final int TONE_RELEASE_DELAY_MS = 50;

    private final GameConfig config;
    private final Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable releaseTone = new Runnable() {
        @Override
        public void run() {
            stopTone();
        }
    };

    private ToneGenerator tone;

    public GameFeedback(Context context, GameConfig config) {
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

    /** Joue le retour associé à l'événement, en remplaçant le précédent. */
    public void play(FeedbackEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null");
        }
        playVibration(event);
        playTone(event);
    }

    /** Arrête immédiatement le son et la vibration en cours. */
    public void stop() {
        handler.removeCallbacks(releaseTone);
        stopTone();
        if (vibrator != null) {
            vibrator.cancel();
        }
    }

    /** Libère les ressources audio et vibratoires ; identique à {@link #stop()}. */
    public void release() {
        stop();
    }

    private void playVibration(FeedbackEvent event) {
        if (vibrator == null || !vibrator.hasVibrator() || !config.isVibrationEnabled()) {
            return;
        }
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(
                    FeedbackStyle.vibrationPattern(event), -1));
        } catch (RuntimeException e) {
            Log.w(TAG, "Vibration de feedback indisponible", e);
        }
    }

    private void playTone(FeedbackEvent event) {
        handler.removeCallbacks(releaseTone);
        stopTone();
        if (config.getSoundSource() != GameConfig.SoundSource.SYSTEM_DEFAULT) {
            return;
        }
        int durationMs = FeedbackStyle.toneDurationMs(event);
        try {
            tone = new ToneGenerator(audioStream(), FeedbackStyle.TONE_VOLUME);
            tone.startTone(toneType(event), durationMs);
            handler.postDelayed(releaseTone, durationMs + TONE_RELEASE_DELAY_MS);
        } catch (RuntimeException e) {
            Log.w(TAG, "Son de feedback indisponible", e);
            stopTone();
        }
    }

    private int audioStream() {
        switch (config.getSoundSource()) {
            case SYSTEM_DEFAULT:
            default:
                return AudioManager.STREAM_SYSTEM;
        }
    }

    private int toneType(FeedbackEvent event) {
        switch (event) {
            case SPAWN:
                return ToneGenerator.TONE_PROP_ACK;
            case MINE_STUN:
                return ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD;
            case CAPTURE_SUCCESS:
                return ToneGenerator.TONE_CDMA_CONFIRM;
            case CAPTURE_FAILURE:
                return ToneGenerator.TONE_PROP_NACK;
            default:
                throw new IllegalArgumentException("unknown feedback event: " + event);
        }
    }

    private void stopTone() {
        if (tone == null) {
            return;
        }
        try {
            tone.stopTone();
        } catch (RuntimeException e) {
            Log.w(TAG, "Arrêt du son de feedback impossible", e);
        } finally {
            tone.release();
            tone = null;
        }
    }
}
