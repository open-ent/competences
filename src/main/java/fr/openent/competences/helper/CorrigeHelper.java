package fr.openent.competences.helper;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.util.Collection;
import java.util.List;

/**
 * Règles du corrigé d'un devoir (un fichier par devoir, publié ou non). Fonctions pures, testées sans base ni stockage.
 */
public final class CorrigeHelper {
    /** Taille maximum du fichier : 10 Mo. */
    public static final long MAX_SIZE = 10L * 1024 * 1024;

    private CorrigeHelper() {
    }

    /** Issue du contrôle d'accès d'un utilisateur à la gestion du corrigé d'un devoir. */
    public enum ManageAccess { NOT_FOUND, ALLOWED, FORBIDDEN }

    /**
     * Seuls un Enseignant ou un Personnel gèrent un corrigé : jamais un élève ni un responsable, même s'ils portent le
     * droit d'application « Viescolaire.view ». Exemple : "Teacher" -> oui ; "Personnel" -> oui ; "Student", "Relative" -> non.
     */
    public static boolean isStaffType(String userType) {
        return "Teacher".equals(userType) || "Personnel".equals(userType);
    }

    /**
     * Décision de gestion du corrigé (dépôt, publication, suppression, lecture enseignant) : devoir inconnu -> NOT_FOUND ;
     * sinon autorisé pour l'administration (ADMC ou « Viescolaire.view », comme les routes existantes de suppression de
     * devoir), le propriétaire du devoir ou un utilisateur avec qui il est partagé en modification.
     * Exemple : devoir 999999 inexistant -> NOT_FOUND ; enseignant ni propriétaire ni partagé -> FORBIDDEN.
     */
    public static ManageAccess manageAccess(String userType, boolean devoirExists, boolean isAdmin, boolean ownerOrShared) {
        if (!isStaffType(userType)) return ManageAccess.FORBIDDEN;
        if (!devoirExists) return ManageAccess.NOT_FOUND;
        return (isAdmin || ownerOrShared) ? ManageAccess.ALLOWED : ManageAccess.FORBIDDEN;
    }

    /**
     * Qui peut demander le corrigé « au nom » d'un élève : l'élève lui-même ou l'un de ses responsables.
     * Exemple : parent de l'élève A demandant A -> oui ; le même parent demandant B -> non ; élève A demandant B -> non.
     */
    public static boolean isStudentOrParent(String userId, List<String> childrenIds, String studentId) {
        if (userId == null || studentId == null) return false;
        return userId.equals(studentId) || (childrenIds != null && childrenIds.contains(studentId));
    }

    /**
     * Le corrigé est ouvrable par l'élève si, et seulement si, il est publié ET que l'élève fait partie d'une classe ou d'un
     * groupe auquel le devoir est donné. Exemple : devoir donné à la 6A, corrigé publié, élève de la 6A -> oui ;
     * élève de la 6B -> non ; élève de la 6A mais corrigé non publié -> non.
     */
    public static boolean canOpen(boolean published, Collection<String> devoirGroups, Collection<String> studentGroups) {
        if (!published || devoirGroups == null || studentGroups == null) return false;
        for (String group : devoirGroups) {
            if (group != null && studentGroups.contains(group)) return true;
        }
        return false;
    }

    /** Message (français) si la taille est refusée, null si elle est acceptée. */
    public static String sizeError(long size, String name) {
        if (size > MAX_SIZE) {
            return "Le fichier « " + name + " » dépasse la taille maximale de " + (MAX_SIZE / (1024 * 1024)) + " Mo.";
        }
        return null;
    }

    /** Vue de l'enseignant : tout sauf l'identifiant interne du fichier. Aucun corrigé -> objet vide { exists: false }. */
    public static JsonObject forTeacher(JsonObject row) {
        if (row == null) return new JsonObject().put("exists", false);
        return new JsonObject()
                .put("exists", true)
                .put("name", row.getString("nom"))
                .put("content_type", row.getString("type_contenu"))
                .put("size", row.getValue("taille"))
                .put("published", Boolean.TRUE.equals(row.getBoolean("publie")))
                .put("publication_date", row.getString("date_publication"))
                .put("deposit_date", row.getString("date_depot"));
    }

    /** Vue de l'élève et des responsables : nom, type, taille, date de publication. */
    public static JsonObject forFamily(JsonObject row) {
        return new JsonObject()
                .put("exists", true)
                .put("name", row.getString("nom"))
                .put("content_type", row.getString("type_contenu"))
                .put("size", row.getValue("taille"))
                .put("publication_date", row.getString("date_publication"));
    }

    /** Valeurs d'une colonne texte d'un résultat SQL. */
    public static List<String> column(JsonArray rows, String column) {
        List<String> values = new java.util.ArrayList<>();
        if (rows == null) return values;
        for (Object item : rows) {
            if (item instanceof JsonObject && ((JsonObject) item).getString(column) != null) {
                values.add(((JsonObject) item).getString(column));
            }
        }
        return values;
    }
}
