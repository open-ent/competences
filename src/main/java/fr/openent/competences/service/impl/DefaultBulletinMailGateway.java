package fr.openent.competences.service.impl;

import fr.openent.competences.Competences;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.eventbus.DeliveryOptions;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;
import org.entcore.common.storage.Storage;

import java.util.Base64;
import java.util.List;

/** Branchement réel : archives des bulletins (base), stockage de fichiers, module de publipostage. */
public class DefaultBulletinMailGateway implements DefaultBulletinMailService.Gateway {
    /** Adresse du module de publipostage (massmailing). */
    static final String MASSMAILING_ADDRESS = "fr.openent.massmailing";
    /** Une classe entière, un message par responsable : l'envoi peut durer plusieurs minutes. */
    private static final long SEND_TIMEOUT_MS = 5 * 60 * 1000L;

    private final EventBus eb;
    private final Storage storage;

    public DefaultBulletinMailGateway(EventBus eb, Storage storage) {
        this.eb = eb;
        this.storage = storage;
    }

    @Override
    public Future<JsonArray> archives(String structure, String classe, Long period, List<String> studentIds) {
        Promise<JsonArray> promise = Promise.promise();
        JsonArray values = new JsonArray().add(structure).add(classe).add(period).add(structure);
        studentIds.forEach(values::add);
        Sql.getInstance().prepared(archivesQuery(studentIds.size()), values, SqlResult.validResultHandler(event -> {
            if (event.isLeft()) promise.fail(event.left().getValue());
            else promise.complete(event.right().getValue());
        }));
        return promise.future();
    }

    /**
     * Une ligne par élève et par destinataire (bulletin commun, ou un par responsable quand les parents ont deux
     * adresses) : la plus récente. Seule l'année en cours compte : un redoublant garde dans sa classe les bulletins de
     * l'an dernier pour la même période.
     */
    static String archivesQuery(int studentCount) {
        return "SELECT DISTINCT ON (id_eleve, COALESCE(id_parent, 'NULL')) id_eleve, id_file, file_name, " +
                "NULLIF(id_parent, 'NULL') AS id_parent FROM " + Competences.COMPETENCES_SCHEMA +
                ".archive_bulletins WHERE id_etablissement = ? AND id_classe = ? AND id_periode = ? AND id_annee = " +
                "(SELECT to_char(MAX(start_date), 'YYYY') FROM viesco.setting_period WHERE id_structure = ? AND code = 'YEAR') " +
                "AND id_eleve IN " + Sql.listPrepared(java.util.Collections.nCopies(studentCount, "?")) +
                " ORDER BY id_eleve, COALESCE(id_parent, 'NULL'), modified DESC;";
    }

    @Override
    public Future<String> readBase64(String fileId) {
        Promise<String> promise = Promise.promise();
        storage.readFile(fileId, buffer -> {
            if (buffer == null) promise.fail("fichier introuvable : " + fileId);
            else promise.complete(Base64.getEncoder().encodeToString(buffer.getBytes()));
        });
        return promise.future();
    }

    @Override
    public Future<JsonObject> massmail(JsonObject message) {
        Promise<JsonObject> promise = Promise.promise();
        eb.request(MASSMAILING_ADDRESS, message, new DeliveryOptions().setSendTimeout(SEND_TIMEOUT_MS), reply -> {
            if (reply.failed()) {
                promise.fail(reply.cause());
                return;
            }
            JsonObject body = (JsonObject) reply.result().body();
            if ("ok".equals(body.getString("status"))) promise.complete(body.getJsonObject("result", new JsonObject()));
            else promise.fail(body.getString("message", "envoi refusé"));
        });
        return promise.future();
    }
}
