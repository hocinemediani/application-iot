package com.example.ghostradar.ui;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.game.GameState;

import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class RadarOverlayControllerTest {

    private static final GameConfig CONFIG = GameConfig.defaults();

    @Test
    public void radarIsHiddenByDefaultEvenInTracking() {
        RadarOverlayController controller = new RadarOverlayController();

        assertFalse(controller.isEnabled());
        assertFalse(controller.isVisible(CONFIG, GameState.TRACKING));
    }

    @Test
    public void toggleControlsVisibilityOnlyInConfiguredStates() {
        RadarOverlayController controller = new RadarOverlayController();

        assertTrue(controller.toggle());
        assertTrue(controller.isVisible(CONFIG, GameState.TRACKING));
        assertFalse(controller.isVisible(CONFIG, GameState.EXPLORATION));
        assertFalse(controller.isVisible(CONFIG, GameState.SCREAMER));
        assertFalse(controller.isVisible(CONFIG, GameState.CAPTURE));
        assertFalse(controller.isVisible(CONFIG, GameState.RECOMPENSE));
    }

    @Test
    public void toggleIsRetainedAcrossStateChanges() {
        RadarOverlayController controller = new RadarOverlayController();
        controller.toggle();

        assertFalse(controller.isVisible(CONFIG, GameState.CAPTURE));
        assertTrue(controller.isVisible(CONFIG, GameState.TRACKING));

        assertFalse(controller.toggle());
        assertFalse(controller.isVisible(CONFIG, GameState.TRACKING));
    }

    @Test
    public void configuredVisibleStatesAreRespected() {
        GameConfig config = new GameConfig.Builder()
                .setRadarVisibleStates(EnumSet.of(GameState.TRACKING, GameState.CAPTURE))
                .build();
        RadarOverlayController controller = new RadarOverlayController();
        controller.setEnabled(true);

        assertTrue(controller.isVisible(config, GameState.CAPTURE));
        assertFalse(controller.isVisible(config, GameState.EXPLORATION));
    }

    @Test
    public void headingFallsBackToNorthUpThenKeepsLastKnownValue() {
        RadarOverlayController controller = new RadarOverlayController();
        assertEquals(0.0, controller.getHeadingDeg(), 0.0);

        controller.updateHeading(370.0);
        assertEquals(10.0, controller.getHeadingDeg(), 0.0001);

        controller.updateHeading(-10.0);
        assertEquals(350.0, controller.getHeadingDeg(), 0.0001);
    }

    @Test
    public void rejectsNullStateConfigAndInvalidHeading() {
        RadarOverlayController controller = new RadarOverlayController();

        assertThrows(IllegalArgumentException.class,
                () -> controller.isVisible(null, GameState.TRACKING));
        assertThrows(IllegalArgumentException.class,
                () -> controller.isVisible(CONFIG, null));
        assertThrows(IllegalArgumentException.class,
                () -> controller.updateHeading(Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> controller.updateHeading(Double.POSITIVE_INFINITY));
    }
}
