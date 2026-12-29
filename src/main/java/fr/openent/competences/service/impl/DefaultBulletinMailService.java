package fr.openent.competences.service.impl;

import fr.openent.competences.service.BulletinMailService;
import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DefaultBulletinMailService implements BulletinMailService {

    /** Nombre maximal d'élèves par demande : un envoi porte sur une classe, pas sur l'établissement. */
    public static final int MAX_STUDENTS = 100;

    /** Ce que le service demande au monde extérieur : base, stockage de fichiers, autre module. */
    public interface Gateway {
        /** Dernier bulletin généré de chaque élève pour la période : lignes {@code id_eleve}, {@code id_file}, {@code file_name}. */
        Future<JsonArray> archives(String structure, String classe, Long period, List<String> studentIds);

        /** Contenu du fichier du stockage, en base64. */
        Future<String> readBase64(String fileId);

        /** Demande d'envoi au module de publipostage ; rend son compte rendu. */
        Future<JsonObject> massmail(JsonObject message);
    }

    private final Gateway gateway;

    public DefaultBulletinMailService(Gateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Future<JsonObject> send(JsonObject request) {
        final JsonArray ids = request.getJsonArray("studentIds", new JsonArray());
        if (ids.isEmpty() || ids.size() > MAX_STUDENTS) {
            return Future.failedFuture("studentIds : entre 1 et " + MAX_STUDENTS + " élèves");
        }
        final List<String> studentIds = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) studentIds.add(ids.getString(i));

        return gateway.archives(request.getString("structure"), request.getString("classe"),
                request.getLong("period"), studentIds).compose(rows -> {
            final Map<String, JsonObject> archiveByStudent = new LinkedHashMap<>();
            for (int i = 0; i < rows.size(); i++) archiveByStudent.put(rows.getJsonObject(i).getString("id_eleve"), rows.getJsonObject(i));
            final JsonArray withoutBulletin = new JsonArray();
            final List<Future<JsonObject>> files = new ArrayList<>();
            for (String studentId : studentIds) {
                JsonObject archive = archiveByStudent.get(studentId);
                if (archive == null || archive.getString("id_file") == null) {
                    withoutBulletin.add(studentId);
                    continue;
                }
                files.add(gateway.readBase64(archive.getString("id_file")).map(content -> new JsonObject()
                        .put("student_id", studentId)
                        .put("file_name", archive.getString("file_name", "bulletin.pdf"))
                        .put("content", content)));
            }
            return Future.all(files).compose(all -> {
                final JsonArray bulletins = new JsonArray();
                for (Future<JsonObject> file : files) bulletins.add(file.result());
                if (bulletins.isEmpty()) return Future.succeededFuture(report(new JsonObject(), withoutBulletin));
                return gateway.massmail(message(request, bulletins)).map(result -> report(result, withoutBulletin));
            });
        });
    }

    /** Message au module de publipostage (action {@code send-bulletins}). */
    static JsonObject message(JsonObject request, JsonArray bulletins) {
        return new JsonObject()
                .put("action", "send-bulletins")
                .put("structure", request.getString("structure"))
                .put("author", request.getJsonObject("author", new JsonObject()))
                .put("period", request.getString("periodLabel", ""))
                .put("domain", request.getString("domain", ""))
                .put("locale", request.getString("locale", "fr"))
                .put("baseUrl", request.getString("baseUrl", ""))
                .put("bulletins", bulletins);
    }

    private static JsonObject report(JsonObject result, JsonArray withoutBulletin) {
        return new JsonObject()
                // Absent (null) quand le publipostage n'a pas été sollicité (aucun bulletin) : le réglage n'a pas été consulté.
                // Exemple : « Bilan d'une classe sans bulletin généré » ne dit pas que l'envoi est actif.
                .put("disabled", result.containsKey("disabled") ? result.getBoolean("disabled") : null)
                .put("sent", result.getJsonArray("sent", new JsonArray()))
                .put("withoutContact", result.getJsonArray("withoutContact", new JsonArray()))
                .put("failed", result.getJsonArray("failed", new JsonArray()))
                .put("withoutBulletin", withoutBulletin);
    }
}
