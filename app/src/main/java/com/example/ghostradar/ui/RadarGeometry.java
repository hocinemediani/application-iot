package com.example.ghostradar.ui;

import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;

/**
 * Géométrie du radar « phone-up », sans dépendance Android.
 *
 * <p>Le contact est exprimé dans le repère du téléphone : l'axe {@code y}
 * positif pointe devant le joueur, l'axe {@code x} positif vers sa droite.
 * Un cap de {@code 0°} correspond au nord, sens horaire, comme la boussole.
 * Les coordonnées normalisées valent {@code distance / portée} : elles sont
 * dans {@code [-1, 1]} tant que la cible est à portée.</p>
 */
public final class RadarGeometry {

    private RadarGeometry() {
    }

    /**
     * Calcule la position radar d'un fantôme.
     *
     * @param player       position GPS du joueur
     * @param ghost        position GPS du fantôme
     * @param headingDeg   cap du téléphone en degrés (0 = nord, sens horaire)
     * @param rangeM       portée du radar en mètres, strictement positive
     * @param earthRadiusM rayon terrestre utilisé par Haversine
     * @return contact radar immuable
     * @throws IllegalArgumentException si un argument est nul ou invalide
     */
    public static RadarContact compute(LatLon player, LatLon ghost, double headingDeg,
                                       double rangeM, double earthRadiusM) {
        if (player == null) {
            throw new IllegalArgumentException("player must not be null");
        }
        if (ghost == null) {
            throw new IllegalArgumentException("ghost must not be null");
        }
        if (!Double.isFinite(headingDeg)) {
            throw new IllegalArgumentException("headingDeg must be finite");
        }
        if (!Double.isFinite(rangeM) || rangeM <= 0.0) {
            throw new IllegalArgumentException("rangeM must be finite and positive");
        }
        if (!Double.isFinite(earthRadiusM) || earthRadiusM <= 0.0) {
            throw new IllegalArgumentException("earthRadiusM must be finite and positive");
        }

        double distanceM = GeoMath.haversineDistanceMeters(player, ghost, earthRadiusM);
        double bearingDeg = GeoMath.initialBearingDegrees(player, ghost);
        double relativeBearingDeg = GeoMath.normalizeAngleDegrees(bearingDeg - headingDeg);
        double normalizedDistance = distanceM / rangeM;
        double relativeRad = Math.toRadians(relativeBearingDeg);
        double normalizedX = Math.sin(relativeRad) * normalizedDistance;
        double normalizedY = Math.cos(relativeRad) * normalizedDistance;

        return new RadarContact(distanceM, relativeBearingDeg,
                normalizedX, normalizedY, distanceM <= rangeM);
    }

    /**
     * Position d'un contact dans le repère phone-up.
     */
    public static final class RadarContact {

        private final double distanceM;
        private final double relativeBearingDeg;
        private final double normalizedX;
        private final double normalizedY;
        private final boolean inRange;

        private RadarContact(double distanceM, double relativeBearingDeg,
                             double normalizedX, double normalizedY, boolean inRange) {
            this.distanceM = distanceM;
            this.relativeBearingDeg = relativeBearingDeg;
            this.normalizedX = normalizedX;
            this.normalizedY = normalizedY;
            this.inRange = inRange;
        }

        public double getDistanceM() {
            return distanceM;
        }

        /**
         * Azimut relatif au cap du téléphone, dans {@code [0, 360)}.
         */
        public double getRelativeBearingDeg() {
            return relativeBearingDeg;
        }

        /**
         * Coordonnée normalisée vers la droite du téléphone.
         */
        public double getNormalizedX() {
            return normalizedX;
        }

        /**
         * Coordonnée normalisée vers l'avant du téléphone.
         */
        public double getNormalizedY() {
            return normalizedY;
        }

        /**
         * {@code true} si la distance est inférieure ou égale à la portée.
         */
        public boolean isInRange() {
            return inRange;
        }
    }
}
