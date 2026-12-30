package fr.openent.competences.security;

import fr.openent.competences.security.utils.FilterUserUtils;
import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

/**
 * Vœux d'une classe (idClasse, et établissement) : la direction de l'établissement, ou le professeur principal de la classe.
 * Le contrôleur vérifie ensuite que la campagne et l'élève relèvent bien de cet établissement et de cette classe.
 */
public class AccessWishClass implements ResourcesProvider {

    @Override
    public void authorize(HttpServerRequest request, Binding binding, UserInfos user, Handler<Boolean> handler) {
        String idClasse = request.params().get("idClasse");
        String structure = WorkflowActionUtils.getParamStructure(request);
        if (user == null || idClasse == null || structure == null) {
            handler.handle(false);
            return;
        }
        new AdministratorPersonnelRight().authorize(request, binding, user, direction -> {
            if (direction) {
                handler.handle(true);
            } else if (!"Teacher".equals(user.getType()) || user.getStructures() == null || !user.getStructures().contains(structure)) {
                handler.handle(false);
            } else {
                request.pause();
                FilterUserUtils.validateHeadTeacherWithClasses(user, new JsonArray().add(idClasse), result -> {
                    request.resume();
                    handler.handle(result.isRight() && Boolean.TRUE.equals(result.right().getValue()));
                });
            }
        });
    }
}
