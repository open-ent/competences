package fr.openent.competences.controllers;

import fr.openent.competences.security.AdministratorPersonnelRight;
import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.openent.competences.service.OrientationCampaignService;
import fr.openent.competences.service.impl.DefaultOrientationCampaignService;
import fr.wseduc.rs.ApiDoc;
import fr.wseduc.rs.Delete;
import fr.wseduc.rs.Get;
import fr.wseduc.rs.Post;
import fr.wseduc.rs.Put;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.http.Renders;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.Future;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonObject;
import org.entcore.common.controller.ControllerHelper;
import org.entcore.common.http.filter.ResourceFilter;

import java.util.function.LongConsumer;

/**
 * Vœux d'orientation, côté direction. L'établissement utilisé est exactement celui que le filtre a contrôlé
 * ({@link #structure}) ; toutes les requêtes SQL sont limitées à cet établissement.
 */
public class OrientationWishController extends ControllerHelper {

    private final OrientationCampaignService service = new DefaultOrientationCampaignService();

    @Get("/voeux/options")
    @ApiDoc("Orientations proposées dans l'établissement (structureId)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void getWishOptions(final HttpServerRequest request) {
        service.listOptions(structure(request))
                .onSuccess(options -> Renders.renderJson(request, options))
                .onFailure(err -> fail(request, "getWishOptions", err));
    }

    @Post("/voeux/options")
    @ApiDoc("Ajoute une orientation proposée (structureId ; corps : libelle) ; 409 si elle existe déjà")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void addWishOption(final HttpServerRequest request) {
        RequestUtils.bodyToJson(request, body -> {
            Object libelle = body.getValue("libelle");
            if (!(libelle instanceof String) || !DefaultOrientationCampaignService.isLabel((String) libelle)) {
                badRequest(request, "libelle");
                return;
            }
            answer(request, "addWishOption", service.addOption(structure(request), (String) libelle), 409);
        });
    }

    @Put("/voeux/options/:id")
    @ApiDoc("Propose ou retire une orientation (structureId ; corps : actif)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void setWishOption(final HttpServerRequest request) {
        withId(request, id -> RequestUtils.bodyToJson(request, body -> {
            Object actif = body.getValue("actif");
            if (!(actif instanceof Boolean)) {
                badRequest(request, "actif");
                return;
            }
            answer(request, "setWishOption", service.setOptionActive(structure(request), id, (Boolean) actif), 404);
        }));
    }

    @Get("/voeux/campagnes")
    @ApiDoc("Campagnes de vœux de l'établissement (structureId)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void getWishCampaigns(final HttpServerRequest request) {
        service.listCampaigns(structure(request))
                .onSuccess(campagnes -> Renders.renderJson(request, campagnes))
                .onFailure(err -> fail(request, "getWishCampaigns", err));
    }

    @Post("/voeux/campagnes")
    @ApiDoc("Crée une campagne de vœux (structureId ; corps : libelle, id_classes, date_ouverture, date_fermeture, nb_voeux)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void createWishCampaign(final HttpServerRequest request) {
        withCampaign(request, body -> answer(request, "createWishCampaign",
                service.createCampaign(structure(request), body), 409));
    }

    @Put("/voeux/campagnes/:id")
    @ApiDoc("Modifie une campagne de vœux (mêmes champs que la création)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void updateWishCampaign(final HttpServerRequest request) {
        withId(request, id -> withCampaign(request, body -> answer(request, "updateWishCampaign",
                service.updateCampaign(structure(request), id, body), 404)));
    }

    @Delete("/voeux/campagnes/:id")
    @ApiDoc("Supprime une campagne de vœux (structureId)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void deleteWishCampaign(final HttpServerRequest request) {
        withId(request, id -> answer(request, "deleteWishCampaign", service.deleteCampaign(structure(request), id), 404));
    }

    /**
     * Même lecture que le filtre, qui accepte plusieurs noms de paramètre. Exemple : « ?idStructure=A&structureId=B »
     * est contrôlé sur A, donc doit écrire dans A ; lire « structureId » ici permettrait d'écrire dans B.
     */
    static String structure(HttpServerRequest request) {
        return WorkflowActionUtils.getParamStructure(request);
    }

    private void withId(HttpServerRequest request, LongConsumer then) {
        try {
            then.accept(Long.parseLong(request.params().get("id")));
        } catch (NumberFormatException e) {
            badRequest(request, "id");
        }
    }

    private void withCampaign(HttpServerRequest request, io.vertx.core.Handler<JsonObject> then) {
        RequestUtils.bodyToJson(request, body -> {
            String invalid = DefaultOrientationCampaignService.invalidField(body);
            if (invalid != null) badRequest(request, invalid);
            else then.handle(body);
        });
    }

    private void answer(HttpServerRequest request, String name, Future<Boolean> result, int refusal) {
        result.onSuccess(done -> {
            if (done) Renders.ok(request);
            else request.response().setStatusCode(refusal).end();
        }).onFailure(err -> fail(request, name, err));
    }

    private void fail(HttpServerRequest request, String name, Throwable err) {
        log.error("[" + name + "] " + err.getMessage());
        renderError(request);
    }
}
