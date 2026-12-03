package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.sensors.GpsSample;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class CartographyRecorderTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final long NANOS_PER_MS = 1_000_000L;
    private static final LatLon START = new LatLon(0.0, 0.0);

    @Test
    public void recordsFirstSampleImmediately() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();

        assertTrue(recorder.accept(sample(START, 0L)));
        assertEquals(1, recorder.getPointCount());
        assertEquals(START, recorder.getPoints().get(0));
    }

    @Test
    public void ignoresSamplesWhileStopped() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());

        assertFalse(recorder.accept(sample(START, 0L)));
        assertEquals(0, recorder.getPointCount());

        recorder.start();
        assertTrue(recorder.accept(sample(START, 0L)));
        recorder.stop();
        assertFalse(recorder.accept(sample(atDistance(10.0), 10_000L * NANOS_PER_MS)));
        assertEquals(1, recorder.getPointCount());
    }

    @Test
    public void recordsWhenDistanceReached() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 0L));

        assertFalse(recorder.accept(sample(atDistance(2.9), NANOS_PER_MS)));
        assertTrue(recorder.accept(sample(atDistance(3.0), 2L * NANOS_PER_MS)));
        assertEquals(2, recorder.getPointCount());
    }

    @Test
    public void recordsWhenIntervalReachedWithoutMoving() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 0L));

        assertFalse(recorder.accept(sample(START, 1_999L * NANOS_PER_MS)));
        assertTrue(recorder.accept(sample(START, 2_000L * NANOS_PER_MS)));
        assertEquals(2, recorder.getPointCount());
    }

    @Test
    public void measuresDistanceFromLastRecordedPoint() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 0L));
        recorder.accept(sample(atDistance(3.0), NANOS_PER_MS));

        assertFalse(recorder.accept(sample(atDistance(5.9), 2L * NANOS_PER_MS)));
        assertTrue(recorder.accept(sample(atDistance(6.0), 3L * NANOS_PER_MS)));
        assertEquals(3, recorder.getPointCount());
    }

    @Test
    public void measuresIntervalFromLastRecordedPoint() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 0L));
        recorder.accept(sample(START, 2_000L * NANOS_PER_MS));

        assertFalse(recorder.accept(sample(START, 3_999L * NANOS_PER_MS)));
        assertTrue(recorder.accept(sample(START, 4_000L * NANOS_PER_MS)));
        assertEquals(3, recorder.getPointCount());
    }

    @Test
    public void repeatedSameSampleIsRecordedOnlyOnce() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        GpsSample sample = sample(START, 0L);

        assertTrue(recorder.accept(sample));
        assertFalse(recorder.accept(sample));
        assertFalse(recorder.accept(sample));
        assertEquals(1, recorder.getPointCount());
    }

    @Test
    public void ignoresOutOfOrderTimestamps() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 10_000L * NANOS_PER_MS));

        assertFalse(recorder.accept(sample(atDistance(100.0), 9_000L * NANOS_PER_MS)));
        assertEquals(1, recorder.getPointCount());
    }

    @Test
    public void startClearsPreviousTrackAndStopKeepsPoints() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 0L));
        recorder.accept(sample(atDistance(3.0), NANOS_PER_MS));
        recorder.stop();

        assertEquals(2, recorder.getPointCount());

        recorder.start();
        assertEquals(0, recorder.getPointCount());
        assertTrue(recorder.isRecording());
    }

    @Test
    public void usesConfiguredDistanceAndInterval() {
        GameConfig config = new GameConfig.Builder()
                .setCartographySampleDistanceM(5.0)
                .setCartographySampleIntervalMs(1_000)
                .build();
        CartographyRecorder recorder = new CartographyRecorder(config);
        recorder.start();
        recorder.accept(sample(START, 0L));

        assertFalse(recorder.accept(sample(atDistance(4.9), 500L * NANOS_PER_MS)));
        assertTrue(recorder.accept(sample(atDistance(5.0), 600L * NANOS_PER_MS)));

        assertFalse(recorder.accept(sample(atDistance(5.0), 1_599L * NANOS_PER_MS)));
        assertTrue(recorder.accept(sample(atDistance(5.0), 1_600L * NANOS_PER_MS)));
    }

    @Test
    public void pointsAreAnImmutableCopy() {
        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        recorder.accept(sample(START, 0L));

        List<LatLon> points = recorder.getPoints();
        assertThrows(UnsupportedOperationException.class, () -> points.add(atDistance(10.0)));

        recorder.accept(sample(atDistance(3.0), NANOS_PER_MS));
        assertEquals(1, points.size());
        assertEquals(2, recorder.getPointCount());
    }

    @Test
    public void rejectsNullDependenciesAndSamples() {
        assertThrows(IllegalArgumentException.class, () -> new CartographyRecorder(null));

        CartographyRecorder recorder = new CartographyRecorder(GameConfig.defaults());
        recorder.start();
        assertThrows(IllegalArgumentException.class, () -> recorder.accept(null));
    }

    private static GpsSample sample(LatLon position, long timestampNanos) {
        return new GpsSample(position, 1.0, timestampNanos);
    }

    private static LatLon atDistance(double distanceM) {
        return GeoMath.destination(START, 0.0, distanceM, EARTH_RADIUS_M);
    }
}
