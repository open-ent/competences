package fr.openent.competences.controllers;

import fr.openent.competences.security.AccessWishClass;
import fr.openent.competences.security.AccessWishFamily;
import fr.openent.competences.security.AdministratorPersonnelRight;
import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.openent.competences.service.impl.DefaultWishService;
import fr.openent.competences.service.impl.WishDirectory;
import fr.openent.competences.service.impl.WishRules;
import fr.wseduc.rs.ApiDoc;
import fr.wseduc.rs.Get;
import fr.wseduc.rs.Post;
import fr.wseduc.rs.Put;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.http.Renders;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.controller.ControllerHelper;
import org.entcore.common.http.filter.ResourceFilter;
import org.entcore.common.notification.TimelineHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.common.user.UserUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Vœux d'orientation : saisie par la famille, réponses par classe, publication et notifications. */
public class WishController extends ControllerHelper {

    private static final String FAMILY_URI = "/competences?ui=react#/voeux";

    private final DefaultWishService wishes = new DefaultWishService();
    private final WishDirectory directory = new WishDirectory();
    private final TimelineHelper timeline;

    public WishController(Vertx vertx, TimelineHelper timeline) {
        this.timeline = timeline;
    }

    @Get("/voeux/famille")
    @ApiDoc("Campagnes, orientations et vœux d'un élève (idEleve), pour lui-même ou son responsable")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessWishFamily.class)
    public void getFamilyWishes(final HttpServerRequest request) {
        String idEleve = request.params().get("idEleve");
        directory.classesOf(idEleve).compose(wishes::campaignsFor).compose(campaigns -> {
            Future<JsonArray> result = Future.succeededFuture(new JsonArray());
            for (Object o : campaigns) {
                JsonObject campaign = (JsonObject) o;
                result = result.compose(list -> familyView(campaign, idEleve).map(list::add));
            }
            return result;
        }).onSuccess(list -> Renders.renderJson(request, list)).onFailure(err -> fail(request, "getFamilyWishes", err));
    }

    /** Une réponse non publiée n'est pas envoyée à la famille. */
    private Future<JsonObject> familyView(JsonObject campaign, String idEleve) {
        long id = campaign.getLong("id");
        JsonArray eleve = new JsonArray().add(idEleve);
        return wishes.options(campaign.getString("id_structure")).compose(options ->
                wishes.wishes(id, eleve).compose(list -> wishes.lastChanges(id, eleve).map(changes -> campaign
                        .put("ouverte", WishRules.isOpen(campaign.getString("date_ouverture"), campaign.getString("date_fermeture"), WishRules.today()))
                        .put("orientations", options)
                        .put("voeux", hideUnpublished(list))
                        .put("derniere_saisie", changes.isEmpty() ? null : changes.getJsonObject(0)))));
    }

    static JsonArray hideUnpublished(JsonArray list) {
        list.forEach(o -> {
            JsonObject wish = (JsonObject) o;
            if (!Boolean.TRUE.equals(wish.getBoolean("publie"))) {
                wish.remove("reponse");
                wish.remove("reponse_commentaire");
            }
        });
        return list;
    }

    @Put("/voeux/famille/:id")
    @ApiDoc("Enregistre les vœux d'un élève (idEleve) pour une campagne ouverte ; corps : voeux [{id_option, commentaire}], dans l'ordre")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessWishFamily.class)
    public void saveFamilyWishes(final HttpServerRequest request) {
        String idEleve = request.params().get("idEleve");
        withId(request, id -> RequestUtils.bodyToJson(request, body -> UserUtils.getAuthenticatedUserInfos(eb, request)
                .onSuccess(user -> directory.classesOf(idEleve).compose(wishes::campaignsFor).onSuccess(campaigns -> {
                    JsonObject campaign = campaigns.stream().map(o -> (JsonObject) o)
                            .filter(c -> c.getLong("id") == id.longValue()).findFirst().orElse(null);
                    if (campaign == null) {
                        notFound(request);
                        return;
                    }
                    if (!WishRules.isOpen(campaign.getString("date_ouverture"), campaign.getString("date_fermeture"), WishRules.today())) {
                        request.response().setStatusCode(409).end();
                        return;
                    }
                    wishes.options(campaign.getString("id_structure")).onSuccess(options -> {
                        String invalid = WishRules.invalidWishes(body.getValue("voeux"), campaign.getInteger("nb_voeux"),
                                DefaultWishService.activeIds(options));
                        if (invalid != null) {
                            badRequest(request, invalid);
                            return;
                        }
                        wishes.save(id, idEleve, body.getJsonArray("voeux"), user.getUserId(), user.getUsername())
                                .onSuccess(done -> Renders.ok(request))
                                .onFailure(err -> fail(request, "saveFamilyWishes", err));
                    }).onFailure(err -> fail(request, "saveFamilyWishes", err));
                }).onFailure(err -> fail(request, "saveFamilyWishes", err)))));
    }

    @Get("/voeux/classe-campagnes")
    @ApiDoc("Campagnes qui visent une classe (structureId, idClasse)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessWishClass.class)
    public void getClassCampaigns(final HttpServerRequest request) {
        wishes.classCampaigns(WorkflowActionUtils.getParamStructure(request), request.params().get("idClasse"))
                .onSuccess(list -> Renders.renderJson(request, list))
                .onFailure(err -> fail(request, "getClassCampaigns", err));
    }

    @Get("/voeux/classe/:id")
    @ApiDoc("Vœux des élèves d'une classe pour une campagne (structureId, idClasse)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessWishClass.class)
    public void getClassWishes(final HttpServerRequest request) {
        withId(request, id -> withClass(request, id, "getClassWishes", students -> {
            JsonArray ids = studentIds(students);
            wishes.wishes(id, ids).compose(list -> wishes.lastChanges(id, ids).map(changes -> {
                JsonArray view = new JsonArray();
                for (Object eleve : ids) {
                    JsonObject row = new JsonObject().put("id", eleve).put("name", name(students, (String) eleve));
                    row.put("voeux", filter(list, (String) eleve));
                    JsonArray change = filter(changes, (String) eleve);
                    row.put("derniere_saisie", change.isEmpty() ? null : change.getJsonObject(0));
                    view.add(row);
                }
                return view;
            })).onSuccess(view -> Renders.renderJson(request, view)).onFailure(err -> fail(request, "getClassWishes", err));
        }));
    }

    @Put("/voeux/classe/:id/reponse")
    @ApiDoc("Répond à un vœu (structureId, idClasse ; corps : idEleve, id_option, reponse, commentaire)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessWishClass.class)
    public void replyToWish(final HttpServerRequest request) {
        withId(request, id -> RequestUtils.bodyToJson(request, body -> {
            Object eleve = body.getValue("idEleve");
            Object option = body.getValue("id_option");
            if (!(eleve instanceof String) || !(option instanceof Integer || option instanceof Long)
                    || !WishRules.isReply(body.getValue("reponse")) || !WishRules.isComment(body.getValue("commentaire"))) {
                badRequest(request);
                return;
            }
            withClass(request, id, "replyToWish", students -> {
                if (!studentIds(students).contains(eleve)) {
                    notFound(request);
                    return;
                }
                wishes.reply(id, (String) eleve, ((Number) option).longValue(), body.getString("reponse"), body.getString("commentaire"))
                        .onSuccess(done -> {
                            if (done) Renders.ok(request);
                            else notFound(request);
                        }).onFailure(err -> fail(request, "replyToWish", err));
            });
        }));
    }

    @Post("/voeux/classe/:id/publier")
    @ApiDoc("Publie aux familles les réponses d'une classe (structureId, idClasse) et les prévient")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessWishClass.class)
    public void publishReplies(final HttpServerRequest request) {
        withId(request, id -> UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(user ->
                withClass(request, id, "publishReplies", students -> wishes.publish(id, studentIds(students))
                        .onSuccess(published -> {
                            Set<String> concerned = new HashSet<>();
                            published.forEach(o -> concerned.add(((JsonObject) o).getString("id_eleve")));
                            notify("competences.wishes-replies", user, recipients(students, concerned), String.valueOf(id), null);
                            Renders.renderJson(request, new JsonObject().put("publies", concerned.size()));
                        }).onFailure(err -> fail(request, "publishReplies", err)))));
    }

    @Post("/voeux/campagnes/:id/prevenir")
    @ApiDoc("Prévient les élèves et leurs responsables que la campagne est ouverte (structureId) ; 409 si elle ne l'est pas")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void notifyCampaign(final HttpServerRequest request) {
        String structure = WorkflowActionUtils.getParamStructure(request);
        withId(request, id -> UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(user ->
                new fr.openent.competences.service.impl.DefaultOrientationCampaignService().listCampaigns(structure).onSuccess(list -> {
                    JsonObject campaign = list.stream().map(o -> (JsonObject) o)
                            .filter(c -> c.getLong("id") == id.longValue()).findFirst().orElse(null);
                    if (campaign == null) {
                        notFound(request);
                        return;
                    }
                    if (!WishRules.isOpen(campaign.getString("date_ouverture"), campaign.getString("date_fermeture"), WishRules.today())) {
                        request.response().setStatusCode(409).end();
                        return;
                    }
                    directory.students(structure, campaign.getJsonArray("id_classes")).onSuccess(students -> {
                        List<String> recipients = recipients(students, new HashSet<>(studentIds(students).getList()));
                        String date = campaign.getString("date_fermeture");
                        notify("competences.wishes-open", user, recipients, String.valueOf(id), new JsonObject()
                                .put("campaign", campaign.getString("libelle"))
                                .put("end", date.substring(8) + "/" + date.substring(5, 7) + "/" + date.substring(0, 4)));
                        Renders.renderJson(request, new JsonObject().put("destinataires", recipients.size()));
                    }).onFailure(err -> fail(request, "notifyCampaign", err));
                }).onFailure(err -> fail(request, "notifyCampaign", err))));
    }

    private void notify(String type, UserInfos sender, List<String> recipients, String resource, JsonObject params) {
        if (recipients.isEmpty()) return;
        JsonObject values = (params == null ? new JsonObject() : params)
                .put("resourceUri", FAMILY_URI)
                .put("disableMailNotification", true)
                .put("disableAntiFlood", true);
        timeline.notifyTimeline(null, type, sender, recipients, resource, values);
    }

    /** La campagne appartient à l'établissement et vise la classe, sinon 404 ; puis les élèves de cette classe. */
    private void withClass(HttpServerRequest request, long id, String name, Consumer<JsonArray> then) {
        String structure = WorkflowActionUtils.getParamStructure(request);
        String idClasse = request.params().get("idClasse");
        wishes.campaign(structure, id, idClasse).onSuccess(campaign -> {
            if (campaign == null) {
                notFound(request);
                return;
            }
            directory.students(structure, new JsonArray().add(idClasse))
                    .onSuccess(then::accept)
                    .onFailure(err -> fail(request, name, err));
        }).onFailure(err -> fail(request, name, err));
    }

    static JsonArray studentIds(JsonArray students) {
        Set<String> ids = new LinkedHashSet<>();
        students.forEach(o -> ids.add(((JsonObject) o).getString("id")));
        return new JsonArray(new ArrayList<>(ids));
    }

    /** Les élèves concernés et leurs responsables, sans doublon. */
    static List<String> recipients(JsonArray students, Set<String> concerned) {
        Set<String> ids = new LinkedHashSet<>();
        students.forEach(o -> {
            JsonObject row = (JsonObject) o;
            if (!concerned.contains(row.getString("id"))) return;
            ids.add(row.getString("id"));
            if (row.getString("relativeId") != null) ids.add(row.getString("relativeId"));
        });
        return new ArrayList<>(ids);
    }

    private static String name(JsonArray students, String id) {
        return students.stream().map(o -> (JsonObject) o).filter(s -> id.equals(s.getString("id")))
                .map(s -> s.getString("name")).findFirst().orElse("");
    }

    private static JsonArray filter(JsonArray rows, String idEleve) {
        JsonArray kept = new JsonArray();
        rows.forEach(o -> {
            if (idEleve.equals(((JsonObject) o).getString("id_eleve"))) kept.add(o);
        });
        return kept;
    }

    private void withId(HttpServerRequest request, Consumer<Long> then) {
        try {
            then.accept(Long.parseLong(request.params().get("id")));
        } catch (NumberFormatException e) {
            badRequest(request, "id");
        }
    }

    private void fail(HttpServerRequest request, String name, Throwable err) {
        log.error("[" + name + "] " + err.getMessage());
        renderError(request);
    }
}
