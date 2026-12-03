package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.Validation;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Simplification d'une polyligne GPS par l'algorithme de Douglas-Peucker.
 *
 * <p>La polyligne est traitée comme une trace ouverte : le premier et le
 * dernier point sont toujours conservés, l'ordre est préservé, et un point
 * intermédiaire n'est gardé que si sa distance au segment courant dépasse
 * {@code DOUGLAS_PEUCKER_TOLERANCE_M}. Les points situés exactement à la
 * tolérance sont supprimés. La trace n'est ni fermée ni validée comme
 * polygone : ces étapes relèvent de l'édition cartographique.</p>
 *
 * <p>L'implémentation utilise une pile explicite plutôt qu'une récursion
 * pour rester robuste sur les longues traces.</p>
 */
public final class DouglasPeuckerSimplifier {

    private final double toleranceM;
    private final double earthRadiusM;

    /**
     * @throws IllegalArgumentException si la configuration est nulle ou si
     *         la tolérance/le rayon terrestre sont invalides
     */
    public DouglasPeuckerSimplifier(GameConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        Validation.requireNonNegativeFinite("douglasPeuckerToleranceM",
                config.getDouglasPeuckerToleranceM());
        Validation.requirePositiveFinite("earthRadiusM", config.getEarthRadiusM());
        this.toleranceM = config.getDouglasPeuckerToleranceM();
        this.earthRadiusM = config.getEarthRadiusM();
    }

    /**
     * Simplifie une polyligne.
     *
     * @param points positions ordonnées, sans {@code null}
     * @return copie non modifiable des positions conservées, dans l'ordre
     * @throws IllegalArgumentException si la liste ou un point est nul
     */
    public List<LatLon> simplify(List<LatLon> points) {
        if (points == null) {
            throw new IllegalArgumentException("points must not be null");
        }
        for (LatLon point : points) {
            if (point == null) {
                throw new IllegalArgumentException("points must not contain null");
            }
        }
        if (points.size() <= 2) {
            return Collections.unmodifiableList(new ArrayList<>(points));
        }

        int lastIndex = points.size() - 1;
        boolean[] keep = new boolean[points.size()];
        keep[0] = true;
        keep[lastIndex] = true;

        Deque<int[]> segments = new ArrayDeque<>();
        segments.push(new int[]{0, lastIndex});
        while (!segments.isEmpty()) {
            int[] segment = segments.pop();
            int start = segment[0];
            int end = segment[1];
            double maxDistanceM = -1.0;
            int maxIndex = -1;
            for (int i = start + 1; i < end; i++) {
                double distanceM = GeoMath.distancePointToSegmentMeters(
                        points.get(i), points.get(start), points.get(end), earthRadiusM);
                if (distanceM > maxDistanceM) {
                    maxDistanceM = distanceM;
                    maxIndex = i;
                }
            }
            if (maxIndex >= 0 && maxDistanceM > toleranceM) {
                keep[maxIndex] = true;
                segments.push(new int[]{start, maxIndex});
                segments.push(new int[]{maxIndex, end});
            }
        }

        List<LatLon> simplified = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (keep[i]) {
                simplified.add(points.get(i));
            }
        }
        return Collections.unmodifiableList(simplified);
    }
}
