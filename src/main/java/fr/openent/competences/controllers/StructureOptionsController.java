package fr.openent.competences.controllers;

import fr.openent.competences.constants.Field;
import fr.openent.competences.enums.AverageRounding;
import fr.openent.competences.security.AccessIfMyStructure;
import fr.openent.competences.security.AdministratorPersonnelRight;
import fr.openent.competences.security.AdministratorRight;
import fr.openent.competences.security.utils.WorkflowActionUtils;
import fr.openent.competences.service.StructureOptionsService;
import fr.openent.competences.service.impl.DefaultStructureOptions;
import fr.wseduc.rs.ApiDoc;
import fr.wseduc.rs.Get;
import fr.wseduc.rs.Post;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.Either;
import fr.wseduc.webutils.http.Renders;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.CompositeFuture;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Promise;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonObject;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import org.entcore.common.controller.ControllerHelper;
import org.entcore.common.http.filter.ResourceFilter;
import org.entcore.common.user.UserInfos;
import org.entcore.common.user.UserUtils;

import static fr.openent.competences.helpers.FormateFutureEvent.formate;
import static org.entcore.common.http.response.DefaultResponseHandler.defaultResponseHandler;

public class StructureOptionsController extends ControllerHelper {

    protected static final Logger log = LoggerFactory.getLogger(StructureOptionsController.class);

    private final StructureOptionsService structureOptionService;
    private EventBus eb;

    public StructureOptionsController (EventBus eb) {
        this.eb = eb;
        this.structureOptionService = new DefaultStructureOptions(eb);
    }

