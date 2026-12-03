package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.Validation;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.LatLon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Éditeur des sommets d'un polygone de cartographie.
 *
 * <p>Chaque opération produit un nouveau {@link GeoPolygon} validé avec les
 * seuils de {@link GameConfig} : minimum de sommets, distance minimale entre
 * sommets, absence d'auto-intersection et aire non nulle. Une opération
 * refusée laisse le polygone courant inchangé et ne crée pas d'étape
 * d'undo.</p>
 *
 * <p>L'historique d'undo est illimité tant que l'éditeur vit. Si
 * {@code CARTOGRAPHY_UNDO_ENABLED} est faux, aucune étape n'est conservée et
 * {@link #undo()} renvoie toujours {@code false}. Les erreurs de
 * programmation (null, index hors bornes) lèvent
 * {@link IllegalArgumentException} ; les refus géométriques sont signalés par
 * {@link VertexEditResult}.</p>
 *
 * <p>Classe à état, non thread-safe, prévue pour être utilisée depuis le thread
 * UI.</p>
 */
public final class PolygonVertexEditor {

    private final int minVertices;
    private final double minVertexDistanceM;
    private final double earthRadiusM;
    private final boolean undoEnabled;
    private final Deque<GeoPolygon> history = new ArrayDeque<>();

    private GeoPolygon polygon;

    /**
     * @throws IllegalArgumentException si un argument est nul, si le rayon
     *         terrestre du polygone diverge de celui de la configuration, ou si
     *         le polygone ne respecte pas les seuils de la configuration
     */
    public PolygonVertexEditor(GeoPolygon polygon, GameConfig config) {
        Validation.requireNonNull("polygon", polygon);
        Validation.requireNonNull("config", config);
        Validation.requireSameRadius("earthRadiusM", config.getEarthRadiusM(),
                polygon.getEarthRadiusM());
        this.minVertices = config.getMinPolygonVertices();
        this.minVertexDistanceM = config.getMinVertexDistanceM();
        this.earthRadiusM = config.getEarthRadiusM();
        this.undoEnabled = config.isCartographyUndoEnabled();
        // Revalide avec les seuils de la configuration, qui peuvent être plus
        // stricts que ceux ayant servi à construire le polygone d'origine.
        this.polygon = new GeoPolygon(polygon.getVertices(), minVertices,
                minVertexDistanceM, earthRadiusM);
    }

    /**
     * Construit un éditeur à partir d'une trace simplifiée.
     *
     * <p>La fermeture est implicite : le dernier sommet est relié au premier
     * par une arête, sans doublon explicite dans la liste.</p>
     *
     * @param trace positions ordonnées issues de la simplification
     * @param config configuration fournissant les seuils de validation
     * @return un éditeur initialisé avec le polygone validé
     * @throws IllegalArgumentException si un argument est nul ou si la trace ne
     *         forme pas un polygone valide
     */
    public static PolygonVertexEditor fromTrace(List<LatLon> trace, GameConfig config) {
        Validation.requireNonNull("trace", trace);
        Validation.requireNonNull("config", config);
        GeoPolygon polygon = new GeoPolygon(trace,
                config.getMinPolygonVertices(), config.getMinVertexDistanceM(),
                config.getEarthRadiusM());
        return new PolygonVertexEditor(polygon, config);
    }

    /**
     * @return polygone courant, toujours validé
     */
    public GeoPolygon getPolygon() {
        return polygon;
    }

    /**
     * @return {@code true} si une édition peut être annulée
     */
    public boolean canUndo() {
        return undoEnabled && !history.isEmpty();
    }

    /**
     * Déplace un sommet existant.
     *
     * @param index    index du sommet dans {@code [0, taille - 1]}
     * @param position nouvelle position
     * @return {@link VertexEditResult#APPLIED} si le polygone est modifié ou
     *         déjà à cette position, sinon la raison du refus
     * @throws IllegalArgumentException si l'index ou la position est invalide
     */
    public VertexEditResult moveVertex(int index, LatLon position) {
        requireVertexIndex(index);
        Validation.requireNonNull("position", position);
        List<LatLon> vertices = new ArrayList<>(polygon.getVertices());
        if (vertices.get(index).equals(position)) {
            return VertexEditResult.APPLIED;
        }
        vertices.set(index, position);
        return apply(vertices);
    }

    /**
     * Insère un sommet avant l'index demandé.
     *
     * @param index    position d'insertion dans {@code [0, taille]} ;
     *                 {@code index == taille} ajoute en fin
     * @param position position du nouveau sommet
     * @return {@link VertexEditResult#APPLIED} si l'insertion est acceptée,
     *         sinon la raison du refus
     * @throws IllegalArgumentException si l'index ou la position est invalide
     */
    public VertexEditResult addVertex(int index, LatLon position) {
        if (index < 0 || index > polygon.getVertices().size()) {
            throw new IllegalArgumentException("index out of range: " + index);
        }
        Validation.requireNonNull("position", position);
        List<LatLon> vertices = new ArrayList<>(polygon.getVertices());
        vertices.add(index, position);
        return apply(vertices);
    }

    /**
     * Supprime un sommet.
     *
     * @param index index du sommet dans {@code [0, taille - 1]}
     * @return {@link VertexEditResult#APPLIED} si la suppression est acceptée,
     *         sinon la raison du refus
     * @throws IllegalArgumentException si l'index est invalide
     */
    public VertexEditResult removeVertex(int index) {
        requireVertexIndex(index);
        List<LatLon> vertices = new ArrayList<>(polygon.getVertices());
        if (vertices.size() - 1 < minVertices) {
            return VertexEditResult.MIN_VERTICES;
        }
        vertices.remove(index);
        return apply(vertices);
    }

    /**
     * Annule la dernière édition appliquée.
     *
     * @return {@code true} si un état précédent a été restauré
     */
    public boolean undo() {
        if (!canUndo()) {
            return false;
        }
        polygon = history.pop();
        return true;
    }

    private VertexEditResult apply(List<LatLon> candidate) {
        if (candidate.size() < minVertices) {
            return VertexEditResult.MIN_VERTICES;
        }
        if (GeoPolygon.hasDuplicateVertices(candidate, minVertexDistanceM, earthRadiusM)) {
            return VertexEditResult.DUPLICATE_VERTEX;
        }
        if (GeoPolygon.hasSelfIntersection(candidate)) {
            return VertexEditResult.SELF_INTERSECTION;
        }
        if (GeoPolygon.isDegenerate(candidate)) {
            return VertexEditResult.DEGENERATE;
        }
        GeoPolygon edited = new GeoPolygon(candidate, minVertices,
                minVertexDistanceM, earthRadiusM);
        if (undoEnabled) {
            history.push(polygon);
        }
        polygon = edited;
        return VertexEditResult.APPLIED;
    }

    private void requireVertexIndex(int index) {
        if (index < 0 || index >= polygon.getVertices().size()) {
            throw new IllegalArgumentException("index out of range: " + index);
        }
    }
}
