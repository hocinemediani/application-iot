package com.example.ghostradar.ui;

import com.example.ghostradar.domain.ai.CaptureController;
import com.example.ghostradar.domain.ai.CaptureController.CaptureStatus;
import com.example.ghostradar.domain.ai.CaptureForceGenerator;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.entity.Ghost;
import com.example.ghostradar.domain.game.RandomSource;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.item.BeamProfile;
import com.example.ghostradar.domain.sensors.TiltSample;

/**
 * Contrôleur pur du combat de capture.
 *
 * <p>Il combine les trois entrées du combat : le tilt filtré du joueur
 * (roll uniquement), la force aléatoire du fantôme et l'état du faisceau
 * maintenu par le joueur. L'erreur de visée vaut {@code force + tilt roll} :
 * le joueur compense la force en inclinant le téléphone dans le sens opposé.
 * Le {@link CaptureController} reste seul responsable du cumul de 5 s, de la
 * tolérance de 12° et du timeout de 30 s.</p>
 *
 * <p>Sans échantillon de tilt, le verrou est considéré perdu et la
 * progression est mise en pause, mais le timeout continue de courir. La classe
 * est pure Java : l'UI ne fait que lire ses getters et transmettre les
 * frames.</p>
 */
public final class CaptureCombatController {

    private final GameConfig config;
    private final CaptureController capture;
    private final CaptureForceGenerator forces;

    private double aimErrorDeg;
    private boolean beamActive;
    private boolean hasTilt;
    private boolean locked;

    public CaptureCombatController(GameConfig config, RandomSource random) {
        this(config, new BeamProfile(config), random);
    }

    public CaptureCombatController(GameConfig config, BeamProfile beam, RandomSource random) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        if (beam == null) {
            throw new IllegalArgumentException("beam must not be null");
        }
        if (random == null) {
            throw new IllegalArgumentException("random must not be null");
        }
        this.config = config;
        this.capture = new CaptureController(config, beam);
        this.forces = new CaptureForceGenerator(config, random);
    }

    /**
     * Démarre le combat si le fantôme est à portée de capture.
     *
     * @return {@code true} si le combat a démarré
     */
    public boolean start(LatLon playerPosition, Ghost ghost) {
        boolean started = capture.start(playerPosition, ghost);
        if (started) {
            forces.start();
            aimErrorDeg = 0.0;
            beamActive = false;
            hasTilt = false;
            locked = false;
        }
        return started;
    }

    /** Met à jour l'état du faisceau maintenu par le joueur. */
    public void setBeamActive(boolean beamActive) {
        this.beamActive = beamActive;
    }

    /**
     * Fait avancer le combat d'une frame.
     *
     * @param tilt          dernier tilt filtré, ou {@code null} si aucun
     *                      échantillon n'est disponible
     * @param deltaSeconds  durée écoulée, finie et positive ou nulle
     */
    public void update(TiltSample tilt, double deltaSeconds) {
        if (!Double.isFinite(deltaSeconds) || deltaSeconds < 0.0) {
            throw new IllegalArgumentException("deltaSeconds must be finite and not negative");
        }
        if (capture.getStatus() != CaptureStatus.IN_PROGRESS) {
            return;
        }

        if (tilt == null) {
            hasTilt = false;
            aimErrorDeg = 0.0;
            locked = false;
            forces.advance(deltaSeconds);
            capture.update(0.0, false, deltaSeconds);
            return;
        }

        hasTilt = true;
        double forceDeg = forces.advance(deltaSeconds);
        aimErrorDeg = forceDeg + tilt.getRollDeg();
        capture.update(aimErrorDeg, beamActive, deltaSeconds);
        locked = capture.getStatus() == CaptureStatus.IN_PROGRESS
                && beamActive
                && Math.abs(aimErrorDeg) <= capture.getAngleToleranceDeg();
    }

    public CaptureStatus getStatus() {
        return capture.getStatus();
    }

    public boolean isInProgress() {
        return capture.getStatus() == CaptureStatus.IN_PROGRESS;
    }

    public double getProgressS() {
        return capture.getProgressS();
    }

    public double getRequiredSeconds() {
        return capture.getRequiredSeconds();
    }

    public double getProgressRatio() {
        if (capture.getRequiredSeconds() <= 0.0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0,
                capture.getProgressS() / capture.getRequiredSeconds()));
    }

    public double getElapsedS() {
        return capture.getElapsedS();
    }

    public double getRemainingTimeoutS() {
        return Math.max(0.0, config.getCaptureTimeoutS() - capture.getElapsedS());
    }

    public double getAimErrorDeg() {
        return aimErrorDeg;
    }

    public double getForceDeg() {
        return forces.getForceDeg();
    }

    public boolean isBeamActive() {
        return beamActive;
    }

    public boolean hasTilt() {
        return hasTilt;
    }

    public boolean isLocked() {
        return locked;
    }
}
