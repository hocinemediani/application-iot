package com.example.ghostradar.domain.game;

import com.example.ghostradar.domain.Validation;
import com.example.ghostradar.domain.ai.GhostMovement;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.entity.Ghost;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.HauntedZone;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.PlayArea;
import com.example.ghostradar.domain.item.EctoplasmMine;
import com.example.ghostradar.domain.item.Lure;
import com.example.ghostradar.domain.sensors.SensorFrame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Orchestrateur pur du flux exploration → spawn → poursuite → capture.
 *
 * <p>À chaque frame capteur, la classe :</p>
 * <ol>
 *   <li>met à jour l'appartenance du joueur à la zone jouable (pause hors
 *       zone) ;</li>
 *   <li>avance les timers de {@link GameSession} (screamer, cooldown) ;</li>
 *   <li>en {@link GameState#EXPLORATION}, tente un spawn dans la première
 *       zone hantée contenant le joueur, avec la probabilité par seconde de
 *       {@link GameConfig} ;</li>
 *   <li>en {@link GameState#TRACKING}, déplace le fantôme via
 *       {@link GhostMovement} (appât actif prioritaire sur la fuite et le
 *       bruit) puis déclenche la capture dès que la distance passe sous
 *       {@code CAPTURE_DISTANCE_M}.</li>
 * </ol>
 *
 * <p>Chaque activation d'appât réussie crée une nouvelle instance
 * {@link Lure} (one-shot). Son timer avance à chaque tick non pausé, y compris
 * pendant un stun ou les phases {@link GameState#SCREAMER} /
 * {@link GameState#CAPTURE} ; l'effet de déplacement reste appliqué en
 * {@code TRACKING} et est neutralisé par le gel du fantôme. L'appât est
 * abandonné avec le fantôme.</p>
 *
 * <p>Le pas de simulation est fixe ({@code TICK_MS}, 100 ms par défaut) :
 * il ne dépend pas de la régularité des frames et reste déterministe en
 * test. L'alerte bruit est fournie par l'appelant via un
 * {@link BooleanSupplier} : le {@code NoiseMonitor} du collecteur consomme
 * déjà tous les blocs audio de 20 ms, un second monitor dans le monde
 * manquerait des blocs et divergerait.</p>
 *
 * <p>Le monde ne crée ni {@link PlayArea} ni les zones issues de la
 * cartographie : ces géométries sont injectées. En revanche, il crée les
 * cercles du mode admin via {@link #placeAdminZone(LatLon, double)}. Les
 * méthodes {@link #completeCapture()}, {@link #failCapture()} et
 * {@link #acknowledgeReward()} exposent les transitions de fin de combat à
 * l'UI, qui pilotera l'écran de capture.</p>
 */
public final class GameWorld {

    /**
     * Budget d'échantillonnage du fallback de {@link GhostSpawner#trySpawn}.
     *
     * <p>Paramètre d'algorithme (C2) volontairement absent de
     * {@link GameConfig} : il ne modifie pas les règles de jeu, seulement le
     * coût et le taux d'échec de la génération.</p>
     */
    public static final int DEFAULT_SPAWN_MAX_ATTEMPTS = 10;

    private static final double MILLIS_PER_SECOND = 1_000.0;

    private final GameConfig config;
    private final GameSession session;
    private final PlayArea playArea;
    private final List<HauntedZone> zones;
    private final GhostSpawner spawner;
    private final GhostMovement movement;
    private final EctoplasmMine mines;
    private final BooleanSupplier noiseAlert;
    private final int spawnMaxAttempts;
    private final double tickSeconds;

    private Ghost ghost;
    private boolean encounterTriggered;
    private Lure lure;

    /**
     * Construit le monde avec le budget de spawn par défaut.
     *
     * @see #GameWorld(GameConfig, GameSession, PlayArea, List, RandomSource,
     *      BooleanSupplier, int)
     */
    public GameWorld(GameConfig config, GameSession session, PlayArea playArea,
                     List<HauntedZone> zones, RandomSource random,
                     BooleanSupplier noiseAlert) {
        this(config, session, playArea, zones, random, noiseAlert,
                DEFAULT_SPAWN_MAX_ATTEMPTS);
    }

    /**
     * Construit le monde.
     *
     * @param config           configuration V1
     * @param session          machine à états partagée avec l'UI
     * @param playArea         zone jouable issue de la cartographie
     * @param zones            zones hantées ; la première contenant le joueur
     *                         est testée à chaque tick
     * @param random           source aléatoire injectable (spawn, screamer)
     * @param noiseAlert       alerte bruit effective, fournie par le collecteur
     * @param spawnMaxAttempts budget de points échantillonnés pour le fallback
     *                         de spawn, strictement positif
     */
    public GameWorld(GameConfig config, GameSession session, PlayArea playArea,
                     List<HauntedZone> zones, RandomSource random,
                     BooleanSupplier noiseAlert, int spawnMaxAttempts) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        if (session == null) {
            throw new IllegalArgumentException("session must not be null");
        }
        if (playArea == null) {
            throw new IllegalArgumentException("playArea must not be null");
        }
        if (zones == null) {
            throw new IllegalArgumentException("zones must not be null");
        }
        if (random == null) {
            throw new IllegalArgumentException("random must not be null");
        }
        if (noiseAlert == null) {
            throw new IllegalArgumentException("noiseAlert must not be null");
        }
        if (spawnMaxAttempts <= 0) {
            throw new IllegalArgumentException("spawnMaxAttempts must be positive");
        }

        List<HauntedZone> copy = new ArrayList<>(zones.size());
        for (HauntedZone zone : zones) {
            if (zone == null) {
                throw new IllegalArgumentException("zones must not contain null");
            }
            Validation.requireSameRadius("earthRadiusM (config/zone)",
                    config.getEarthRadiusM(), zone.getEarthRadiusM());
            copy.add(zone);
        }

        this.config = config;
        this.session = session;
        this.playArea = playArea;
        this.zones = copy;
        this.spawner = new GhostSpawner(config, playArea, random);
        this.movement = new GhostMovement(config, playArea);
        this.mines = new EctoplasmMine(config, playArea);
        this.noiseAlert = noiseAlert;
        this.spawnMaxAttempts = spawnMaxAttempts;
        this.tickSeconds = config.getTickMs() / MILLIS_PER_SECOND;
    }

    /**
     * Consomme une frame capteur et fait avancer le monde d'un tick fixe.
     *
     * <p>Sans GPS, les timers de session avancent quand même mais aucune
     * décision dépendant de la position (spawn, poursuite, capture) n'est
     * prise.</p>
     *
     * @param frame dernier agrégat de capteurs, jamais {@code null}
     */
    public void onFrame(SensorFrame frame) {
        if (frame == null) {
            throw new IllegalArgumentException("frame must not be null");
        }

        LatLon playerPosition = frame.hasGps()
                ? frame.getGps().getPosition()
                : null;
        if (playerPosition != null) {
            session.setPlayerInsidePlayArea(playArea.contains(playerPosition));
        }

        session.update();
        if (session.isPaused()) {
            return;
        }

        GameState state = session.getState();
        if (state == GameState.EXPLORATION) {
            clearGhost();
            if (playerPosition != null) {
                trySpawn(playerPosition);
            }
        } else if (state == GameState.TRACKING) {
            updateTracking(playerPosition);
        }
        // SCREAMER, CAPTURE et RECOMPENSE : le fantôme reste figé.
        advanceLure();
    }

    /**
     * @return fantôme actif, ou vide en exploration / après une capture
     */
    public Optional<Ghost> getGhost() {
        return Optional.ofNullable(ghost);
    }

    public GameSession getSession() {
        return session;
    }

    public PlayArea getPlayArea() {
        return playArea;
    }

    /**
     * @return vue non modifiable des zones actives, mise à jour après chaque
     *         placement admin
     */
    public List<HauntedZone> getZones() {
        return Collections.unmodifiableList(zones);
    }

    /**
     * Place une zone hantée circulaire au rayon admin par défaut.
     *
     * @param center centre du cercle, fourni par l'UI depuis la position GPS
     *               actuelle
     * @return la zone créée, insérée en tête de liste
     * @throws IllegalArgumentException si le centre est nul ou si le rayon par
     *         défaut est invalide
     * @see #placeAdminZone(LatLon, double)
     */
    public HauntedZone placeAdminZone(LatLon center) {
        return placeAdminZone(center, config.getAdminZoneDefaultRadiusM());
    }

    /**
     * Place une zone hantée circulaire en mode admin.
     *
     * <p>Le cercle n'est pas contraint à la zone jouable : seul le spawn admin
     * l'est. La nouvelle zone est insérée en tête pour être testée avant les
     * zones existantes ; les placements successifs s'accumulent.</p>
     *
     * @param center  centre du cercle, fourni par l'UI depuis la position GPS
     *                actuelle
     * @param radiusM rayon en mètres, fini et strictement positif
     * @return la zone créée
     * @throws IllegalArgumentException si le centre est nul ou si le rayon est
     *         invalide
     */
    public HauntedZone placeAdminZone(LatLon center, double radiusM) {
        HauntedZone zone = HauntedZone.circle(center, radiusM,
                config.getEarthRadiusM());
        zones.add(0, zone);
        return zone;
    }

    /**
     * Force l'apparition d'un fantôme au point choisi sur la carte (mode admin).
     *
     * <p>Les zones hantées et la probabilité de déclenchement sont ignorées :
     * le point fourni est utilisé tel quel s'il est valide. En revanche, les
     * règles de session restent appliquées : le tracking ne démarre qu'en
     * {@link GameState#EXPLORATION}, hors pause et hors cooldown. En cas de
     * refus, aucun fantôme n'est créé et l'état courant est conservé.</p>
     *
     * <p>Le point doit rester dans la zone jouable et hors obstacles (Q6). Les
     * drapeaux {@code ADMIN_SPAWN_AT_MAP_POINT} et
     * {@code ADMIN_IGNORE_ZONES_AND_PROBABILITY} restent inertes en V1 :
     * {@code ADMIN_DEBUG_ONLY} est appliqué par l'UI.</p>
     *
     * @param mapPoint point choisi sur la carte
     * @return {@code true} si le fantôme a été créé et le tracking démarré
     * @throws IllegalArgumentException si le point est nul, hors de la zone
     *         jouable ou dans un obstacle
     */
    public boolean spawnAdmin(LatLon mapPoint) {
        LatLon spawnPoint = spawner.spawnAdmin(mapPoint);
        if (!session.startTracking()) {
            return false;
        }
        ghost = new Ghost(spawnPoint);
        encounterTriggered = false;
        return true;
    }

    /**
     * Pose une mine à ectoplasme à la position GPS du joueur.
     *
     * <p>La phase {@link GameState#CAPTURE} interdit les gadgets via
     * {@link CaptureRules#canUseGadget}. La consommation d'une unité
     * d'inventaire reste à la charge de l'appelant, conformément à la
     * décision sur {@code Inventory} : cette méthode ne fait que valider et
     * poser la mine.</p>
     *
     * @param playerPosition position GPS courante du joueur
     * @return {@code false} si la phase interdit les gadgets, si la position
     *         est hors zone jouable, trop proche d'une mine active ou si le
     *         maximum de mines actives est atteint
     * @throws IllegalArgumentException si {@code playerPosition} est nul
     */
    public boolean placeMine(LatLon playerPosition) {
        if (playerPosition == null) {
            throw new IllegalArgumentException("playerPosition must not be null");
        }
        if (!CaptureRules.canUseGadget(config, session.getState())) {
            return false;
        }
        return mines.place(playerPosition);
    }

    /** Nombre de mines encore actives (non déclenchées). */
    public int getActiveMineCount() {
        return mines.getActiveCount();
    }

    /**
     * Mines à afficher sur la carte : les mines actives, plus la mine qui a
     * provoqué le stun en cours tant qu'il dure.
     *
     * @return liste non modifiable, vide si {@code MINE_VISIBLE_ON_MAP = false}
     */
    public List<EctoplasmMine.PlacedMine> getVisibleMines() {
        if (ghost == null) {
            return mines.getVisibleMines();
        }
        return mines.getVisibleMines(ghost);
    }

    /**
     * Mine à l'origine du stun en cours et temps restant, pour l'alerte UI.
     *
     * @return vide sans fantôme ou si le stun ne provient pas d'une mine
     */
    public Optional<EctoplasmMine.ActiveStun> getActiveStun() {
        if (ghost == null) {
            return Optional.empty();
        }
        return mines.getActiveStun(ghost);
    }

    /**
     * Active un appât sur le fantôme actif.
     *
     * <p>La phase {@link GameState#CAPTURE} interdit les gadgets via
     * {@link CaptureRules#canUseGadget}, et {@link Lure#activate(Ghost)} refuse
     * un fantôme stunné. Une activation est également refusée tant qu'un appât
     * est déjà actif : l'appelant ne doit pas consommer une unité d'inventaire
     * dans ce cas. Chaque activation réussie crée une nouvelle instance
     * {@link Lure} (one-shot) ; la consommation d'inventaire reste à la charge
     * de l'appelant, comme pour les mines.</p>
     *
     * @return {@code true} si l'appât démarre
     */
    public boolean activateLure() {
        if (!CaptureRules.canUseGadget(config, session.getState())) {
            return false;
        }
        if (ghost == null || isLureActive()) {
            return false;
        }
        Lure candidate = new Lure(config);
        if (!candidate.activate(ghost)) {
            return false;
        }
        lure = candidate;
        return true;
    }

    /**
     * @return {@code true} si un appât attire actuellement le fantôme
     */
    public boolean isLureActive() {
        return lure != null && lure.isActive();
    }

    /**
     * @return temps restant de l'appât actif en secondes, ou {@code 0.0} sans
     *         appât actif
     */
    public double getLureRemainingS() {
        return lure == null ? 0.0 : lure.getRemainingS();
    }

    /**
     * Termine la capture avec succès et retire le fantôme.
     *
     * @return {@code false} si la session n'est pas en {@link GameState#CAPTURE}
     */
    public boolean completeCapture() {
        if (!session.completeCapture()) {
            return false;
        }
        clearGhost();
        return true;
    }

    /**
     * Termine la capture par un échec et retire le fantôme.
     *
     * @return {@code false} si la session n'est pas en {@link GameState#CAPTURE}
     */
    public boolean failCapture() {
        if (!session.failCapture()) {
            return false;
        }
        clearGhost();
        return true;
    }

    /**
     * Ferme l'écran de récompense et revient en exploration.
     *
     * @return {@code false} si la session n'est pas en
     *         {@link GameState#RECOMPENSE}
     */
    public boolean acknowledgeReward() {
        if (!session.acknowledgeReward()) {
            return false;
        }
        clearGhost();
        return true;
    }

    private void trySpawn(LatLon playerPosition) {
        if (session.getCooldownRemainingMs() > 0L) {
            return;
        }
        for (HauntedZone zone : zones) {
            if (!zone.contains(playerPosition)) {
                continue;
            }
            Optional<LatLon> spawn = spawner.trySpawn(
                    playerPosition, zone, tickSeconds, spawnMaxAttempts);
            if (spawn.isPresent() && session.startTracking()) {
                ghost = new Ghost(spawn.get());
                encounterTriggered = false;
            }
            return;
        }
    }

    private void updateTracking(LatLon playerPosition) {
        if (ghost == null || playerPosition == null || encounterTriggered) {
            return;
        }

        boolean effectiveNoiseAlert = CaptureRules.isNoiseAlertEffective(
                config, session.getState(), noiseAlert.getAsBoolean());
        movement.update(ghost, playerPosition, tickSeconds,
                effectiveNoiseAlert, isLureActive());
        // Les mines testent la position atteinte à ce tick ; un stun éventuel
        // n'empêche pas la capture, évaluée juste après.
        mines.update(ghost);

        double distanceM = GeoMath.haversineDistanceMeters(
                playerPosition, ghost.getPosition(), config.getEarthRadiusM());
        if (distanceM < config.getCaptureDistanceM()
                && session.onGhostInCaptureRange()) {
            encounterTriggered = true;
        }
    }

    private void advanceLure() {
        if (lure == null) {
            return;
        }
        lure.update(tickSeconds);
        if (!lure.isActive()) {
            lure = null;
        }
    }

    private void clearGhost() {
        ghost = null;
        encounterTriggered = false;
        lure = null;
    }
}
