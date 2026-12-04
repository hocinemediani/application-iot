package com.example.ghostradar.ui;

/**
 * Constantes visuelles de la carte 2D, sans dépendance Android.
 */
public final class MapStyle {

    public static final int PADDING_DP = 24;
    public static final int DEFAULT_SIZE_DP = 320;

    public static final int OUTER_STROKE_DP = 2;
    public static final int OBSTACLE_STROKE_DP = 1;
    public static final int ZONE_STROKE_DP = 1;
    public static final int PLAYER_STROKE_DP = 2;
    public static final int PLAYER_RADIUS_DP = 6;
    public static final int HEADING_ARROW_LENGTH_DP = 16;
    public static final int HEADING_ARROW_HEAD_DP = 6;
    public static final int MINE_RADIUS_DP = 4;
    public static final int MINE_STROKE_DP = 1;
    public static final int MINE_STUN_HALO_RADIUS_DP = 14;
    public static final int MINE_STUN_HALO_STROKE_DP = 2;

    public static final int BACKGROUND_ARGB = 0xCC000000;
    public static final int OUTER_FILL_ARGB = 0x1100FFCC;
    public static final int OUTER_STROKE_ARGB = 0xFF66CCFF;
    public static final int OBSTACLE_FILL_ARGB = 0x55FF3333;
    public static final int OBSTACLE_STROKE_ARGB = 0xCCFF6666;
    public static final int ZONE_FILL_ARGB = 0x33B366FF;
    public static final int ZONE_STROKE_ARGB = 0xCCB366FF;
    public static final int PLAYER_FILL_ARGB = 0xFF33FF66;
    public static final int PLAYER_STROKE_ARGB = 0xFFFFFFFF;
    public static final int MINE_FILL_ARGB = 0xFFFF3333;
    public static final int MINE_STROKE_ARGB = 0xFFFFFFFF;
    public static final int MINE_STUN_HALO_ARGB = 0xFFFFAA33;

    private MapStyle() {
    }
}
