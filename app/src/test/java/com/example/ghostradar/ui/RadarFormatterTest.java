package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class RadarFormatterTest {

    @Test
    public void roundsDistanceToNearestMeter() {
        assertEquals("37 m", RadarFormatter.formatDistance(36.6, 100.0, true));
        assertEquals("36 m", RadarFormatter.formatDistance(36.4, 100.0, true));
    }

    @Test
    public void exactRangeStillShowsNumericDistance() {
        assertEquals("100 m", RadarFormatter.formatDistance(100.0, 100.0, true));
    }

    @Test
    public void beyondRangeShowsLowerBound() {
        assertEquals("> 100 m", RadarFormatter.formatDistance(100.1, 100.0, true));
        assertEquals("> 50 m", RadarFormatter.formatDistance(80.0, 50.0, true));
    }

    @Test
    public void hiddenDistanceProducesEmptyLabel() {
        assertEquals("", RadarFormatter.formatDistance(36.6, 100.0, false));
    }

    @Test
    public void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> RadarFormatter.formatDistance(-1.0, 100.0, true));
        assertThrows(IllegalArgumentException.class,
                () -> RadarFormatter.formatDistance(Double.NaN, 100.0, true));
        assertThrows(IllegalArgumentException.class,
                () -> RadarFormatter.formatDistance(10.0, 0.0, true));
        assertThrows(IllegalArgumentException.class,
                () -> RadarFormatter.formatDistance(10.0, Double.NaN, true));
    }
}
