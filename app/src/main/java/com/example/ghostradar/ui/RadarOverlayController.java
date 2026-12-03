package com.example.ghostradar.ui;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.game.GameState;
import com.example.ghostradar.domain.geo.GeoMath;

/**
 * État d'affichage du radar : bouton utilisateur et visibilité par état de jeu.
 *
 * <p>Le radar est masqué par défaut. Le bouton « Capteur Fantasmagorique »
 * bascule {@link #toggle()} ; l'overlay n'est ensuite visible que dans les
 * états autorisés par {@link GameConfig#getRadarVisibleStates()} (TRACKING en
 * V1). Le dernier cap connu est conservé pour orienter le radar ; sans mesure,
 * le nord reste en haut.</p>
 */
public final class RadarOverlayController {

    private boolean enabled;
    private Double lastHeadingDeg;

    /**
     * Bascule la demande d'affichage.
     *
     * @return nouvel état activé
     */
    public boolean toggle() {
        enabled = !enabled;
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Indique si l'overlay doit être visible maintenant.
     *
     * @throws IllegalArgumentException si un argument est nul
     */
    public boolean isVisible(GameConfig config, GameState state) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        if (state == null) {
            throw new IllegalArgumentException("state must not be null");
        }
        return enabled && config.getRadarVisibleStates().contains(state);
    }

    /**
     * Mémorise un cap de boussole normalisé dans {@code [0, 360)}.
     *
     * @throws IllegalArgumentException si le cap n'est pas fini
     */
    public void updateHeading(double headingDeg) {
        if (!Double.isFinite(headingDeg)) {
            throw new IllegalArgumentException("headingDeg must be finite");
        }
        lastHeadingDeg = GeoMath.normalizeAngleDegrees(headingDeg);
    }

    /**
     * @return dernier cap connu, ou {@code 0} (nord-up) avant la première mesure
     */
    public double getHeadingDeg() {
        return lastHeadingDeg == null ? 0.0 : lastHeadingDeg;
    }
}
