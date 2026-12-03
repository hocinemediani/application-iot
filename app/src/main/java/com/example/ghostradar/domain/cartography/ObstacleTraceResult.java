package com.example.ghostradar.domain.cartography;

/**
 * Résultat de la fermeture d'un tracé d'obstacle.
 *
 * <p>{@link #COMPLETED} indique que le polygone a été construit et validé ;
 * les autres valeurs décrivent le refus. Dans ce cas le tracé reste ouvert et
 * modifiable (ajout de points, undo) pour permettre une correction.</p>
 */
public enum ObstacleTraceResult {

    /** Le polygone fermé est valide. */
    COMPLETED,

    /** Le tracé contient moins de sommets que le minimum configuré. */
    MIN_VERTICES,

    /** Deux sommets sont à moins de la distance minimale configurée. */
    DUPLICATE_VERTEX,

    /** Deux arêtes non adjacentes se croisent. */
    SELF_INTERSECTION,

    /** Tous les sommets sont alignés (aire nulle). */
    DEGENERATE;

    /**
     * @return {@code true} si le tracé a été fermé avec succès
     */
    public boolean isCompleted() {
        return this == COMPLETED;
    }
}
