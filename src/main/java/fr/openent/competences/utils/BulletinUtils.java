package fr.openent.competences.utils;

import fr.openent.competences.Competences;
import fr.openent.competences.helpers.FormateFutureEvent;
import fr.wseduc.webutils.Either;
import fr.wseduc.webutils.http.Renders;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Promise;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;
import org.entcore.common.storage.Storage;

import static fr.openent.competences.Competences.*;

public class BulletinUtils {

    public static final String STORAGE_BULLETIN_TABLE = "archive_bulletins";
    private static final Logger log = LoggerFactory.getLogger(BulletinUtils.class);

    public static void saveIdBulletin(Storage storage,String idEleve, String idClasse, String externalIdClasse,
                                       String idEtablissement, Long idPeriode, String idFile, String name,
                                       String idParent, String idYear, Handler<Either<String, JsonObject>> handler){
        JsonArray values = new JsonArray().add(idClasse).add(idEleve).add(idEtablissement).add(externalIdClasse)
                .add(idPeriode).add(idFile).add(name).add(idParent != null ? idParent : "NULL").add(idYear).add(idFile)
                .add(idClasse).add(idEleve).add(idEtablissement).add(externalIdClasse).add(idPeriode)
                .add(idParent != null ? idParent : "NULL").add(idYear);

        String query = "INSERT INTO " + COMPETENCES_SCHEMA + "." + STORAGE_BULLETIN_TABLE +
                " (id_classe, id_eleve, id_etablissement, external_id_classe, id_periode, id_file, file_name, id_parent, id_annee, modified)" +
                " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, Now())" +
                " ON CONFLICT (id_classe, id_eleve, id_etablissement, external_id_classe, id_periode, id_parent, id_annee)" +
                " DO UPDATE SET id_file = ? , modified = Now() "+
                " RETURNING ( SELECT id_file from " + COMPETENCES_SCHEMA + ". " + STORAGE_BULLETIN_TABLE +
                " WHERE id_classe = ?  AND id_eleve = ?  AND id_etablissement = ?  AND external_id_classe = ?" +
                " AND id_periode = ?  AND id_parent = ?  AND id_annee = ?);";
        Sql.getInstance().prepared(query, values, Competences.DELIVERY_OPTIONS, SqlResult.validResultHandler(new Handler<Either<String, JsonArray>>() {
            @Override
            public void handle(Either<String, JsonArray> event) {
                if(event.isRight()){
                    String idToDelete = event.right().getValue().getJsonObject(0).getString("id_file");
                    if(idToDelete != null ){
                        storage.removeFile(idToDelete, new Handler<JsonObject>() {
                            @Override
                            public void handle(JsonObject event) {
                                handler.handle(new Either.Right<>(new JsonObject().put("idFile",idFile)));
                            }
                        });
                    }else{
                        handler.handle(new Either.Right<>(new JsonObject().put("idFile",idFile)));

                    }
                }else{
                    handler.handle(new Either.Left<>("error when putting data in sql bulletin_archive"));

                }
            }
        }));
    }

    public static Handler<Either<String, JsonObject>> saveBulletinHandler(String idFile, final String idEleve, final String idClasse,
                                                                          final String externalIdClasse,
                                                                          final String idEtablissement, final Long idPeriode,
                                                                          Handler<Either<String, JsonObject>> handler){
        String noFileStored = "No file stored: (eleve : " + idEleve + ", classe : " + idClasse + ", periode  : "
                + idPeriode + ", externalIdClasse : "+ externalIdClasse + ", idEtablissement : " + idEtablissement + ")";
        return saveEvent -> {
            if (saveEvent.isRight()) {
                log.debug("bulletin stored: (eleve : " + idEleve + ", classe : " + idClasse + ", " +
                        "periode : " + idPeriode + ") ");
            }
            else{
                log.error(noFileStored);
            }
            handler.handle(new Either.Right<>(new JsonObject().put("idFile",idFile)));
        };
    }

