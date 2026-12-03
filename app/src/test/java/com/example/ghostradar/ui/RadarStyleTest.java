package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RadarStyleTest {

    @Test
    public void dimensionsMatchChosenRadarDesign() {
        assertEquals(220, RadarStyle.DIAMETER_DP);
        assertEquals(16, RadarStyle.MARGIN_DP);
        assertEquals(4, RadarStyle.RING_COUNT);
        assertEquals(1, RadarStyle.RING_STROKE_DP);
        assertEquals(1, RadarStyle.CROSS_STROKE_DP);
        assertEquals(2, RadarStyle.SWEEP_STROKE_DP);
        assertEquals(5, RadarStyle.BLIP_RADIUS_DP);
        assertEquals(16, RadarStyle.TEXT_SIZE_SP);
        assertEquals(8, RadarStyle.TEXT_GAP_DP);
        assertEquals(2_000, RadarStyle.SWEEP_PERIOD_MS);
        assertEquals(50, RadarStyle.SWEEP_REFRESH_MS);
    }

    @Test
    public void colorsMatchChosenPalette() {
        assertEquals(0x99000000, RadarStyle.BACKGROUND_ARGB);
        assertEquals(0x6666CCFF, RadarStyle.RING_COLOR_ARGB);
        assertEquals(0x3366CCFF, RadarStyle.CROSS_COLOR_ARGB);
        assertEquals(0xCC66CCFF, RadarStyle.SWEEP_COLOR_ARGB);
        assertEquals(0xFFFF3333, RadarStyle.BLIP_COLOR_ARGB);
        assertEquals(0xFFFFFFFF, RadarStyle.TEXT_COLOR_ARGB);
    }
}
