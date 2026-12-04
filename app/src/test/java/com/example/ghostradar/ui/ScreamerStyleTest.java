package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class ScreamerStyleTest {

    @Test
    public void visualConstantsMatchChosenDesign() {
        assertEquals(0xFF05070A, ScreamerStyle.BACKGROUND_ARGB);
        assertEquals(0xFFE8F4FF, ScreamerStyle.GHOST_ARGB);
        assertEquals(0xFF05070A, ScreamerStyle.FEATURE_ARGB);
        assertEquals(0xCCFF1A1A, ScreamerStyle.GLITCH_ARGB);
        assertEquals(0xFFFF1A1A, ScreamerStyle.TEXT_ARGB);

        assertEquals(0.62f, ScreamerStyle.GHOST_WIDTH_RATIO, 0.0f);
        assertEquals(0.16f, ScreamerStyle.GHOST_TOP_RATIO, 0.0f);
        assertEquals(0.56f, ScreamerStyle.GHOST_HEIGHT_RATIO, 0.0f);
        assertEquals(0.09f, ScreamerStyle.EYE_RADIUS_RATIO, 0.0f);
        assertEquals(0.18f, ScreamerStyle.EYE_X_OFFSET_RATIO, 0.0f);
        assertEquals(0.30f, ScreamerStyle.EYE_Y_OFFSET_RATIO, 0.0f);
        assertEquals(0.30f, ScreamerStyle.MOUTH_WIDTH_RATIO, 0.0f);
        assertEquals(0.12f, ScreamerStyle.MOUTH_HEIGHT_RATIO, 0.0f);
        assertEquals(0.64f, ScreamerStyle.MOUTH_Y_OFFSET_RATIO, 0.0f);

        assertEquals(32, ScreamerStyle.TEXT_SIZE_SP);
        assertEquals(48, ScreamerStyle.TEXT_MARGIN_DP);
        assertEquals(6, ScreamerStyle.GLITCH_BAND_COUNT);
        assertEquals(4, ScreamerStyle.GLITCH_BAND_HEIGHT_DP);
        assertEquals(700, ScreamerStyle.PULSE_PERIOD_MS);
        assertEquals(0.97f, ScreamerStyle.PULSE_MIN_SCALE, 0.0f);
        assertEquals(1.03f, ScreamerStyle.PULSE_MAX_SCALE, 0.0f);
    }

    @Test
    public void vibrationPatternAlternatesPulsesAndReturnsDefensiveCopy() {
        long[] expected = {
                0L,
                250L, 100L,
                250L, 100L,
                250L, 100L,
                250L, 100L,
                250L, 100L,
                250L
        };

        assertArrayEquals(expected, ScreamerStyle.vibrationPattern());
        assertEquals(0, ScreamerStyle.VIBRATION_REPEAT_INDEX);
        assertEquals(250, ScreamerStyle.VIBRATION_ON_MS);
        assertEquals(100, ScreamerStyle.VIBRATION_OFF_MS);

        long[] copy = ScreamerStyle.vibrationPattern();
        copy[0] = 99L;
        assertEquals(0L, ScreamerStyle.vibrationPattern()[0]);
    }
}