    @Get("/structure/:structureId/options/isSkillAverage")
    @ApiDoc(" create and update structure_ options isAverableSkills")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessIfMyStructure.class)
    public void getStructureOptionIsAverage (HttpServerRequest request) {
        String structureId = request.getParam(Field.STRUCTUREID);
        structureOptionService.getIsAverageSkills(structureId, defaultResponseHandler(request));
    }

    @Post("/structure/options/isSkillAverage")
    @ApiDoc(" create and update structure_options isSkillAverage")
    @SecuredAction(value = "", type= ActionType.RESOURCE)
    @ResourceFilter(AdministratorRight.class)
    public void createOrUpdateIsAverageSkills (final HttpServerRequest request){
        UserUtils.getUserInfos(eb, request, user -> {
            if( user != null) {
                RequestUtils.bodyToJson(request,pathPrefix + Field.SCHEMA_EVAL_CREATEORUPDATESTRUCTUREOPTIONISAVERAGESKILLS,
                        body -> {

                    if (isStructureOptionBodyInvalid(body)) {
                        badRequest(request, "params request does not valid");
                        return;
                    }
                    structureOptionService.createOrUpdateIsAverageSkills(body,
                            defaultResponseHandler(request));
                });
            } else {
                unauthorized(request, "user is not valid");
            }
        });

    }

    @Get("/structure/:structureId/options/averageRounding")
    @ApiDoc("Mode d'arrondi d'affichage des moyennes de l'établissement : TENTH, HALF ou UNIT")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessIfMyStructure.class)
    public void getAverageRounding(HttpServerRequest request) {
        structureOptionService.getAverageRounding(request.getParam(Field.STRUCTUREID))
                .onSuccess(mode -> Renders.renderJson(request, new JsonObject().put("average_rounding", mode.name())))
                .onFailure(err -> {
                    log.error("[getAverageRounding] " + err.getMessage());
                    badRequest(request, err.getMessage());
                });
    }

    @Post("/structure/options/averageRounding")
    @ApiDoc("Règle le mode d'arrondi d'affichage des moyennes de l'établissement (corps : structureId, average_rounding)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void setAverageRounding(final HttpServerRequest request) {
        UserUtils.getUserInfos(eb, request, user -> RequestUtils.bodyToJson(request, body -> {
            String structureId = body.getString(Field.STRUCTUREID);
            String mode = body.getString("average_rounding");
            if (structureId == null || !AverageRounding.isValid(mode)) {
                badRequest(request, "structureId ou average_rounding invalide");
                return;
            }
            // Le filtre a contrôlé l'établissement de l'URL ; le corps doit désigner le même (ADMC excepté).
            if (user == null || !AdministratorPersonnelRight.isSameStructure(user.isADMC(), user.getStructures(),
                    WorkflowActionUtils.getParamStructure(request), structureId)) {
                unauthorized(request, "établissement différent de celui de l'utilisateur");
                return;
            }
            structureOptionService.setAverageRounding(structureId, AverageRounding.fromString(mode),
                    defaultResponseHandler(request));
        }));
    }

    @Get("/structure/:structureId/options/familyArchivedBulletins")
    @ApiDoc("Consultation par les familles des bulletins des années précédentes : ouverte ou non")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessIfMyStructure.class)
    public void getFamilyArchivedBulletins(HttpServerRequest request) {
        structureOptionService.isFamilyArchivedBulletins(request.getParam(Field.STRUCTUREID))
                .onSuccess(enabled -> Renders.renderJson(request, new JsonObject().put("family_archived_bulletins", enabled)))
                .onFailure(err -> {
                    log.error("[getFamilyArchivedBulletins] " + err.getMessage());
                    renderError(request);
                });
    }

    @Post("/structure/options/familyArchivedBulletins")
    @ApiDoc("Ouvre ou ferme aux familles les bulletins des années précédentes (corps : structureId, family_archived_bulletins)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorPersonnelRight.class)
    public void setFamilyArchivedBulletins(final HttpServerRequest request) {
        UserUtils.getUserInfos(eb, request, user -> RequestUtils.bodyToJson(request, body -> {
            Object structureId = body.getValue(Field.STRUCTUREID);
            Object enabled = body.getValue("family_archived_bulletins");
            if (!(structureId instanceof String) || !(enabled instanceof Boolean)) {
                badRequest(request, "structureId ou family_archived_bulletins invalide");
                return;
            }
            // Même contrôle que l'arrondi : le corps doit désigner l'établissement contrôlé par le filtre.
            if (user == null || !AdministratorPersonnelRight.isSameStructure(user.isADMC(), user.getStructures(),
                    WorkflowActionUtils.getParamStructure(request), (String) structureId)) {
                unauthorized(request, "établissement différent de celui de l'utilisateur");
                return;
            }
            structureOptionService.setFamilyArchivedBulletins((String) structureId, (Boolean) enabled,
                    defaultResponseHandler(request));
        }));
    }

    /**
     * Active ou désactive la récupération des absences/retards de presences sur compétences pour une structure donnée
     * @param request
     * @queryParam {structureId} mandatory
     */
    @Post("/sync/presences")
    @ApiDoc("Active la récupération des absences/retards de presences sur compétences pour une structure donnée")
    @SecuredAction(value="", type = ActionType.RESOURCE)
    @ResourceFilter(AdministratorRight.class)
    public void activateStructureRecuperationAbsencesRetardsFromPresences(final HttpServerRequest request){
        UserUtils.getUserInfos(eb, request, user ->
            RequestUtils.bodyToJson(request, body -> {
                if(user != null && body.containsKey(Field.STRUCTUREID) && body.containsKey(Field.STATE)){
                    structureOptionService.activeDeactiveSyncStatePresences(body.getString(Field.STRUCTUREID),
                            body.getBoolean(Field.STATE), defaultResponseHandler(request));
                }else{
                    badRequest(request);
                }
            })
        );
    }


    /**
     * Retourne l'activation de la structure du module présences ainsi que l'activation de la récupération des retards/absences du module présence
     * @param request
     */
    @Get("/init/sync/presences")
    @ApiDoc("Retourne la liste des identifiants des structures de l'utilisateur la récupération des absences/retards du module presences est activée")
    @SecuredAction(value="", type = ActionType.RESOURCE)
    @ResourceFilter(AccessIfMyStructure.class)
    public void initRecuperationAbsencesRetardsFromPresences(final HttpServerRequest request){
        UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
            @Override
            public void handle(final UserInfos user) {
                if(user != null && request.params().contains(Field.STRUCTUREID)){
                    final String structureId = request.params().get(Field.STRUCTUREID);
                    // Récupération de l'état d'activation du module présences de l'établissement
                    Promise<JsonObject> activationPromise = Promise.promise();
                    structureOptionService.getActiveStatePresences(structureId,event -> formate(activationPromise,event));

                    // Récupération de l'état de la récupération des données du modules présences
                    Promise<JsonObject> syncPromise = Promise.promise();
                    structureOptionService.getSyncStatePresences(structureId,event -> formate(syncPromise,event));

                    Future.all(syncPromise.future(), activationPromise.future()).onComplete(
                            event -> {
                                if(event.failed()){
                                    String error = event.cause().getMessage();
                                    log.error("[initRecuperationAbsencesRetardsFromPresences] : " + error);
                                    badRequest(request, "[initRecuperationAbsencesRetardsFromPresences] : " + error);
                                } else{
                                    JsonObject activationState = activationPromise.future().result();
                                    JsonObject syncState = syncPromise.future().result();
                                    JsonObject result = activationState.mergeIn(syncState);
                                    Renders.renderJson(request, result);
                                }
                            });
                } else {
                    badRequest(request);
                }
            }
        });
    }

    private boolean isStructureOptionBodyInvalid (JsonObject body) {
        return !body.containsKey(Field.STRUCTUREID) && !body.containsKey(Field.ISSKILLAVERAGE);
    }



}
