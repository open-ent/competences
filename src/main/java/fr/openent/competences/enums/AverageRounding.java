package fr.openent.competences.enums;

/**
 * Arrondi d'AFFICHAGE d'une moyenne, réglé par établissement. La moyenne calculée n'est pas modifiée.
 * Exemple avec 12,37 : au dixième 12,4 ; au demi-point 12,5 ; à l'unité 12.
 */
public enum AverageRounding {
    /** Au dixième : comportement historique, valeur par défaut. */
    TENTH,
    /** Au demi-point le plus proche. */
    HALF,
    /** À l'unité la plus proche. */
    UNIT;

    /** Lit une valeur saisie ou stockée ; toute valeur inconnue ou absente donne le dixième. */
    public static AverageRounding fromString(String value) {
        if (value == null) return TENTH;
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return TENTH;
        }
    }

    /** Vrai si la valeur est un mode connu (contrôle d'une saisie). */
    public static boolean isValid(String value) {
        if (value == null) return false;
        try {
            valueOf(value.trim().toUpperCase());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
