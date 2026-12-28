package fr.openent.competences.security.utils;

import fr.openent.competences.constants.Field;
import org.entcore.common.user.UserInfos;

import java.util.List;

/**
 * Recoupe les paramètres de GET /competences/releve (idEleve, idClasse, idEtablissement)
 * avec l'identité de l'appelant.
 *
 * Le droit « access.releve » est porté par le rôle « competences - Lecture », que certains
 * groupes Élève et Responsable possèdent : sans ce recoupement, un élève pouvait lire le
 * relevé de toute une classe ou d'un autre élève.
 *
 * Seuls les profils Élève et Responsable sont restreints ; enseignants et personnels
 * conservent le comportement existant (relevé de classe, multigroupes, etc.).
 */
public final class ReleveAccessUtils {

    private ReleveAccessUtils() {
    }

    /**
     * @return null si l'accès est autorisé, sinon un message clair décrivant le refus.
     *
     * Exemples : élève A (classe 6A, collège X) demandant idEleve=B → refus ;
     * élève A demandant idEleve=A, idClasse=6A, idEtablissement=X → accepté ;
     * responsable de A demandant idEleve=A → accepté, idEleve absent (relevé de classe) → refus.
     */
    public static String motifRefus(UserInfos user, String idEleve, String idClasse, String idEtablissement) {
        final String type = user.getType();
        final boolean isStudent = Field.STUDENT.equals(type);
        final boolean isRelative = Field.RELATIVE.equals(type);
        if (!isStudent && !isRelative) {
            return null;
        }

        if (isBlank(idEleve)) {
            return "Le relevé de classe n'est pas accessible à un élève ou à un responsable : idEleve est obligatoire.";
        }

        if (isStudent) {
            if (!idEleve.equals(user.getUserId())) {
                return "Un élève ne peut consulter que son propre relevé.";
            }
        } else {
            final List<String> children = user.getChildrenIds();
            if (children == null || !children.contains(idEleve)) {
                return "Un responsable ne peut consulter que le relevé de ses enfants.";
            }
        }

        if (isBlank(idEtablissement) || user.getStructures() == null
                || !user.getStructures().contains(idEtablissement)) {
            return "Établissement non rattaché à l'utilisateur.";
        }

        // Pour un élève, la classe (ou le groupe) demandée doit faire partie de ses propres groupes.
        // Pour un responsable, les classes des enfants ne figurent pas dans UserInfos : seul l'enfant est recoupé.
        if (isStudent && !isBlank(idClasse)) {
            final boolean inClasses = user.getClasses() != null && user.getClasses().contains(idClasse);
            final boolean inGroups = user.getGroupsIds() != null && user.getGroupsIds().contains(idClasse);
            if (!inClasses && !inGroups) {
                return "Classe ou groupe non rattaché à l'élève.";
            }
        }
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
