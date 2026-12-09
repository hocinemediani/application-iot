package com.example.ghostradar.ui;

/**
 * Événements de jeu bénéficiant d'un retour sonore et/ou vibratoire court.
 *
 * <p>Le Screamer possède son propre retour sensoriel ; cette énumération ne
 * couvre que les événements courants de la boucle de jeu.</p>
 */
public enum FeedbackEvent {
    SPAWN,
    MINE_STUN,
    CAPTURE_SUCCESS,
    CAPTURE_FAILURE
}
