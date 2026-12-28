package fr.openent.competences.helpers;

import fr.openent.competences.model.Service;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Règle des services facultatifs : une matière dont la modalité est « F » (option facultative)
 * garde sa propre moyenne mais n'entre pas dans les moyennes générales (élève, classe, minimum, maximum).
 * <p>
 * Exemple : 18/20 en latin (F) et 10/20 en mathématiques (S) donnent une moyenne générale de 10.
 * Une matière suivie dans plusieurs services (co-enseignement, groupes) n'est facultative que si
 * TOUS ses services le sont : un seul service obligatoire suffit à la compter.
 */
public final class ServiceFacultatifHelper {
    public static final String MODALITE_FACULTATIVE = "F";
    /** Clé posée sur chaque matière du suivi des acquis pour que le bulletin et les écrans l'affichent. */
    public static final String FACULTATIF = "facultatif";

    private ServiceFacultatifHelper() {
    }

    /** Identifiants des matières facultatives, d'après les services (JSON de vie-scolaire, clés id_matiere et modalite). */
    public static Set<String> matieresFacultatives(JsonArray services) {
        Map<String, Boolean> toutesFacultatives = new HashMap<>();
        if (services != null) {
            for (int i = 0; i < services.size(); i++) {
                JsonObject service = services.getJsonObject(i);
                accumuler(toutesFacultatives, service.getString("id_matiere"), service.getString("modalite"));
            }
        }
        return retenir(toutesFacultatives);
    }

    /** Même règle, à partir des services déjà convertis en objets. */
    public static Set<String> matieresFacultatives(List<Service> services) {
        Map<String, Boolean> toutesFacultatives = new HashMap<>();
        if (services != null) {
            for (Service service : services) {
                if (service.getMatiere() != null) {
                    accumuler(toutesFacultatives, service.getMatiere().getId(), service.getModalite());
                }
            }
        }
        return retenir(toutesFacultatives);
    }

    /** Vrai si la matière du suivi des acquis porte la marque posée par le bilan périodique. */
    public static boolean estFacultative(JsonObject matiere) {
        return matiere != null && Boolean.TRUE.equals(matiere.getBoolean(FACULTATIF, false));
    }

    private static void accumuler(Map<String, Boolean> toutesFacultatives, String idMatiere, String modalite) {
        if (idMatiere == null) {
            return;
        }
        boolean facultatif = MODALITE_FACULTATIVE.equals(modalite);
        toutesFacultatives.merge(idMatiere, facultatif, (avant, maintenant) -> avant && maintenant);
    }

    private static Set<String> retenir(Map<String, Boolean> toutesFacultatives) {
        Set<String> resultat = new HashSet<>();
        toutesFacultatives.forEach((id, facultative) -> {
            if (facultative) {
                resultat.add(id);
            }
        });
        return resultat;
    }
}
