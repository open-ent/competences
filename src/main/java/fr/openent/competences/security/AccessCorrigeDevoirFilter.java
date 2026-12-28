package fr.openent.competences.security;

import fr.openent.competences.Competences;
import fr.openent.competences.constants.Field;
import fr.openent.competences.helper.CorrigeHelper;
import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.openent.competences.security.utils.WorkflowActions;
import fr.wseduc.webutils.http.Binding;
import fr.wseduc.webutils.http.Renders;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;
import org.entcore.common.user.UserInfos;

import java.util.function.BiConsumer;

/**
 * Gestion du corrigé d'un devoir (dépôt, publication, suppression, lecture enseignant) : réservée à un Enseignant ou à un
 * Personnel, sur un devoir EXISTANT (404 sinon), dont il est propriétaire ou avec lequel il a un partage en modification ;
 * l'administration (ADMC ou « Viescolaire.view ») passe comme sur les routes existantes de modification de devoir.
 * Le droit « Viescolaire.view » seul ne suffit jamais : il est porté par les élèves et responsables de l'établissement
 * fictif de démo, le type de l'utilisateur est donc contrôlé en premier.
 */
public class AccessCorrigeDevoirFilter implements ResourcesProvider {

    /** Lit en base si le devoir existe et si l'utilisateur en est propriétaire ou partagé en modification : [existe, gérable]. */
    public interface DevoirLookup {
        void find(long idDevoir, String userId, Handler<boolean[]> handler);
    }

    private final DevoirLookup lookup;

    public AccessCorrigeDevoirFilter() {
        this(AccessCorrigeDevoirFilter::lookupInDatabase);
    }

    AccessCorrigeDevoirFilter(DevoirLookup lookup) {
        this.lookup = lookup;
    }

    private static void lookupInDatabase(long idDevoir, String userId, Handler<boolean[]> handler) {
        String devoirs = Competences.COMPETENCES_SCHEMA + "." + Field.DEVOIRS_TABLE;
        String shares = Competences.COMPETENCES_SCHEMA + "." + Field.DEVOIR_SHARE_TABLE;
        String sql = "SELECT count(*) AS total, count(*) FILTER (WHERE d." + Field.OWNER + " = ? OR ? IN (SELECT member_id FROM "
                + shares + " WHERE resource_id = d.id AND action = '" + Competences.DEVOIR_ACTION_UPDATE + "')) AS gerable "
                + "FROM " + devoirs + " d WHERE d.id = ?";
        Sql.getInstance().prepared(sql, new JsonArray().add(userId).add(userId).add(idDevoir),
                SqlResult.validUniqueResultHandler(result -> {
                    if (result.isLeft()) {
                        handler.handle(new boolean[]{false, false});
                    } else {
                        handler.handle(new boolean[]{result.right().getValue().getLong("total", 0L) > 0,
                                result.right().getValue().getLong("gerable", 0L) > 0});
                    }
                }));
    }

    @Override
    public void authorize(final HttpServerRequest request, Binding binding, final UserInfos user, final Handler<Boolean> handler) {
        if (user == null || !CorrigeHelper.isStaffType(user.getType())) {
            handler.handle(false);
            return;
        }
        final long idDevoir;
        try {
            idDevoir = Long.parseLong(request.params().get(Field.IDDEVOIR));
        } catch (NumberFormatException e) {
            handler.handle(false);
            return;
        }
        final boolean isAdmin = user.isADMC() || WorkflowActionUtils.hasRight(user, WorkflowActions.ADMIN_RIGHT.toString());
        request.pause();
        lookup.find(idDevoir, user.getUserId(), found -> {
            CorrigeHelper.ManageAccess access = CorrigeHelper.manageAccess(user.getType(), found[0], isAdmin, found[1]);
            request.resume();
            if (access == CorrigeHelper.ManageAccess.NOT_FOUND) {
                Renders.notFound(request, "Devoir introuvable.");
            } else {
                handler.handle(access == CorrigeHelper.ManageAccess.ALLOWED);
            }
        });
    }
}
