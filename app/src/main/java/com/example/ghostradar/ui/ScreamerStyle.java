package com.example.ghostradar.ui;

/**
 * Constantes visuelles et sensorielles du Screamer, sans dépendance Android.
 *
 * <p>Les ratios sont relatifs à la largeur (X) ou à la hauteur (Y) de la vue
 * afin que le visage reste proportionné sur toutes les tailles d'écran.</p>
 */
public final class ScreamerStyle {

    public static final int BACKGROUND_ARGB = 0xFF05070A;
    public static final int GHOST_ARGB = 0xFFE8F4FF;
    public static final int FEATURE_ARGB = 0xFF05070A;
    public static final int GLITCH_ARGB = 0xCCFF1A1A;
    public static final int TEXT_ARGB = 0xFFFF1A1A;

    public static final float GHOST_WIDTH_RATIO = 0.62f;
    public static final float GHOST_TOP_RATIO = 0.16f;
    public static final float GHOST_HEIGHT_RATIO = 0.56f;
    public static final float EYE_RADIUS_RATIO = 0.09f;
    public static final float EYE_X_OFFSET_RATIO = 0.18f;
    public static final float EYE_Y_OFFSET_RATIO = 0.30f;
    public static final float MOUTH_WIDTH_RATIO = 0.30f;
    public static final float MOUTH_HEIGHT_RATIO = 0.12f;
    public static final float MOUTH_Y_OFFSET_RATIO = 0.64f;

    public static final int TEXT_SIZE_SP = 32;
    public static final int TEXT_MARGIN_DP = 48;
    public static final int GLITCH_BAND_COUNT = 6;
    public static final int GLITCH_BAND_HEIGHT_DP = 4;
    public static final int PULSE_PERIOD_MS = 700;
    public static final float PULSE_MIN_SCALE = 0.97f;
    public static final float PULSE_MAX_SCALE = 1.03f;

    public static final int VIBRATION_ON_MS = 250;
    public static final int VIBRATION_OFF_MS = 100;
    public static final int VIBRATION_REPEAT_INDEX = 0;

    private static final long[] VIBRATION_PATTERN = {
            0L,
            VIBRATION_ON_MS, VIBRATION_OFF_MS,
            VIBRATION_ON_MS, VIBRATION_OFF_MS,
            VIBRATION_ON_MS, VIBRATION_OFF_MS,
            VIBRATION_ON_MS, VIBRATION_OFF_MS,
            VIBRATION_ON_MS, VIBRATION_OFF_MS,
            VIBRATION_ON_MS
    };

    private ScreamerStyle() {
    }

    /**
     * @return copie défensive du motif de vibration, répété depuis
     *         {@link #VIBRATION_REPEAT_INDEX}
     */
    public static long[] vibrationPattern() {
        return VIBRATION_PATTERN.clone();
    }
}
