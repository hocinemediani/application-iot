package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.Validation;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.LatLon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Traceur manuel d'un polygone d'obstacle fermé.
 *
 * <p>L'utilisateur ajoute des points un par un ; un point trop proche d'un
 * point déjà présent (moins de {@code MIN_VERTEX_DISTANCE_M}) est ignoré. La
 * fermeture est automatique : {@link #close()} construit un
 * {@link GeoPolygon} dont la dernière arête relie implicitement le dernier
 * sommet au premier. Seules les règles géométriques du polygone sont vérifiées
 * ici (minimum de sommets, doublons, auto-intersections, aire non nulle) ; la
 * topologie vis-à-vis du périmètre extérieur et des autres obstacles reste
 * contrôlée par {@code PlayArea} à sa construction.</p>
 *
 * <p>Le dernier point peut être retiré tant que
 * {@code CARTOGRAPHY_UNDO_ENABLED} est vrai. Après une fermeture réussie, le
 * traceur est figé : {@link #addPoint(LatLon)} lève
 * {@link IllegalStateException} et {@link #undoLastPoint()} renvoie
 * {@code false}. {@link #reset()} permet de tracer un nouvel obstacle.</p>
 *
 * <p>Classe à état, non thread-safe, prévue pour le thread UI.</p>
 */
public final class ObstacleTracer {

    private final int minVertices;
    private final double minVertexDistanceM;
    private final double earthRadiusM;
    private final boolean undoEnabled;
    private final List<LatLon> points = new ArrayList<>();

    private GeoPolygon polygon;
    private boolean closed;

    /**
     * @throws IllegalArgumentException si la configuration est nulle ou si ses
     *         seuils de polygone sont invalides
     */
    public ObstacleTracer(GameConfig config) {
        Validation.requireNonNull("config", config);
        this.minVertices = config.getMinPolygonVertices();
        if (minVertices < 3) {
            throw new IllegalArgumentException("minPolygonVertices must be at least 3");
        }
        this.minVertexDistanceM = Validation.requirePositiveFinite(
                "minVertexDistanceM", config.getMinVertexDistanceM());
        this.earthRadiusM = Validation.requirePositiveFinite(
                "earthRadiusM", config.getEarthRadiusM());
        this.undoEnabled = config.isCartographyUndoEnabled();
    }

    /**
     * Ajoute un point au tracé en cours.
     *
     * @return {@code true} si le point a été ajouté, {@code false} s'il est
     *         trop proche d'un point existant et a été ignoré
     * @throws IllegalArgumentException  si le point est nul
     * @throws IllegalStateException     si le tracé est déjà fermé
     */
    public boolean addPoint(LatLon point) {
        if (closed) {
            throw new IllegalStateException("tracer is closed; call reset()");
        }
        Validation.requireNonNull("point", point);
        for (LatLon existing : points) {
            if (GeoMath.haversineDistanceMeters(existing, point, earthRadiusM)
                    < minVertexDistanceM) {
                return false;
            }
        }
        points.add(point);
        return true;
    }

    /**
     * Retire le dernier point ajouté.
     *
     * @return {@code true} si un point a été retiré
     */
    public boolean undoLastPoint() {
        if (closed || !undoEnabled || points.isEmpty()) {
            return false;
        }
        points.remove(points.size() - 1);
        return true;
    }

    /**
     * Ferme le tracé et construit le polygone.
     *
     * <p>En cas de refus, le tracé reste ouvert et conserve ses points ; il
     * peut être corrigé puis refermé. Un appel après une fermeture réussie
     * renvoie de nouveau {@link ObstacleTraceResult#COMPLETED}.</p>
     *
     * @return le résultat de la fermeture
     */
    public ObstacleTraceResult close() {
        if (closed) {
            return ObstacleTraceResult.COMPLETED;
        }
        if (points.size() < minVertices) {
            return ObstacleTraceResult.MIN_VERTICES;
        }
        if (GeoPolygon.hasDuplicateVertices(points, minVertexDistanceM, earthRadiusM)) {
            return ObstacleTraceResult.DUPLICATE_VERTEX;
        }
        if (GeoPolygon.hasSelfIntersection(points)) {
            return ObstacleTraceResult.SELF_INTERSECTION;
        }
        if (GeoPolygon.isDegenerate(points)) {
            return ObstacleTraceResult.DEGENERATE;
        }
        polygon = new GeoPolygon(points, minVertices, minVertexDistanceM, earthRadiusM);
        closed = true;
        return ObstacleTraceResult.COMPLETED;
    }

    /**
     * Efface le tracé courant et repart d'un obstacle vide.
     */
    public void reset() {
        points.clear();
        polygon = null;
        closed = false;
    }

    /**
     * @return copie non modifiable des points, dans l'ordre d'ajout
     */
    public List<LatLon> getPoints() {
        return Collections.unmodifiableList(new ArrayList<>(points));
    }

    public int getPointCount() {
        return points.size();
    }

    /**
     * @return polygone fermé si {@link #close()} a réussi, sinon vide
     */
    public Optional<GeoPolygon> getPolygon() {
        return Optional.ofNullable(polygon);
    }

    public boolean isClosed() {
        return closed;
    }
}
