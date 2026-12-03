package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.Validation;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.sensors.GpsSample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Enregistreur de trace GPS du mode cartographie.
 *
 * <p>Une fois démarré, l'enregistreur conserve le premier échantillon reçu,
 * puis ajoute un point dès qu'il s'est écoulé au moins
 * {@code CARTOGRAPHY_SAMPLE_INTERVAL_MS} ou que le joueur s'est déplacé d'au
 * moins {@code CARTOGRAPHY_SAMPLE_DISTANCE_M} depuis le <em>dernier point
 * enregistré</em>. Les deux conditions sont inclusives et se combinent par
 * un OU, conformément à `SPEC.md` §5.</p>
 *
 * <p>Les échantillons sont supposés déjà filtrés par {@link
 * com.example.ghostradar.domain.sensors.GpsFixFilter} (précision et
 * coordonnées valides). Un horodatage qui recule est ignoré sans modifier la
 * trace, comme dans le filtre GPS. L'enregistreur ne simplifie pas et ne
 * valide pas le polygone : la simplification Douglas-Peucker et l'édition
 * sont des étapes ultérieures.</p>
 */
public final class CartographyRecorder {

    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final long TIME_EPSILON_NANOS = 1L;
    private static final double DISTANCE_EPSILON_M = 1e-6;

    private final GameConfig config;
    private final List<LatLon> points = new ArrayList<>();

    private boolean recording;
    private GpsSample lastRecorded;

    /**
     * @throws IllegalArgumentException si la configuration est nulle ou si
     *         ses valeurs de cartographie sont invalides
     */
    public CartographyRecorder(GameConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        Validation.requirePositiveFinite("cartographySampleDistanceM",
                config.getCartographySampleDistanceM());
        Validation.requirePositiveInt("cartographySampleIntervalMs",
                config.getCartographySampleIntervalMs());
        Validation.requirePositiveFinite("earthRadiusM", config.getEarthRadiusM());
        this.config = config;
    }

    /**
     * Démarre un nouvel enregistrement et efface la trace précédente.
     */
    public void start() {
        recording = true;
        points.clear();
        lastRecorded = null;
    }

    /**
     * Arrête l'enregistrement ; les points déjà acquis restent disponibles.
     */
    public void stop() {
        recording = false;
    }

    public boolean isRecording() {
        return recording;
    }

    /**
     * Propose un échantillon GPS à l'enregistreur.
     *
     * @return {@code true} si le point a été ajouté à la trace
     * @throws IllegalArgumentException si {@code sample} est nul
     */
    public boolean accept(GpsSample sample) {
        if (sample == null) {
            throw new IllegalArgumentException("sample must not be null");
        }
        if (!recording) {
            return false;
        }
        if (lastRecorded == null) {
            record(sample);
            return true;
        }

        long elapsedNanos = sample.getTimestampNanos() - lastRecorded.getTimestampNanos();
        if (elapsedNanos < 0L) {
            return false;
        }

        double distanceM = GeoMath.haversineDistanceMeters(
                lastRecorded.getPosition(), sample.getPosition(), config.getEarthRadiusM());
        boolean distanceReached = distanceM + DISTANCE_EPSILON_M
                >= config.getCartographySampleDistanceM();
        long intervalNanos = config.getCartographySampleIntervalMs() * NANOS_PER_MILLI;
        boolean intervalReached = elapsedNanos + TIME_EPSILON_NANOS >= intervalNanos;

        if (distanceReached || intervalReached) {
            record(sample);
            return true;
        }
        return false;
    }

    /**
     * @return copie non modifiable des positions enregistrées, dans l'ordre
     */
    public List<LatLon> getPoints() {
        return Collections.unmodifiableList(new ArrayList<>(points));
    }

    public int getPointCount() {
        return points.size();
    }

    private void record(GpsSample sample) {
        points.add(sample.getPosition());
        lastRecorded = sample;
    }
}
