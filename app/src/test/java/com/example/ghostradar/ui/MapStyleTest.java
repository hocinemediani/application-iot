package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MapStyleTest {

    @Test
    public void dimensionsMatchChosenMapDesign() {
        assertEquals(24, MapStyle.PADDING_DP);
        assertEquals(2, MapStyle.OUTER_STROKE_DP);
        assertEquals(1, MapStyle.OBSTACLE_STROKE_DP);
        assertEquals(1, MapStyle.ZONE_STROKE_DP);
        assertEquals(2, MapStyle.PLAYER_STROKE_DP);
        assertEquals(6, MapStyle.PLAYER_RADIUS_DP);
        assertEquals(16, MapStyle.HEADING_ARROW_LENGTH_DP);
        assertEquals(6, MapStyle.HEADING_ARROW_HEAD_DP);
        assertEquals(4, MapStyle.MINE_RADIUS_DP);
        assertEquals(1, MapStyle.MINE_STROKE_DP);
        assertEquals(320, MapStyle.DEFAULT_SIZE_DP);
    }

    @Test
    public void colorsMatchChosenPalette() {
        assertEquals(0xCC000000, MapStyle.BACKGROUND_ARGB);
        assertEquals(0x1100FFCC, MapStyle.OUTER_FILL_ARGB);
        assertEquals(0xFF66CCFF, MapStyle.OUTER_STROKE_ARGB);
        assertEquals(0x55FF3333, MapStyle.OBSTACLE_FILL_ARGB);
        assertEquals(0xCCFF6666, MapStyle.OBSTACLE_STROKE_ARGB);
        assertEquals(0x33B366FF, MapStyle.ZONE_FILL_ARGB);
        assertEquals(0xCCB366FF, MapStyle.ZONE_STROKE_ARGB);
        assertEquals(0xFF33FF66, MapStyle.PLAYER_FILL_ARGB);
        assertEquals(0xFFFFFFFF, MapStyle.PLAYER_STROKE_ARGB);
        assertEquals(0xFFFF3333, MapStyle.MINE_FILL_ARGB);
        assertEquals(0xFFFFFFFF, MapStyle.MINE_STROKE_ARGB);
    }
}
