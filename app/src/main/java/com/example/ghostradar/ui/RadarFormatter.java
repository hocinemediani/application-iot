package com.example.ghostradar.ui;

/**
 * Formatage des libellés du radar, sans dépendance Android.
 */
public final class RadarFormatter {

    private RadarFormatter() {
    }

    /**
     * Formate la distance affichée sous le radar.
     *
     * <p>La distance est arrondie au mètre. Au-delà de la portée, seul le
     * seuil est affiché ({@code "> 100 m"}) puisque le point est masqué.</p>
     *
     * @param distanceM   distance réelle en mètres, finie et positive ou nulle
     * @param rangeM      portée du radar, finie et strictement positive
     * @param showDistance {@code false} pour masquer complètement le libellé
     * @return libellé prêt à dessiner, ou chaîne vide si masqué
     * @throws IllegalArgumentException si une valeur est invalide
     */
    public static String formatDistance(double distanceM, double rangeM, boolean showDistance) {
        if (!Double.isFinite(distanceM) || distanceM < 0.0) {
            throw new IllegalArgumentException("distanceM must be finite and non-negative");
        }
        if (!Double.isFinite(rangeM) || rangeM <= 0.0) {
            throw new IllegalArgumentException("rangeM must be finite and positive");
        }
        if (!showDistance) {
            return "";
        }
        if (distanceM > rangeM) {
            return "> " + Math.round(rangeM) + " m";
        }
        return Math.round(distanceM) + " m";
    }
}
