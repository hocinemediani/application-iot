package com.example.ghostradar.ui;

import com.example.ghostradar.domain.ai.CaptureController.CaptureStatus;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.entity.Ghost;
import com.example.ghostradar.domain.game.RandomSource;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.item.BeamProfile;
import com.example.ghostradar.domain.sensors.TiltSample;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class CaptureCombatControllerTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final LatLon PLAYER = new LatLon(0.0, 0.0);
    private static final double EPSILON = 1e-9;

    @Test
    public void startRequiresGhostStrictlyUnderCaptureDistance() {
        GameConfig config = steadyConfig(20.0);
        CaptureCombatController controller = controller(config, 0.5, 0.0);

        assertFalse(controller.start(PLAYER, ghostAt(4.001)));
        assertEquals(CaptureStatus.IDLE, controller.getStatus());

        assertTrue(controller.start(PLAYER, ghostAt(3.0)));
        assertEquals(CaptureStatus.IN_PROGRESS, controller.getStatus());
    }

    @Test
    public void lockedBeamWithZeroTiltAccumulatesProgress() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.setBeamActive(true);
        controller.update(tilt(0.0), 1.0);

        assertTrue(controller.isBeamActive());
        assertTrue(controller.hasTilt());
        assertTrue(controller.isLocked());
        assertEquals(0.0, controller.getAimErrorDeg(), EPSILON);
        assertEquals(1.0, controller.getProgressS(), EPSILON);
        assertEquals(1.0, controller.getElapsedS(), EPSILON);
    }

    @Test
    public void oppositeTiltCompensatesForceAndKeepsLock() {
        // Force tirée à +10° (0,75 sur [-20°, +20°]).
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.75, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.setBeamActive(true);
        controller.update(tilt(-10.0), 1.0);

        assertEquals(10.0, controller.getForceDeg(), EPSILON);
        assertEquals(0.0, controller.getAimErrorDeg(), EPSILON);
        assertTrue(controller.isLocked());
        assertEquals(1.0, controller.getProgressS(), EPSILON);
    }

    @Test
    public void uncompensatedForceLosesLockWithoutDecay() {
        // Force tirée à +20° (1,0 sur [-20°, +20°]).
        CaptureCombatController controller = controller(steadyConfig(20.0), 1.0, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.setBeamActive(true);
        controller.update(tilt(0.0), 1.0);

        assertEquals(20.0, controller.getAimErrorDeg(), EPSILON);
        assertFalse(controller.isLocked());
        assertEquals(0.0, controller.getProgressS(), EPSILON);
        assertEquals(1.0, controller.getElapsedS(), EPSILON);
    }

    @Test
    public void lockToleranceIsInclusive() {
        CaptureCombatController controller = controller(steadyConfig(12.0), 1.0, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.setBeamActive(true);
        controller.update(tilt(0.0), 1.0);

        assertEquals(12.0, controller.getAimErrorDeg(), EPSILON);
        assertTrue(controller.isLocked());
        assertEquals(1.0, controller.getProgressS(), EPSILON);
    }

    @Test
    public void beamInactivePausesProgress() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.update(tilt(0.0), 1.0);

        assertFalse(controller.isBeamActive());
        assertFalse(controller.isLocked());
        assertEquals(0.0, controller.getProgressS(), EPSILON);
        assertEquals(1.0, controller.getElapsedS(), EPSILON);
    }

    @Test
    public void missingTiltPausesLockButKeepsTimeoutRunning() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));
        controller.setBeamActive(true);

        controller.update(null, 1.0);

        assertFalse(controller.hasTilt());
        assertFalse(controller.isLocked());
        assertEquals(0.0, controller.getProgressS(), EPSILON);
        assertEquals(1.0, controller.getElapsedS(), EPSILON);

        controller.update(tilt(0.0), 1.0);

        assertTrue(controller.hasTilt());
        assertTrue(controller.isLocked());
        assertEquals(1.0, controller.getProgressS(), EPSILON);
        assertEquals(2.0, controller.getElapsedS(), EPSILON);
    }

    @Test
    public void forceChangeCanBreakTheLock() {
        GameConfig config = changingConfig(0.5, 0.5, 20.0);
        CaptureCombatController controller = controller(config,
                0.5, 0.0, 1.0, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));
        controller.setBeamActive(true);

        controller.update(tilt(0.0), 0.5);

        assertEquals(20.0, controller.getForceDeg(), EPSILON);
        assertEquals(20.0, controller.getAimErrorDeg(), EPSILON);
        assertFalse(controller.isLocked());
        assertEquals(0.0, controller.getProgressS(), EPSILON);
        assertEquals(0.5, controller.getElapsedS(), EPSILON);
    }

    @Test
    public void releasingBeamPausesProgressWithoutDecay() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.setBeamActive(true);
        controller.update(tilt(0.0), 2.0);
        controller.setBeamActive(false);
        controller.update(tilt(0.0), 1.0);

        assertEquals(2.0, controller.getProgressS(), EPSILON);
        assertEquals(3.0, controller.getElapsedS(), EPSILON);
    }

    @Test
    public void successAtRequiredSeconds() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));
        controller.setBeamActive(true);

        controller.update(tilt(0.0), 5.0);

        assertEquals(CaptureStatus.SUCCESS, controller.getStatus());
        assertEquals(5.0, controller.getProgressS(), EPSILON);
        assertEquals(1.0, controller.getProgressRatio(), EPSILON);
        assertFalse(controller.isLocked());
    }

    @Test
    public void timeoutFailsAfterThirtySeconds() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));

        controller.update(tilt(0.0), 30.0);

        assertEquals(CaptureStatus.FAILED, controller.getStatus());
        assertEquals(0.0, controller.getProgressS(), EPSILON);
        assertEquals(30.0, controller.getElapsedS(), EPSILON);
        assertEquals(0.0, controller.getRemainingTimeoutS(), EPSILON);
    }

    @Test
    public void exposesProgressRatioAndRemainingTimeout() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));
        controller.setBeamActive(true);

        controller.update(tilt(0.0), 1.0);

        assertEquals(0.2, controller.getProgressRatio(), EPSILON);
        assertEquals(29.0, controller.getRemainingTimeoutS(), EPSILON);
    }

    @Test
    public void updatesAreIgnoredAfterCompletion() {
        CaptureCombatController controller = controller(steadyConfig(20.0), 0.5, 0.0);
        assertTrue(controller.start(PLAYER, ghostAt(3.0)));
        controller.setBeamActive(true);
        controller.update(tilt(0.0), 5.0);
        double forceAtSuccess = controller.getForceDeg();

        controller.update(tilt(0.0), 1.0);

        assertEquals(CaptureStatus.SUCCESS, controller.getStatus());
        assertEquals(5.0, controller.getElapsedS(), EPSILON);
        assertEquals(forceAtSuccess, controller.getForceDeg(), 0.0);
    }

    @Test
    public void rejectsInvalidArguments() {
        GameConfig config = steadyConfig(20.0);
        RandomSource random = new ScriptedRandomSource(0.5, 0.0);

        assertThrows(IllegalArgumentException.class,
                () -> new CaptureCombatController(null, random));
        assertThrows(IllegalArgumentException.class,
                () -> new CaptureCombatController(config, (BeamProfile) null, random));
        assertThrows(IllegalArgumentException.class,
                () -> new CaptureCombatController(config, new BeamProfile(config), null));

        CaptureCombatController controller = controller(config, 0.5, 0.0);
        Ghost ghost = ghostAt(3.0);
        assertThrows(IllegalArgumentException.class, () -> controller.start(null, ghost));
        assertThrows(IllegalArgumentException.class, () -> controller.start(PLAYER, null));

        assertTrue(controller.start(PLAYER, ghost));
        assertThrows(IllegalArgumentException.class,
                () -> controller.update(tilt(0.0), -0.1));
        assertThrows(IllegalArgumentException.class,
                () -> controller.update(tilt(0.0), Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> controller.update(tilt(0.0), Double.POSITIVE_INFINITY));
    }

    private static CaptureCombatController controller(GameConfig config,
                                                      double... randomValues) {
        return new CaptureCombatController(config, new BeamProfile(config),
                new ScriptedRandomSource(randomValues));
    }

    private static GameConfig steadyConfig(double amplitudeDeg) {
        return changingConfig(1_000.0, 1_000.0, amplitudeDeg);
    }

    private static GameConfig changingConfig(double minSeconds, double maxSeconds,
                                             double amplitudeDeg) {
        return new GameConfig.Builder()
                .setCaptureForceChangeMinS(minSeconds)
                .setCaptureForceChangeMaxS(maxSeconds)
                .setCaptureForceAmplitudeDeg(amplitudeDeg)
                .build();
    }

    private static TiltSample tilt(double rollDeg) {
        return new TiltSample(rollDeg, 0.0, rollDeg, 0.0);
    }

    private static Ghost ghostAt(double distanceM) {
        return new Ghost(GeoMath.destination(PLAYER, 90.0, distanceM, EARTH_RADIUS_M));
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
            throw new UnsupportedOperationException("nextInt not used by CaptureCombatControllerTest");
        }
    }
}
