package fr.openent.competences.security;

import fr.openent.competences.AccessEventBus;
import fr.openent.competences.constants.Field;
import fr.openent.competences.security.utils.FilterUserUtils;
import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.openent.competences.security.utils.WorkflowActions;
import fr.wseduc.webutils.http.Binding;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

/**
 * Écriture et suppression de l'avis du conseil de classe et de l'avis d'orientation.
 * Le droit seul ne suffit pas : l'établissement visé doit être l'un de ceux de la personne, et un élève ou un responsable est
 * toujours refusé. Exemple : le rôle de lecture des élèves porte ce droit, un élève ne peut pas écrire son propre avis.
 */
public class SetAvisConseilFilter implements ResourcesProvider {
    @Override
    public void authorize(HttpServerRequest resourceRequest, Binding binding, UserInfos user, Handler<Boolean> handler) {
        if (user.isADMC()) {
            handler.handle(true);
            return;
        }
        String method = resourceRequest.method().toString();
        if (WorkflowActionUtils.isStudentOrRelative(user) || !("POST".equals(method) || "DELETE".equals(method))) {
            resourceRequest.resume();
            handler.handle(false);
        } else if ("POST".equals(method)) {
            RequestUtils.bodyToJson(resourceRequest, body ->
                    authorize(user, body.getString(Field.ID_ELEVE), body.getString(Field.ID_STRUCTURE), handler));
        } else {
            authorize(user, resourceRequest.params().get(Field.ID_ELEVE), resourceRequest.params().get(Field.ID_STRUCTURE), handler);
        }
    }

    /** Dans l'établissement : droit de saisir les avis, ou professeur principal de l'élève. */
    static void authorize(UserInfos user, String idEleve, String idStructure, Handler<Boolean> handler) {
        if (idEleve == null || idStructure == null || user.getStructures() == null
                || !new FilterUserUtils(user, null).validateStructure(idStructure)) {
            handler.handle(false);
        } else if (WorkflowActionUtils.hasRight(user, WorkflowActions.SET_AVIS_CONSEIL.toString())) {
            handler.handle(true);
        } else {
            WorkflowActionUtils.hasHeadTeacherRight(user, null, null, null, new JsonArray().add(idEleve),
                    AccessEventBus.getInstance().getEventBus(), idStructure,
                    event -> handler.handle(event.isRight() && Boolean.TRUE.equals(event.right().getValue())));
        }
    }
}
