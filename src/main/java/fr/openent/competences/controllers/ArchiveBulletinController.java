package fr.openent.competences.controllers;

import fr.openent.competences.security.AccessOwnArchivedBulletins;
import fr.openent.competences.security.HasExportLSURight;
import fr.openent.competences.service.ArchiveService;
import fr.openent.competences.service.FamilyArchivedBulletinService;
import fr.openent.competences.service.UtilsService;
import fr.openent.competences.service.impl.DefaultArchiveBulletinService;
import fr.openent.competences.service.impl.DefaultFamilyArchivedBulletinService;
import fr.openent.competences.service.impl.DefaultUtilsService;
import fr.wseduc.rs.ApiDoc;
import fr.wseduc.rs.Get;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.http.Renders;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.controller.ControllerHelper;
import org.entcore.common.http.filter.ResourceFilter;
import org.entcore.common.http.filter.SuperAdminFilter;
import org.entcore.common.storage.Storage;
import org.entcore.common.user.UserUtils;

import static fr.openent.competences.Competences.ID_ELEVE_KEY;
import static org.entcore.common.http.response.DefaultResponseHandler.arrayResponseHandler;

public class ArchiveBulletinController extends ControllerHelper {
    private UtilsService utilsService;
    private final ArchiveService archiveService;
    private final FamilyArchivedBulletinService familyArchiveService = new DefaultFamilyArchivedBulletinService();
    private final Storage storage;

    public ArchiveBulletinController(EventBus eb, Storage storage) {
        this.storage = storage;
        utilsService = new DefaultUtilsService(eb);
        archiveService = new DefaultArchiveBulletinService();
    }

    @Get("/archive-bulletin")
    @ApiDoc("Retourne les archives de bulletins d'un établissement donné.")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(HasExportLSURight.class)
    public void getArchivesBulletins(final HttpServerRequest request) {
        if (request.params().contains("idEtablissement")) {
            String idEtablissement = request.params().get("idEtablissement");
            archiveService.getArchives(idEtablissement, arrayResponseHandler(request));

        } else {
            Renders.badRequest(request, "Invalid parameters");
        }
    }

    @Get("/family/archive-bulletins")
    @ApiDoc("Bulletins des années précédentes d'un élève (idEleve), pour lui-même ou son responsable. Liste vide si l'établissement n'a pas ouvert la consultation.")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessOwnArchivedBulletins.class)
    public void getFamilyArchivedBulletins(final HttpServerRequest request) {
        UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(user ->
                familyArchiveService.list(request.params().get(ID_ELEVE_KEY), user.getExternalId(), "Student".equals(user.getType()))
                        .onSuccess(bulletins -> Renders.renderJson(request, bulletins))
                        .onFailure(err -> {
                            log.error("[getFamilyArchivedBulletins] " + err.getMessage());
                            renderError(request);
                        }));
    }

    @Get("/family/archive-bulletins/:idFile")
    @ApiDoc("PDF d'un bulletin d'une année précédente (idEleve) ; 404 s'il n'est pas dans la liste visible de l'utilisateur")
    @SecuredAction(value = "", type = ActionType.RESOURCE)
    @ResourceFilter(AccessOwnArchivedBulletins.class)
    public void getFamilyArchivedBulletin(final HttpServerRequest request) {
        UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(user ->
                familyArchiveService.get(request.params().get(ID_ELEVE_KEY), user.getExternalId(), "Student".equals(user.getType()), request.params().get("idFile"))
                        .onSuccess(bulletin -> {
                            if (bulletin == null) {
                                notFound(request);
                                return;
                            }
                            storage.readFile(bulletin.getString("id"), file -> {
                                if (file == null) {
                                    log.error("[getFamilyArchivedBulletin] fichier absent du stockage : " + bulletin.getString("id"));
                                    notFound(request);
                                    return;
                                }
                                request.response().putHeader("Content-Type", "application/pdf")
                                        .putHeader("Content-Disposition", "inline; filename=\"" + bulletin.getString("file_name") + "\"")
                                        .end(file);
                            });
                        })
                        .onFailure(err -> {
                            log.error("[getFamilyArchivedBulletin] " + err.getMessage());
                            renderError(request);
                        }));
    }
}
