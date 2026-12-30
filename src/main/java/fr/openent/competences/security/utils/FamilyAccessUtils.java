package fr.openent.competences.security.utils;

import fr.openent.competences.Competences;
import fr.openent.competences.constants.Field;
import io.vertx.core.MultiMap;
import org.entcore.common.user.UserInfos;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Limites propres aux élèves et aux responsables. Leur rôle de lecture a longtemps porté des droits de personnel : le droit seul
 * ne prouve donc rien pour ces deux profils. Exemple : un élève portant le droit d'export pouvait télécharger les bulletins de
 * tout le collège.
 */
public final class FamilyAccessUtils {
    /** Droits sans effet pour un élève ou un responsable, même si leur rôle les porte. */
    private static final Set<String> STAFF_ONLY = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            WorkflowActions.EXPORT_LSU.toString(),
            WorkflowActions.SET_AVIS_CONSEIL.toString(),
            WorkflowActions.CREATE_SYNTHESE_BILAN_PERIODIQUE.toString(),
            WorkflowActions.ACCESS_SUIVI_CLASSE.toString(),
            Competences.CAN_ACCESS_EXPORT_BULLETIN,
            Competences.CAN_UPDATE_RETARDS_AND_ABSENCES)));

    /** Noms sous lesquels les routes reçoivent l'identifiant de l'élève. */
    private static final List<String> STUDENT_PARAMS = Arrays.asList(Field.ID_ELEVE, "idEleve", Field.STUDENTID, "idStudent");

    private FamilyAccessUtils() {
    }

    public static boolean isStaffOnly(String action) {
        return STAFF_ONLY.contains(action);
    }

    /** Un personnel passe toujours ; un élève pour lui-même ; un responsable pour ses enfants. */
    public static boolean canReadStudent(UserInfos user, String idEleve) {
        if (user == null || idEleve == null) return false;
        if (!WorkflowActionUtils.isStudentOrRelative(user)) return true;
        return Field.STUDENT.equals(user.getType())
                ? idEleve.equals(user.getUserId())
                : user.getChildrenIds() != null && user.getChildrenIds().contains(idEleve);
    }

    /**
     * Tous les élèves nommés dans l'adresse sont-ils lisibles ? Chaque valeur compte : « ?idEleve=moi&id_eleve=un-autre » est
     * refusé. Une adresse sans élève (liste des avis possibles) est acceptée.
     */
    public static boolean canReadStudents(UserInfos user, MultiMap params) {
        return STUDENT_PARAMS.stream().flatMap(name -> params.getAll(name).stream()).allMatch(id -> canReadStudent(user, id));
    }
}
