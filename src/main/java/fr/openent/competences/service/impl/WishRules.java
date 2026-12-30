package fr.openent.competences.service.impl;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Règles des vœux d'orientation, sans accès aux données. */
public final class WishRules {

    public static final List<String> REPLIES = Arrays.asList("FAVORABLE", "RESERVE", "DEFAVORABLE");
    public static final int MAX_COMMENT = 500;

    private WishRules() {
    }

    /** Date du jour à Paris : à 23 h 30 UTC le 15 mars, on est déjà le 16. */
    public static LocalDate today() {
        return LocalDate.now(ZoneId.of("Europe/Paris"));
    }

    /** Les deux jours sont compris. Exemple : du « 2027-03-01 » au « 2027-03-15 », le 15 est ouvert, le 16 fermé. */
    public static boolean isOpen(String ouverture, String fermeture, LocalDate jour) {
        return !jour.isBefore(LocalDate.parse(ouverture)) && !jour.isAfter(LocalDate.parse(fermeture));
    }

    /**
     * Contrôle la liste saisie, dans l'ordre de préférence. Exemple : deux fois la même orientation -> « doublon ».
     * Une liste vide est acceptée : elle retire les vœux.
     *
     * @return null si la liste est valide, sinon le motif du refus
     */
    public static String invalidWishes(Object voeux, int maximum, Set<Long> orientationsProposees) {
        if (!(voeux instanceof JsonArray)) return "voeux";
        JsonArray liste = (JsonArray) voeux;
        if (liste.size() > maximum) return "nombre";
        Set<Long> vues = new HashSet<>();
        for (Object element : liste) {
            if (!(element instanceof JsonObject)) return "voeux";
            JsonObject voeu = (JsonObject) element;
            Object option = voeu.getValue("id_option");
            if (!(option instanceof Integer || option instanceof Long)
                    || !orientationsProposees.contains(((Number) option).longValue())) return "orientation";
            if (!vues.add(((Number) option).longValue())) return "doublon";
            if (!isComment(voeu.getValue("commentaire"))) return "commentaire";
        }
        return null;
    }

    public static boolean isComment(Object commentaire) {
        return commentaire == null || (commentaire instanceof String && ((String) commentaire).length() <= MAX_COMMENT);
    }

    /** Une réponse absente (null) retire la réponse. */
    public static boolean isReply(Object reponse) {
        return reponse == null || (reponse instanceof String && REPLIES.contains(reponse));
    }
}
