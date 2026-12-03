package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class RadarSweepControllerTest {

    private static final long PERIOD_MS = 2_000L;

    @Test
    public void startsAtNorth() {
        RadarSweepController controller = new RadarSweepController(PERIOD_MS);

        assertEquals(0.0, controller.getAngleDeg(), 0.0);
    }

    @Test
    public void advancesProportionallyToElapsedTime() {
        RadarSweepController controller = new RadarSweepController(PERIOD_MS);

        controller.advance(500L);

        assertEquals(90.0, controller.getAngleDeg(), 0.0001);
    }

    @Test
    public void wrapsAfterOneFullPeriod() {
        RadarSweepController controller = new RadarSweepController(PERIOD_MS);

        controller.advance(2_500L);

        assertEquals(90.0, controller.getAngleDeg(), 0.0001);
    }

    @Test
    public void resetReturnsToNorth() {
        RadarSweepController controller = new RadarSweepController(PERIOD_MS);
        controller.advance(750L);

        controller.reset();

        assertEquals(0.0, controller.getAngleDeg(), 0.0);
    }

    @Test
    public void rejectsInvalidConfigurationAndNegativeDelta() {
        assertThrows(IllegalArgumentException.class, () -> new RadarSweepController(0L));
        assertThrows(IllegalArgumentException.class, () -> new RadarSweepController(-1L));

        RadarSweepController controller = new RadarSweepController(PERIOD_MS);
        assertThrows(IllegalArgumentException.class, () -> controller.advance(-1L));
    }
}
