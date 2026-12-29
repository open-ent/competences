package fr.openent.competences.security;

import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;

import static fr.openent.competences.Competences.ID_ELEVE_KEY;

/**
 * Bulletins des années précédentes : l'élève pour lui-même, un responsable pour ses enfants. Les personnels passent par
 * les archives de l'établissement (/archive-bulletin), jamais par cette route.
 */
public class AccessOwnArchivedBulletins implements ResourcesProvider {
    @Override
    public void authorize(HttpServerRequest request, Binding binding, UserInfos user, Handler<Boolean> handler) {
        handler.handle(isAllowed(user, request.params().get(ID_ELEVE_KEY)));
    }

    /** Exemple : parent de "e1" -> oui pour "e1", non pour "e2" ; élève "e1" -> oui pour "e1" seulement ; enseignant -> non. */
    static boolean isAllowed(UserInfos user, String idEleve) {
        if (user == null || idEleve == null) return false;
        if ("Student".equals(user.getType())) return idEleve.equals(user.getUserId());
        return "Relative".equals(user.getType()) && AccessChildrenParentFilter.isMyChild(user, idEleve);
    }
}
