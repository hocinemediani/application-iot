package com.example.ghostradar.ui;

import java.util.Locale;

/**
 * Formatage des libellés d'alerte de mine, sans dépendance Android.
 */
public final class MineAlertFormatter {

    private MineAlertFormatter() {
    }

    /**
     * Formate le temps de stun restant pour le bandeau d'alerte.
     *
     * <p>La virgule décimale française est forcée indépendamment de la locale
     * du téléphone, conformément à {@code UI_LANGUAGE = FRENCH}.</p>
     *
     * @param remainingS temps restant en secondes, fini et positif ou nul
     * @return libellé du type {@code "9,4 s"}
     * @throws IllegalArgumentException si la valeur est invalide
     */
    public static String formatRemaining(double remainingS) {
        if (!Double.isFinite(remainingS) || remainingS < 0.0) {
            throw new IllegalArgumentException(
                    "remainingS must be finite and non-negative");
        }
        return String.format(Locale.FRENCH, "%.1f s", remainingS);
    }
}
