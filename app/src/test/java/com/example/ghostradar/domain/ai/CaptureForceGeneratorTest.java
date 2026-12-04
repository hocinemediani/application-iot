package com.example.ghostradar.domain.ai;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.game.RandomSource;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class CaptureForceGeneratorTest {

    private static final double AMPLITUDE_DEG = 20.0;
    private static final double EPSILON = 1e-9;

    @Test
    public void startDrawsInitialForceAndInterval() {
        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(0.5, 1.5), new ScriptedRandomSource(0.75, 0.0));

        generator.start();

        assertTrue(generator.isActive());
        assertEquals(10.0, generator.getForceDeg(), EPSILON);
        assertEquals(0.5, generator.getSecondsUntilChange(), EPSILON);
    }

    @Test
    public void forceChangesWhenIntervalElapses() {
        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(0.5, 0.5), new ScriptedRandomSource(0.5, 0.0, 1.0, 0.0));

        generator.start();
        assertEquals(0.0, generator.getForceDeg(), EPSILON);

        assertEquals(0.0, generator.advance(0.49), EPSILON);
        assertEquals(0.0, generator.getForceDeg(), EPSILON);

        assertEquals(AMPLITUDE_DEG, generator.advance(0.01), EPSILON);
        assertEquals(AMPLITUDE_DEG, generator.getForceDeg(), EPSILON);
        assertEquals(0.5, generator.getSecondsUntilChange(), EPSILON);
    }

    @Test
    public void largeDeltaConsumesMultipleIntervals() {
        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(1.0, 1.0),
                new ScriptedRandomSource(0.5, 0.0, 0.75, 0.0, 0.25, 0.0));

        generator.start();
        double force = generator.advance(2.5);

        assertEquals(-10.0, force, EPSILON);
        assertEquals(-10.0, generator.getForceDeg(), EPSILON);
        assertEquals(0.5, generator.getSecondsUntilChange(), EPSILON);
    }

    @Test
    public void forceStaysWithinAmplitudeForExtremeDraws() {
        CaptureForceGenerator high = new CaptureForceGenerator(
                config(1.0, 1.0), new ScriptedRandomSource(1.0, 0.0));
        CaptureForceGenerator low = new CaptureForceGenerator(
                config(1.0, 1.0), new ScriptedRandomSource(0.0, 0.0));

        high.start();
        low.start();

        assertEquals(AMPLITUDE_DEG, high.getForceDeg(), EPSILON);
        assertEquals(-AMPLITUDE_DEG, low.getForceDeg(), EPSILON);
    }

    @Test
    public void fixedIntervalIsSupported() {
        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(0.8, 0.8), new ScriptedRandomSource(0.5, 0.5));

        generator.start();

        assertEquals(0.8, generator.getSecondsUntilChange(), EPSILON);
    }

    @Test
    public void advanceBeforeStartIsRejected() {
        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(0.5, 1.5), new ScriptedRandomSource());

        assertThrows(IllegalStateException.class, () -> generator.advance(0.1));
    }

    @Test
    public void stopFreezesGenerator() {
        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(0.5, 1.5), new ScriptedRandomSource(0.5, 0.5));

        generator.start();
        generator.stop();

        assertFalse(generator.isActive());
        assertThrows(IllegalStateException.class, () -> generator.advance(0.1));
    }

    @Test
    public void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> new CaptureForceGenerator(null, new ScriptedRandomSource()));
        assertThrows(IllegalArgumentException.class,
                () -> new CaptureForceGenerator(config(0.5, 1.5), null));

        CaptureForceGenerator generator = new CaptureForceGenerator(
                config(0.5, 1.5), new ScriptedRandomSource(0.5, 0.5));
        generator.start();

        assertThrows(IllegalArgumentException.class, () -> generator.advance(-0.1));
        assertThrows(IllegalArgumentException.class, () -> generator.advance(Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> generator.advance(Double.POSITIVE_INFINITY));
    }

    private static GameConfig config(double minSeconds, double maxSeconds) {
        return new GameConfig.Builder()
                .setCaptureForceChangeMinS(minSeconds)
                .setCaptureForceChangeMaxS(maxSeconds)
                .setCaptureForceAmplitudeDeg(AMPLITUDE_DEG)
                .build();
    }

    private static final class ScriptedRandomSource implements RandomSource {

        private final double[] values;
        private int index;

        private ScriptedRandomSource(double... values) {
            this.values = values;
        }

        @Override
        public double nextDouble() {
            if (index >= values.length) {
                throw new IllegalStateException("No more scripted random values");
            }
            return values[index++];
        }

        @Override
        public int nextInt(int boundExclusive) {
            throw new UnsupportedOperationException("nextInt not used by CaptureForceGeneratorTest");
        }
    }
}
