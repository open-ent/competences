package fr.openent.competences.controllers;

import fr.openent.competences.Utils;
import fr.openent.competences.constants.Field;
import fr.openent.competences.helper.CorrigeHelper;
import fr.openent.competences.security.AccessCorrigeEleveFilter;
import fr.openent.competences.security.AccessCorrigeDevoirFilter;
import fr.openent.competences.service.CorrigeService;
import fr.openent.competences.service.impl.DefaultCorrigeService;
import fr.wseduc.rs.ApiDoc;
import fr.wseduc.rs.Delete;
import fr.wseduc.rs.Get;
import fr.wseduc.rs.Post;
import fr.wseduc.rs.Put;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.Future;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.controller.ControllerHelper;
import org.entcore.common.http.filter.ResourceFilter;
import org.entcore.common.storage.Storage;
import org.entcore.common.user.UserUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Corrigé d'un devoir. L'enseignant du devoir dépose, publie, dépublie et supprime ; l'élève de la classe et ses
 * responsables n'ouvrent le fichier qu'une fois le corrigé publié. Le fichier est dans le stockage du module (antivirus du socle).
 */
public class CorrigeController extends ControllerHelper {
    private final Storage storage;
    private final CorrigeService corrigeService;

    public CorrigeController(EventBus eb, Storage storage) {
        this.eb = eb;
        this.storage = storage;
        this.corrigeService = new DefaultCorrigeService();
    }

    private static Long idDevoir(HttpServerRequest request) {
        try {
            return Long.parseLong(request.params().get(Field.IDDEVOIR));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---------- Enseignant ----------

    @Get("/devoir/:idDevoir/corrige")
    @ApiDoc("Corrigé du devoir (enseignant) : nom, taille, publié ou non")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeDevoirFilter.class)
    public void get(final HttpServerRequest request) {
        Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        corrigeService.get(id)
                .onSuccess(row -> renderJson(request, CorrigeHelper.forTeacher(row)))
                .onFailure(err -> fail(request, "get", err));
    }

    @Post("/devoir/:idDevoir/corrige")
    @ApiDoc("Dépose le corrigé du devoir (max 10 Mo) ; remplace le précédent, qui repasse non publié")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeDevoirFilter.class)
    public void upload(final HttpServerRequest request) {
        final Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        UserUtils.getUserInfos(eb, request, user -> storage.writeUploadFile(request, CorrigeHelper.MAX_SIZE, upload -> {
            if (!"ok".equals(upload.getString("status"))) {
                log.error("[Competences@CorrigeController::upload] Failed to save file: " + upload.getString("message"));
                badRequest(request, "Le fichier n'a pas pu être enregistré (taille maximale "
                        + (CorrigeHelper.MAX_SIZE / (1024 * 1024)) + " Mo).");
                return;
            }
            final String fileId = upload.getString("_id");
            JsonObject metadata = upload.getJsonObject("metadata", new JsonObject());
            final String name = metadata.getString("filename", metadata.getString("name", "corrige"));
            final String contentType = metadata.getString("content-type");
            // Taille RÉELLE lue dans le stockage, jamais celle annoncée par le client.
            storage.fileStats(fileId, stats -> {
                String sizeError = stats.failed() ? "Le fichier n'a pas pu être contrôlé."
                        : CorrigeHelper.sizeError(stats.result().getSizeInBytes(), name);
                if (sizeError != null) {
                    storage.removeFile(fileId, removed -> { });
                    badRequest(request, sizeError);
                    return;
                }
                final long size = stats.result().getSizeInBytes();
                // L'ancien fichier n'est retiré qu'une fois le nouveau enregistré en base.
                corrigeService.get(id)
                        .compose(previous -> corrigeService.save(id, fileId, name, contentType, size, user.getUserId())
                                .onSuccess(saved -> {
                                    if (previous != null) storage.removeFile(previous.getString("id_fichier"), removed -> { });
                                }))
                        .onSuccess(saved -> renderJson(request, new JsonObject().put("exists", true).put("name", name)
                                .put("content_type", contentType).put("size", size).put("published", false)))
                        .onFailure(err -> {
                            storage.removeFile(fileId, removed -> { });
                            fail(request, "upload", err);
                        });
            });
        }));
    }

