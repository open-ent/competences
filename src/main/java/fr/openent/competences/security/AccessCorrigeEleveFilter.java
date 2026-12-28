package fr.openent.competences.security;

import fr.openent.competences.constants.Field;
import fr.openent.competences.helper.CorrigeHelper;
import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

/**
 * Corrigé d'un devoir ouvert « au nom » d'un élève : l'utilisateur doit être cet élève ou l'un de ses responsables.
 * Le contrôle de la classe et de la publication est fait ensuite par le contrôleur (il lit la base).
 */
public class AccessCorrigeEleveFilter implements ResourcesProvider {
    @Override
    public void authorize(HttpServerRequest request, Binding binding, UserInfos user, Handler<Boolean> handler) {
        handler.handle(user != null
                && CorrigeHelper.isStudentOrParent(user.getUserId(), user.getChildrenIds(), request.params().get(Field.IDELEVE)));
    }
}
