package com.example.ghostradar.ui;

/**
 * Constantes sensorielles des retours de jeu, sans dépendance Android.
 *
 * <p>Les motifs de vibration alternent durée d'attente, vibration et silence ;
 * ils sont renvoyés par copie défensive. Les tonalités système sont choisies
 * dans {@code GameFeedback} ; cette classe ne fixe que leur durée et le
 * volume.</p>
 */
public final class FeedbackStyle {

    public static final int TONE_VOLUME = 100;

    public static final int SPAWN_VIBRATION_MS = 80;
    public static final int MINE_VIBRATION_ON_MS = 150;
    public static final int MINE_VIBRATION_OFF_MS = 100;
    public static final int CAPTURE_SUCCESS_VIBRATION_ON_MS = 60;
    public static final int CAPTURE_SUCCESS_VIBRATION_OFF_MS = 50;
    public static final int CAPTURE_SUCCESS_VIBRATION_FINAL_MS = 120;
    public static final int CAPTURE_FAILURE_VIBRATION_MS = 350;

    public static final int SPAWN_TONE_DURATION_MS = 120;
    public static final int MINE_STUN_TONE_DURATION_MS = 250;
    public static final int CAPTURE_SUCCESS_TONE_DURATION_MS = 300;
    public static final int CAPTURE_FAILURE_TONE_DURATION_MS = 400;

    private static final long[] SPAWN_PATTERN = {
            0L, SPAWN_VIBRATION_MS
    };
    private static final long[] MINE_STUN_PATTERN = {
            0L, MINE_VIBRATION_ON_MS, MINE_VIBRATION_OFF_MS,
            MINE_VIBRATION_ON_MS
    };
    private static final long[] CAPTURE_SUCCESS_PATTERN = {
            0L,
            CAPTURE_SUCCESS_VIBRATION_ON_MS, CAPTURE_SUCCESS_VIBRATION_OFF_MS,
            CAPTURE_SUCCESS_VIBRATION_ON_MS, CAPTURE_SUCCESS_VIBRATION_OFF_MS,
            CAPTURE_SUCCESS_VIBRATION_FINAL_MS
    };
    private static final long[] CAPTURE_FAILURE_PATTERN = {
            0L, CAPTURE_FAILURE_VIBRATION_MS
    };

    private FeedbackStyle() {
    }

    /**
     * @return copie défensive du motif de vibration de l'événement
     * @throws IllegalArgumentException si l'événement est nul
     */
    public static long[] vibrationPattern(FeedbackEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null");
        }
        switch (event) {
            case SPAWN:
                return SPAWN_PATTERN.clone();
            case MINE_STUN:
                return MINE_STUN_PATTERN.clone();
            case CAPTURE_SUCCESS:
                return CAPTURE_SUCCESS_PATTERN.clone();
            case CAPTURE_FAILURE:
                return CAPTURE_FAILURE_PATTERN.clone();
            default:
                throw new IllegalArgumentException("unknown feedback event: " + event);
        }
    }

    /**
     * @return durée de la tonalité système de l'événement, en millisecondes
     * @throws IllegalArgumentException si l'événement est nul
     */
    public static int toneDurationMs(FeedbackEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null");
        }
        switch (event) {
            case SPAWN:
                return SPAWN_TONE_DURATION_MS;
            case MINE_STUN:
                return MINE_STUN_TONE_DURATION_MS;
            case CAPTURE_SUCCESS:
                return CAPTURE_SUCCESS_TONE_DURATION_MS;
            case CAPTURE_FAILURE:
                return CAPTURE_FAILURE_TONE_DURATION_MS;
            default:
                throw new IllegalArgumentException("unknown feedback event: " + event);
        }
    }
}
