package com.example.ghostradar.ui;

/**
 * Constantes visuelles du radar fantasmagorique, sans dépendance Android.
 */
public final class RadarStyle {

    public static final int DIAMETER_DP = 220;
    public static final int MARGIN_DP = 16;
    public static final int RING_COUNT = 4;
    public static final int RING_STROKE_DP = 1;
    public static final int CROSS_STROKE_DP = 1;
    public static final int SWEEP_STROKE_DP = 2;
    public static final int BLIP_RADIUS_DP = 5;
    public static final int TEXT_SIZE_SP = 16;
    public static final int TEXT_GAP_DP = 8;
    public static final int SWEEP_PERIOD_MS = 2_000;
    public static final int SWEEP_REFRESH_MS = 50;

    public static final int BACKGROUND_ARGB = 0x99000000;
    public static final int RING_COLOR_ARGB = 0x6666CCFF;
    public static final int CROSS_COLOR_ARGB = 0x3366CCFF;
    public static final int SWEEP_COLOR_ARGB = 0xCC66CCFF;
    public static final int BLIP_COLOR_ARGB = 0xFFFF3333;
    public static final int TEXT_COLOR_ARGB = 0xFFFFFFFF;

    private RadarStyle() {
    }
}
