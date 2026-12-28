package fr.openent.competences.helper;

import fr.openent.competences.enums.AverageRounding;

public class NumberHelper {

    private NumberHelper() {
        throw new IllegalStateException("Utility class");
    }

    public static double roundUp(double number, double precision) {
        return Math.round(number * precision) / precision;
    }
    public static double roundUpTenth(double number) {
        return roundUp(number, 1e1);
    }

    /**
     * Arrondit une moyenne pour l'affichage selon le mode de l'établissement.
     * Exemple : 12,37 donne 12,4 (dixième), 12,5 (demi-point) ou 12 (unité) ; 12,75 donne 12,8, 13 ou 13.
     */
    public static double roundAverage(double number, AverageRounding mode) {
        if (mode == AverageRounding.HALF) return Math.round(number * 2) / 2.0;
        if (mode == AverageRounding.UNIT) return (double) Math.round(number);
        return roundUpTenth(number);
    }
}