    private static void getIdFile(String idEleve, String idClasse, Long idPeriode, String idEtablissement,
                                  String idYear, Handler<Either<String, JsonArray>> handler){
        String query = "SELECT id_file, id_parent FROM " + COMPETENCES_SCHEMA + "." + STORAGE_BULLETIN_TABLE +
                " WHERE id_eleve = ? AND id_classe = ? AND id_periode = ? AND id_etablissement = ? AND id_annee = ?" +
                " ORDER by modified DESC;";
        JsonArray values = new JsonArray().add(idEleve).add(idClasse).add(idPeriode).add(idEtablissement).add(idYear);
        Sql.getInstance().prepared(query, values, Competences.DELIVERY_OPTIONS,
                SqlResult.validResultHandler(handler));
    }

    /**
     * Bulletin à servir parmi ceux de la période (du plus récent au plus ancien) : celui adressé à ce responsable, sinon
     * le bulletin commun. Exemple : archives [p2, commun] -> « p2 » pour p2, « commun » pour p1.
     *
     * @param familyOnly vrai pour un responsable : le bulletin adressé à l'autre responsable (il porte son adresse) n'est
     *                   jamais servi. Faux pour l'élève et les personnels, qui reçoivent alors le plus récent.
     */
    static JsonObject pick(JsonArray rows, String idParent, boolean familyOnly) {
        JsonObject common = null;
        for (int i = 0; i < rows.size(); i++) {
            JsonObject row = rows.getJsonObject(i);
            String recipient = row.getString("id_parent");
            boolean isCommon = recipient == null || "NULL".equals(recipient);
            if (!isCommon && recipient.equals(idParent)) return row;
            if (isCommon && common == null) common = row;
        }
        if (common != null && (familyOnly || idParent != null)) return common;
        return familyOnly || rows.isEmpty() ? null : rows.getJsonObject(0);
    }

    private static void getBulletin(final String idEleve, final String idClasse, final Long idPeriode,
                                    String idEtablissement, String idParent, boolean familyOnly, String idYear, Storage storage,
                                    Handler<Either<String, Buffer>> bufferEither){
        Promise<JsonArray> idFilePromise = Promise.promise();
        getIdFile(idEleve, idClasse, idPeriode, idEtablissement, idYear, event -> {
            FormateFutureEvent.formate(idFilePromise, event);
            JsonArray result = idFilePromise.future().result();
            if(idFilePromise.future().failed() || result == null || result.size() == 0){
                String error = (result == null) ? idFilePromise.future().cause().getMessage() : "no result";

                if(result != null && result.size() == 0)
                    log.error("error get bulletin storage : " + error);
                bufferEither.handle(new Either.Left<>(error));
                return;
            }
            JsonObject value = pick(result, idParent, familyOnly);
            if (value == null) {
                // Exemple : parents à deux adresses, seul l'autre responsable a un bulletin -> rien, plutôt que le sien.
                log.info("[BulletinUtils@getBulletin] aucun bulletin commun ou adressé à ce responsable");
                bufferEither.handle(new Either.Left<>("no result for this relative"));
                return;
            }
            storage.readFile(value.getString("id_file"), fileBuffer -> {
                bufferEither.handle(new Either.Right<>(fileBuffer));
            });
        });
    }

    public static void getBulletin(final String idEleve, final String idClasse, final Long idPeriode,
                                   String idEtablissement, String idParent, boolean familyOnly, String idYear,
                                   Storage storage, final HttpServerRequest request) {
        getBulletin(idEleve, idClasse, idPeriode, idEtablissement, idParent, familyOnly, idYear, storage, bufferEither -> {
            if (bufferEither.isLeft()) {
                Renders.noContent(request);
            } else {
                Buffer file = bufferEither.right().getValue();
                if (file == null) {
                    Renders.noContent(request);
                    return;
                }
                request.response().putHeader("Content-Type", "application/pdf");
                request.response().putHeader("Content-Disposition", PdfDisposition.of(request, "bulletin.pdf"));
                request.response().end(file);
            }
        });
    }

    public static String getIdParentForStudent(JsonObject eleve) {
        return (eleve.containsKey("externalIdRelative")) ? eleve.getString("externalIdRelative") : null ;
    }
}