    @Put("/devoir/:idDevoir/corrige/publication")
    @ApiDoc("Publie ou dépublie le corrigé : corps { published: true|false }")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeDevoirFilter.class)
    public void publish(final HttpServerRequest request) {
        final Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        RequestUtils.bodyToJson(request, body -> {
            if (!(body.getValue("published") instanceof Boolean)) { badRequest(request, "published (true ou false) est attendu."); return; }
            corrigeService.setPublished(id, body.getBoolean("published"))
                    .onSuccess(done -> noContent(request))
                    .onFailure(err -> badRequest(request, err.getMessage()));
        });
    }

    @Delete("/devoir/:idDevoir/corrige")
    @ApiDoc("Supprime le corrigé du devoir et son fichier")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeDevoirFilter.class)
    public void remove(final HttpServerRequest request) {
        final Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        corrigeService.get(id)
                .compose(row -> corrigeService.delete(id).onSuccess(done -> {
                    if (row != null) storage.removeFile(row.getString("id_fichier"), removed -> { });
                }))
                .onSuccess(done -> noContent(request))
                .onFailure(err -> fail(request, "remove", err));
    }

    @Get("/devoir/:idDevoir/corrige/fichier")
    @ApiDoc("Ouvre le fichier du corrigé (enseignant, publié ou non)")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeDevoirFilter.class)
    public void file(final HttpServerRequest request) {
        Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        corrigeService.get(id)
                .onSuccess(row -> send(request, row))
                .onFailure(err -> fail(request, "file", err));
    }

    // ---------- Élève et responsables ----------

    @Get("/devoir/:idDevoir/corrige/eleve/:idEleve")
    @ApiDoc("Corrigé publié du devoir pour un élève de la classe (élève ou responsable) ; 404 sinon")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeEleveFilter.class)
    public void getForStudent(final HttpServerRequest request) {
        Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        readable(id, request.params().get(Field.IDELEVE))
                .onSuccess(row -> {
                    if (row == null) notFound(request);
                    else renderJson(request, CorrigeHelper.forFamily(row));
                })
                .onFailure(err -> fail(request, "getForStudent", err));
    }

    @Get("/devoir/:idDevoir/corrige/eleve/:idEleve/fichier")
    @ApiDoc("Ouvre le fichier du corrigé publié (élève de la classe ou responsable) ; 404 sinon")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessCorrigeEleveFilter.class)
    public void fileForStudent(final HttpServerRequest request) {
        Long id = idDevoir(request);
        if (id == null) { badRequest(request); return; }
        readable(id, request.params().get(Field.IDELEVE))
                .onSuccess(row -> send(request, row))
                .onFailure(err -> fail(request, "fileForStudent", err));
    }

    /** Ligne du corrigé si publié ET si l'élève est dans une classe ou un groupe du devoir, sinon null. */
    private Future<JsonObject> readable(long id, String studentId) {
        return corrigeService.get(id).compose(row -> {
            if (row == null || !Boolean.TRUE.equals(row.getBoolean("publie"))) return Future.succeededFuture((JsonObject) null);
            return corrigeService.devoirScope(id).compose(scope -> {
                if (scope == null) return Future.succeededFuture((JsonObject) null);
                return Utils.getGroupsEleve(eb, studentId, scope.getString("id_etablissement")).map(studentGroups -> {
                    List<String> devoirGroups = new ArrayList<>();
                    for (Object g : scope.getJsonArray("groups")) devoirGroups.add((String) g);
                    List<String> groups = new ArrayList<>();
                    for (Object g : studentGroups) if (g instanceof String) groups.add((String) g);
                    return CorrigeHelper.canOpen(true, devoirGroups, groups) ? row : null;
                });
            });
        });
    }

    private void send(HttpServerRequest request, JsonObject row) {
        if (row == null) { notFound(request); return; }
        String name = row.getString("nom", "corrige");
        JsonObject metadata = new JsonObject()
                .put("content-type", row.getString("type_contenu"))
                .put("filename", name)
                .put("size", row.getLong("taille"));
        storage.sendFile(row.getString("id_fichier"), name, request, false, metadata);
    }

    private void fail(HttpServerRequest request, String method, Throwable err) {
        log.error("[Competences@CorrigeController::" + method + "] " + err.getMessage());
        renderError(request);
    }
}
