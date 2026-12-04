package com.example.ghostradar.domain.ai;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.game.RandomSource;

/**
 * Génère les vecteurs de force que le fantôme applique au viseur pendant la
 * capture.
 *
 * <p>La force est un angle signé tiré uniformément dans
 * {@code [-CAPTURE_FORCE_AMPLITUDE_DEG, +CAPTURE_FORCE_AMPLITUDE_DEG]}. Elle
 * change après un délai tiré uniformément entre
 * {@code CAPTURE_FORCE_CHANGE_MIN_S} et {@code CAPTURE_FORCE_CHANGE_MAX_S}.
 * Le générateur est indépendant de l'UI et du {@code CaptureController} : il
 * fournit seulement la composante « fantôme » de l'erreur de visée.</p>
 */
public final class CaptureForceGenerator {

    private static final double TIME_EPSILON_S = 1e-9;

    private final double minIntervalS;
    private final double maxIntervalS;
    private final double amplitudeDeg;
    private final RandomSource random;

    private boolean active;
    private double forceDeg;
    private double secondsUntilChange;

    public CaptureForceGenerator(GameConfig config, RandomSource random) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        if (random == null) {
            throw new IllegalArgumentException("random must not be null");
        }
        this.minIntervalS = config.getCaptureForceChangeMinS();
        this.maxIntervalS = config.getCaptureForceChangeMaxS();
        this.amplitudeDeg = config.getCaptureForceAmplitudeDeg();
        if (!Double.isFinite(minIntervalS) || minIntervalS <= 0.0) {
            throw new IllegalArgumentException(
                    "captureForceChangeMinS must be finite and positive");
        }
        if (!Double.isFinite(maxIntervalS) || maxIntervalS < minIntervalS) {
            throw new IllegalArgumentException(
                    "captureForceChangeMaxS must be finite and >= captureForceChangeMinS");
        }
        if (!Double.isFinite(amplitudeDeg) || amplitudeDeg <= 0.0) {
            throw new IllegalArgumentException(
                    "captureForceAmplitudeDeg must be finite and positive");
        }
        this.random = random;
    }

    /** Démarre une nouvelle capture : force et délai initiaux tirés. */
    public void start() {
        active = true;
        forceDeg = drawForceDeg();
        secondsUntilChange = drawIntervalS();
    }

    /** Arrête le générateur ; {@link #advance(double)} est ensuite refusé. */
    public void stop() {
        active = false;
    }

    /**
     * Fait avancer le temps et renvoie la force courante.
     *
     * @param deltaSeconds durée écoulée, finie et positive ou nulle
     * @return force signée courante, en degrés
     * @throws IllegalStateException si le générateur n'a pas été démarré
     */
    public double advance(double deltaSeconds) {
        if (!Double.isFinite(deltaSeconds) || deltaSeconds < 0.0) {
            throw new IllegalArgumentException("deltaSeconds must be finite and not negative");
        }
        if (!active) {
            throw new IllegalStateException("generator is not active");
        }

        double remaining = deltaSeconds;
        while (remaining + TIME_EPSILON_S >= secondsUntilChange) {
            remaining = Math.max(0.0, remaining - secondsUntilChange);
            forceDeg = drawForceDeg();
            secondsUntilChange = drawIntervalS();
        }
        secondsUntilChange -= remaining;
        return forceDeg;
    }

    public double getForceDeg() {
        return forceDeg;
    }

    public double getSecondsUntilChange() {
        return secondsUntilChange;
    }

    public boolean isActive() {
        return active;
    }

    private double drawForceDeg() {
        return (unitRandom() * 2.0 - 1.0) * amplitudeDeg;
    }

    private double drawIntervalS() {
        return minIntervalS + unitRandom() * (maxIntervalS - minIntervalS);
    }

    private double unitRandom() {
        double value = random.nextDouble();
        if (!Double.isFinite(value)) {
            throw new IllegalStateException("random source returned a non-finite value");
        }
        return Math.max(0.0, Math.min(1.0, value));
    }
}
