package com.example.ghostradar.ui;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.game.GameState;

/**
 * État d'affichage du Screamer, sans dépendance Android.
 *
 * <p>L'overlay n'est visible que dans l'état {@link GameState#SCREAMER} et si
 * le Screamer est activé. Le bouton retour est refusé par défaut ; lorsque
 * {@link GameConfig#isScreamerSkippable()} est vrai, un skip masque l'overlay
 * sans interrompre la session, qui continue vers la capture.</p>
 */
public final class ScreamerOverlayController {

    private boolean skipped;

    /**
     * @return {@code true} si l'overlay doit être affiché pour cet état
     */
    public boolean isVisible(GameConfig config, GameState state) {
        requireNonNull("config", config);
        requireNonNull("state", state);
        return !skipped && config.isScreamerEnabled() && state == GameState.SCREAMER;
    }

    /**
     * Tente de masquer l'overlay.
     *
     * @return {@code true} si le skip a été accepté
     */
    public boolean skip(GameConfig config, GameState state) {
        if (!isVisible(config, state) || !config.isScreamerSkippable()) {
            return false;
        }
        skipped = true;
        return true;
    }

    /** Autorise le prochain Screamer après la sortie de l'état. */
    public void reset() {
        skipped = false;
    }

    private static void requireNonNull(String name, Object value) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }
}
