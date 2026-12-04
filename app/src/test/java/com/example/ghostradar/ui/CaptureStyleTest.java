package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CaptureStyleTest {

    @Test
    public void colorsMatchChosenPalette() {
        assertEquals(0xB3000000, CaptureStyle.BACKGROUND_ARGB);
        assertEquals(0xFF66CCFF, CaptureStyle.RETICLE_ARGB);
        assertEquals(0xFFFF3333, CaptureStyle.TARGET_ARGB);
        assertEquals(0xFF33FF66, CaptureStyle.LOCKED_ARGB);
        assertEquals(0xFFFFAA33, CaptureStyle.WARNING_ARGB);
        assertEquals(0xCC33FF66, CaptureStyle.BEAM_LOCKED_ARGB);
        assertEquals(0x66FF3333, CaptureStyle.BEAM_UNLOCKED_ARGB);
        assertEquals(0x66000000, CaptureStyle.PROGRESS_BACKGROUND_ARGB);
        assertEquals(0xFF66CCFF, CaptureStyle.PROGRESS_ARGB);
        assertEquals(0xFFFFFFFF, CaptureStyle.TEXT_ARGB);
    }

    @Test
    public void dimensionsMatchChosenDesign() {
        assertEquals(28, CaptureStyle.RETICLE_RADIUS_DP);
        assertEquals(2, CaptureStyle.RETICLE_STROKE_DP);
        assertEquals(24, CaptureStyle.TARGET_RADIUS_DP);
        assertEquals(4.0f, CaptureStyle.TARGET_OFFSET_DP_PER_DEG, 0.0f);
        assertEquals(180, CaptureStyle.TARGET_OFFSET_MAX_DP);
        assertEquals(0.72f, CaptureStyle.PROGRESS_WIDTH_RATIO, 0.0f);
        assertEquals(10, CaptureStyle.PROGRESS_HEIGHT_DP);
        assertEquals(132, CaptureStyle.PROGRESS_BOTTOM_MARGIN_DP);
        assertEquals(24, CaptureStyle.TITLE_SIZE_SP);
        assertEquals(16, CaptureStyle.TEXT_SIZE_SP);
        assertEquals(24, CaptureStyle.TEXT_MARGIN_DP);
        assertEquals(800, CaptureStyle.PULSE_PERIOD_MS);
        assertEquals(16, CaptureStyle.FRAME_INTERVAL_MS);
    }
}
