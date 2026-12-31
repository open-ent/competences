package fr.openent.competences.utils;

public final class UtilsLsu {
    private UtilsLsu() {}

    /**
     * L'export LSU exige l'identifiant « base élèves » (attachmentId de l'annuaire), un nombre.
     * Ex. : "1234567" convient ; absent, vide ou "abc" non.
     */
    public static boolean aUnIdentifiantBaseEleves(String attachmentId) {
        return attachmentId != null && attachmentId.matches("\\d+");
    }
}
