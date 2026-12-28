package fr.openent.competences.security;

import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

import java.util.List;

/**
 * Réglage d'un établissement réservé à la direction / aux personnes habilitées de CET établissement : règle de
 * {@link AdministratorRight} (« Viescolaire.view » + accès à Compétences + établissement de l'URL parmi ceux de
 * l'utilisateur) ET profil Personnel. Un élève, un responsable ou un enseignant qui porterait « Viescolaire.view »
 * (rôle « viescolaire - Lecture » de l'établissement fictif de démo) est refusé. L'ADMC passe toujours.
 */
public class AdministratorPersonnelRight implements ResourcesProvider {

    @Override
    public void authorize(HttpServerRequest request, Binding binding, UserInfos user, Handler<Boolean> handler) {
        if (user == null) {
            handler.handle(false);
            return;
        }
        if (user.isADMC()) {
            handler.handle(true);
            return;
        }
        if (!"Personnel".equals(user.getType())) {
            handler.handle(false);
            return;
        }
        new AdministratorRight().authorize(request, binding, user, handler);
    }

    /**
     * L'établissement du corps de la requête est celui contrôlé par le filtre (paramètre d'URL), et l'utilisateur en fait partie.
     * Exemple : URL ?structureId=A et corps structureId=A, utilisateur de A -> oui ; URL A mais corps B -> non (on ne règle
     * pas B avec le droit de A) ; ADMC -> oui pour tout établissement.
     */
    public static boolean isSameStructure(boolean isAdmc, List<String> userStructures, String urlStructure, String bodyStructure) {
        if (bodyStructure == null) return false;
        if (isAdmc) return true;
        return bodyStructure.equals(urlStructure) && userStructures != null && userStructures.contains(bodyStructure);
    }
}
