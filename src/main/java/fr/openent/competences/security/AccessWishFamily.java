package fr.openent.competences.security;

import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

/**
 * Vœux d'un élève (idEleve) côté famille : l'élève et ses responsables lisent, seuls les responsables écrivent.
 * Le profil est contrôlé, pas un droit : le rôle de lecture des élèves porte aussi des droits de personnel.
 */
public class AccessWishFamily implements ResourcesProvider {

    @Override
    public void authorize(HttpServerRequest request, Binding binding, UserInfos user, Handler<Boolean> handler) {
        handler.handle(isAllowed(user, request.params().get("idEleve"), "GET".equals(request.method().toString())));
    }

    static boolean isAllowed(UserInfos user, String idEleve, boolean lecture) {
        if (!AccessOwnArchivedBulletins.isAllowed(user, idEleve)) return false;
        return lecture || "Relative".equals(user.getType());
    }
}
