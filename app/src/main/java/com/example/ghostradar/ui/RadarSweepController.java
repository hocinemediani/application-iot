package com.example.ghostradar.ui;

/**
 * Animation du balayage radar, sans dépendance Android.
 *
 * <p>L'angle parcourt {@code [0, 360)} en une période complète. La vue
 * l'avance à intervalle fixe ; la classe reste testable en JUnit pur.</p>
 */
public final class RadarSweepController {

    private final long periodMs;
    private long elapsedMs;

    /**
     * @param periodMs durée d'un tour complet, strictement positive
     */
    public RadarSweepController(long periodMs) {
        if (periodMs <= 0L) {
            throw new IllegalArgumentException("periodMs must be positive");
        }
        this.periodMs = periodMs;
    }

    /**
     * Avance le balayage d'un delta non négatif.
     *
     * @param deltaMs temps écoulé depuis le dernier appel
     * @throws IllegalArgumentException si {@code deltaMs} est négatif
     */
    public void advance(long deltaMs) {
        if (deltaMs < 0L) {
            throw new IllegalArgumentException("deltaMs must not be negative");
        }
        long periodRemainder = elapsedMs % periodMs;
        long deltaRemainder = deltaMs % periodMs;
        elapsedMs = (periodRemainder + deltaRemainder) % periodMs;
    }

    /**
     * @return angle courant en degrés, dans {@code [0, 360)}
     */
    public double getAngleDeg() {
        return 360.0 * elapsedMs / periodMs;
    }

    /**
     * Replace le balayage au nord.
     */
    public void reset() {
        elapsedMs = 0L;
    }
}
