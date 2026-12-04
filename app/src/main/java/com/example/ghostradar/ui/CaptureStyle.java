package com.example.ghostradar.ui;

/**
 * Constantes visuelles de l'écran de capture, sans dépendance Android.
 */
public final class CaptureStyle {

    public static final int BACKGROUND_ARGB = 0xB3000000;
    public static final int RETICLE_ARGB = 0xFF66CCFF;
    public static final int TARGET_ARGB = 0xFFFF3333;
    public static final int LOCKED_ARGB = 0xFF33FF66;
    public static final int WARNING_ARGB = 0xFFFFAA33;
    public static final int BEAM_LOCKED_ARGB = 0xCC33FF66;
    public static final int BEAM_UNLOCKED_ARGB = 0x66FF3333;
    public static final int PROGRESS_BACKGROUND_ARGB = 0x66000000;
    public static final int PROGRESS_ARGB = 0xFF66CCFF;
    public static final int TEXT_ARGB = 0xFFFFFFFF;

    public static final int RETICLE_RADIUS_DP = 28;
    public static final int RETICLE_STROKE_DP = 2;
    public static final int TARGET_RADIUS_DP = 24;
    public static final float TARGET_OFFSET_DP_PER_DEG = 4.0f;
    public static final int TARGET_OFFSET_MAX_DP = 180;
    public static final float PROGRESS_WIDTH_RATIO = 0.72f;
    public static final int PROGRESS_HEIGHT_DP = 10;
    public static final int PROGRESS_BOTTOM_MARGIN_DP = 132;
    public static final int TITLE_SIZE_SP = 24;
    public static final int TEXT_SIZE_SP = 16;
    public static final int TEXT_MARGIN_DP = 24;
    public static final int PULSE_PERIOD_MS = 800;
    public static final int FRAME_INTERVAL_MS = 16;

    private CaptureStyle() {
    }
}
