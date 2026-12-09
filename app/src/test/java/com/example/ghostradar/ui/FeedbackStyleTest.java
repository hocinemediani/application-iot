package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class FeedbackStyleTest {

    @Test
    public void vibrationConstantsMatchChosenDesign() {
        assertEquals(80, FeedbackStyle.SPAWN_VIBRATION_MS);
        assertEquals(150, FeedbackStyle.MINE_VIBRATION_ON_MS);
        assertEquals(100, FeedbackStyle.MINE_VIBRATION_OFF_MS);
        assertEquals(60, FeedbackStyle.CAPTURE_SUCCESS_VIBRATION_ON_MS);
        assertEquals(50, FeedbackStyle.CAPTURE_SUCCESS_VIBRATION_OFF_MS);
        assertEquals(120, FeedbackStyle.CAPTURE_SUCCESS_VIBRATION_FINAL_MS);
        assertEquals(350, FeedbackStyle.CAPTURE_FAILURE_VIBRATION_MS);
        assertEquals(100, FeedbackStyle.TONE_VOLUME);
    }

    @Test
    public void spawnFeedbackMatchesChosenDesign() {
        assertArrayEquals(new long[]{0L, 80L},
                FeedbackStyle.vibrationPattern(FeedbackEvent.SPAWN));
        assertEquals(120, FeedbackStyle.toneDurationMs(FeedbackEvent.SPAWN));
    }

    @Test
    public void mineStunFeedbackMatchesChosenDesign() {
        assertArrayEquals(new long[]{0L, 150L, 100L, 150L},
                FeedbackStyle.vibrationPattern(FeedbackEvent.MINE_STUN));
        assertEquals(250, FeedbackStyle.toneDurationMs(FeedbackEvent.MINE_STUN));
    }

    @Test
    public void captureSuccessFeedbackMatchesChosenDesign() {
        assertArrayEquals(new long[]{0L, 60L, 50L, 60L, 50L, 120L},
                FeedbackStyle.vibrationPattern(FeedbackEvent.CAPTURE_SUCCESS));
        assertEquals(300, FeedbackStyle.toneDurationMs(FeedbackEvent.CAPTURE_SUCCESS));
    }

    @Test
    public void captureFailureFeedbackMatchesChosenDesign() {
        assertArrayEquals(new long[]{0L, 350L},
                FeedbackStyle.vibrationPattern(FeedbackEvent.CAPTURE_FAILURE));
        assertEquals(400, FeedbackStyle.toneDurationMs(FeedbackEvent.CAPTURE_FAILURE));
    }

    @Test
    public void patternsAreDefensiveCopies() {
        long[] pattern = FeedbackStyle.vibrationPattern(FeedbackEvent.MINE_STUN);

        pattern[1] = 99L;

        assertEquals(150L, FeedbackStyle.vibrationPattern(FeedbackEvent.MINE_STUN)[1]);
    }

    @Test
    public void rejectsNullEvent() {
        assertThrows(IllegalArgumentException.class,
                () -> FeedbackStyle.vibrationPattern(null));
        assertThrows(IllegalArgumentException.class,
                () -> FeedbackStyle.toneDurationMs(null));
    }
}
