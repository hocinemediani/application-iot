package com.example.ghostradar.ui;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.game.GameState;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ScreamerOverlayControllerTest {

    private static final GameConfig CONFIG = GameConfig.defaults();

    @Test
    public void visibleOnlyInScreamerWhenEnabled() {
        ScreamerOverlayController controller = new ScreamerOverlayController();

        assertTrue(controller.isVisible(CONFIG, GameState.SCREAMER));
        assertFalse(controller.isVisible(CONFIG, GameState.EXPLORATION));
        assertFalse(controller.isVisible(CONFIG, GameState.TRACKING));
        assertFalse(controller.isVisible(CONFIG, GameState.CAPTURE));
        assertFalse(controller.isVisible(CONFIG, GameState.RECOMPENSE));
    }

    @Test
    public void disabledScreamerIsNeverVisible() {
        GameConfig config = new GameConfig.Builder()
                .setScreamerEnabled(false)
                .build();
        ScreamerOverlayController controller = new ScreamerOverlayController();

        assertFalse(controller.isVisible(config, GameState.SCREAMER));
    }

    @Test
    public void skipIsRejectedByDefaultAndKeepsOverlayVisible() {
        ScreamerOverlayController controller = new ScreamerOverlayController();

        assertFalse(controller.skip(CONFIG, GameState.SCREAMER));
        assertTrue(controller.isVisible(CONFIG, GameState.SCREAMER));
    }

    @Test
    public void skipIsAllowedWhenConfigured() {
        GameConfig config = new GameConfig.Builder()
                .setScreamerSkippable(true)
                .build();
        ScreamerOverlayController controller = new ScreamerOverlayController();

        assertTrue(controller.skip(config, GameState.SCREAMER));
        assertFalse(controller.isVisible(config, GameState.SCREAMER));
        assertFalse(controller.skip(config, GameState.SCREAMER));
    }

    @Test
    public void skipRejectedOutsideScreamer() {
        GameConfig config = new GameConfig.Builder()
                .setScreamerSkippable(true)
                .build();
        ScreamerOverlayController controller = new ScreamerOverlayController();

        assertFalse(controller.skip(config, GameState.TRACKING));
        assertTrue(controller.isVisible(config, GameState.SCREAMER));
    }

    @Test
    public void resetAllowsTheNextScreamer() {
        GameConfig config = new GameConfig.Builder()
                .setScreamerSkippable(true)
                .build();
        ScreamerOverlayController controller = new ScreamerOverlayController();
        assertTrue(controller.skip(config, GameState.SCREAMER));

        controller.reset();

        assertTrue(controller.isVisible(config, GameState.SCREAMER));
    }

    @Test
    public void rejectsNullConfigAndState() {
        ScreamerOverlayController controller = new ScreamerOverlayController();

        assertThrows(IllegalArgumentException.class,
                () -> controller.isVisible(null, GameState.SCREAMER));
        assertThrows(IllegalArgumentException.class,
                () -> controller.isVisible(CONFIG, null));
        assertThrows(IllegalArgumentException.class,
                () -> controller.skip(null, GameState.SCREAMER));
        assertThrows(IllegalArgumentException.class,
                () -> controller.skip(CONFIG, null));
    }
}
