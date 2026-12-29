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
        /**
         * Derniers bulletins de chaque élève pour la période : {@code id_eleve}, {@code id_file}, {@code file_name}, et
         * {@code id_parent} (identifiant externe) quand le bulletin est adressé à un seul responsable, null s'il est commun.
         */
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
            final Map<String, List<JsonObject>> archivesByStudent = new LinkedHashMap<>();
            for (int i = 0; i < rows.size(); i++) {
                JsonObject row = rows.getJsonObject(i);
                if (row.getString("id_file") == null) continue;
                archivesByStudent.computeIfAbsent(row.getString("id_eleve"), k -> new ArrayList<>()).add(row);
            }
            final JsonArray withoutBulletin = new JsonArray();
            final List<Future<JsonObject>> files = new ArrayList<>();
            for (String studentId : studentIds) {
                List<JsonObject> archives = archivesByStudent.get(studentId);
                if (archives == null) {
                    withoutBulletin.add(studentId);
                    continue;
                }
                for (JsonObject archive : archives) {
                    files.add(gateway.readBase64(archive.getString("id_file")).map(content -> new JsonObject()
                            .put("student_id", studentId)
                            // Le publipostage n'envoie ce bulletin qu'à ce responsable ; null = à tous.
                            .put("relative_external_id", archive.getString("id_parent"))
                            .put("file_name", archive.getString("file_name", "bulletin.pdf"))
                            .put("content", content)));
                }
            }
            return Future.all(files).compose(all -> {
                final JsonArray bulletins = new JsonArray();
                for (Future<JsonObject> file : files) bulletins.add(file.result());
                // Même sans bulletin on interroge le publipostage : lui seul connaît le réglage de l'établissement,
                // et « disabled: false » doit vouloir dire « envoi activé », pas « réglage non consulté ».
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
                // Le publipostage est toujours interrogé ; null seulement si sa réponse ne dit pas l'état du réglage.
                .put("disabled", result.containsKey("disabled") ? result.getBoolean("disabled") : null)
                .put("sent", result.getJsonArray("sent", new JsonArray()))
                .put("withoutContact", result.getJsonArray("withoutContact", new JsonArray()))
                .put("failed", result.getJsonArray("failed", new JsonArray()))
                .put("notAddressed", result.getJsonArray("notAddressed", new JsonArray()))
                .put("withoutBulletin", withoutBulletin);
    }
}
