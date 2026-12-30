package fr.openent.competences.security;

import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.openent.competences.security.utils.WorkflowActions;
import fr.openent.competences.constants.Field;
import fr.wseduc.webutils.http.Binding;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

public class CreateSyntheseBilanPeriodiqueFilter implements ResourcesProvider {
    @Override
    public void authorize(HttpServerRequest resourceRequest, Binding binding, UserInfos user, Handler<Boolean> handler) {
        if (user.isADMC()) {
            handler.handle(true);
            return;
        }
        if (WorkflowActionUtils.isStudentOrRelative(user)) {
            resourceRequest.resume();
            handler.handle(false);
            return;
        }
        RequestUtils.bodyToJson(resourceRequest, body -> {
            // La classe arrive dans l'adresse (ancien écran) ou dans le contenu (écran actuel).
            final String fromUrl = resourceRequest.params().get(Field.ID_CLASSE);
            authorize(user, fromUrl != null ? fromUrl : body.getString(Field.ID_CLASSE), body.getString(Field.ID_STRUCTURE), handler);
        });
    }

    /** Exemple : une personne du collège A ne peut pas écrire la synthèse d'un élève du collège B, même avec le droit. */
    static void authorize(UserInfos user, String idClasse, String idStructure, Handler<Boolean> handler) {
        if (idClasse == null || idStructure == null || WorkflowActionUtils.isStudentOrRelative(user)
                || user.getStructures() == null || !user.getStructures().contains(idStructure)) {
            handler.handle(false);
        } else if (WorkflowActionUtils.hasRight(user, WorkflowActions.CREATE_SYNTHESE_BILAN_PERIODIQUE.toString())) {
            handler.handle(true);
        } else {
            WorkflowActionUtils.hasHeadTeacherRight(user, new JsonArray().add(idClasse), null, null, null, null, null,
                    event -> handler.handle(event.isRight() && Boolean.TRUE.equals(event.right().getValue())));
        }
    }
}
