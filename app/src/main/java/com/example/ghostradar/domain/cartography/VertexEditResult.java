package com.example.ghostradar.domain.cartography;

/**
 * Résultat d'une opération d'édition de polygone.
 *
 * <p>{@link #APPLIED} indique que le polygone a été modifié (ou était déjà dans
 * l'état demandé). Les autres valeurs décrivent le refus opposé par la
 * validation ; dans ce cas le polygone reste inchangé.</p>
 */
public enum VertexEditResult {

    /** L'opération est acceptée. */
    APPLIED,

    /** La suppression ferait passer le polygone sous le minimum de sommets. */
    MIN_VERTICES,

    /** Un sommet serait à moins de la distance minimale d'un autre. */
    DUPLICATE_VERTEX,

    /** Deux arêtes non adjacentes se croiseraient. */
    SELF_INTERSECTION,

    /** Tous les sommets seraient alignés (aire nulle). */
    DEGENERATE;

    /**
     * @return {@code true} si l'opération a été acceptée
     */
    public boolean isApplied() {
        return this == APPLIED;
    }
}
