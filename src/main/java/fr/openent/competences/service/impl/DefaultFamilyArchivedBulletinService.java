package fr.openent.competences.service.impl;

import fr.openent.competences.Competences;
import fr.openent.competences.service.FamilyArchivedBulletinService;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;

import java.util.HashSet;
import java.util.Set;

public class DefaultFamilyArchivedBulletinService implements FamilyArchivedBulletinService {

    /** Un bulletin commun aux deux responsables est archivé avec le texte « NULL » (cf. BulletinUtils.saveIdBulletin). */
    static final String NO_PARENT = "NULL";

    @Override
    public Future<JsonArray> list(String idEleve, String idExternalUser, boolean isStudent) {
        return visibleRows(idEleve, idExternalUser, isStudent).map(rows -> {
            JsonArray bulletins = new JsonArray();
            for (int i = 0; i < rows.size(); i++) bulletins.add(toBulletin(rows.getJsonObject(i)));
            return bulletins;
        });
    }

    @Override
    public Future<JsonObject> get(String idEleve, String idExternalUser, boolean isStudent, String idFile) {
        return visibleRows(idEleve, idExternalUser, isStudent).map(rows -> {
            for (int i = 0; i < rows.size(); i++) {
                JsonObject row = rows.getJsonObject(i);
                if (row.getString("id_file").equals(idFile)) {
                    return new JsonObject().put("id", idFile).put("file_name", safeFileName(row.getString("file_name")));
                }
            }
            return null;
        });
    }

    private Future<JsonArray> visibleRows(String idEleve, String idExternalUser, boolean isStudent) {
        Promise<JsonArray> promise = Promise.promise();
        Sql.getInstance().prepared(query(isStudent), values(idEleve, isStudent ? null : idExternalUser, isStudent), Competences.DELIVERY_OPTIONS,
                SqlResult.validResultHandler(event -> {
                    if (event.isLeft()) promise.fail(event.left().getValue());
                    else promise.complete(onePerPeriod(event.right().getValue()));
                }));
        return promise.future();
    }

    /**
     * L'année en cours est exclue (elle dépend de la publication, cf. /see/bulletins) : l'année archivée doit précéder
     * celle paramétrée dans l'établissement. Exemple : année 2026-2027 en cours -> « 2025 » oui, « 2026 » non.
     * Un responsable ne lit que le bulletin commun ou le sien ; l'élève lit aussi, à défaut de bulletin commun, celui
     * adressé à l'un de ses parents (parents à deux adresses).
     */
    static String query(boolean isStudent) {
        String schema = Competences.COMPETENCES_SCHEMA;
        return "SELECT archive.id_file, archive.file_name, archive.id_annee, archive.id_etablissement, archive.id_classe, " +
                "archive.external_id_classe, archive.id_periode, periode.type, periode.ordre " +
                "FROM " + schema + ".archive_bulletins archive " +
                "INNER JOIN " + schema + ".structure_options options ON options.id_structure = archive.id_etablissement " +
                "AND options.family_archived_bulletins = TRUE " +
                "INNER JOIN viesco.setting_period annee ON annee.id_structure = archive.id_etablissement AND annee.code = 'YEAR' " +
                "LEFT JOIN viesco.rel_type_periode periode ON periode.id = archive.id_periode " +
                "WHERE archive.id_eleve = ? AND archive.id_annee < to_char(annee.start_date, 'YYYY') " +
                (isStudent ? "" : "AND (archive.id_parent IS NULL OR archive.id_parent IN (?, ?)) ") +
                "ORDER BY archive.id_annee DESC, periode.type, periode.ordre, " +
                "(archive.id_parent IS NOT DISTINCT FROM ?) DESC, archive.modified DESC";
    }

    static JsonArray values(String idEleve, String idExternalUser, boolean isStudent) {
        String parent = idExternalUser == null ? NO_PARENT : idExternalUser;
        JsonArray values = new JsonArray().add(idEleve);
        if (!isStudent) values.add(NO_PARENT).add(parent);
        return values.add(parent);
    }

    /**
     * Garde la première ligne de chaque période : le bulletin adressé à ce responsable passe devant le bulletin commun,
     * puis le plus récent.
     */
    static JsonArray onePerPeriod(JsonArray rows) {
        Set<String> seen = new HashSet<>();
        JsonArray kept = new JsonArray();
        for (int i = 0; i < rows.size(); i++) {
            JsonObject row = rows.getJsonObject(i);
            String key = row.getString("id_annee") + '|' + row.getString("id_etablissement") + '|'
                    + row.getString("id_classe") + '|' + row.getValue("id_periode");
            if (seen.add(key)) kept.add(row);
        }
        return kept;
    }

    static JsonObject toBulletin(JsonObject row) {
        return new JsonObject()
                .put("id", row.getString("id_file"))
                .put("id_annee", row.getString("id_annee"))
                .put("id_etablissement", row.getString("id_etablissement"))
                .put("id_periode", row.getValue("id_periode"))
                .put("type", row.getValue("type"))
                .put("ordre", row.getValue("ordre"))
                .put("class_name", className(row.getString("external_id_classe")));
    }

    /** « 0211234A$4EME1 » -> « 4EME1 » ; sans séparateur, le nom est inconnu (chaîne vide). */
    static String className(String externalIdClasse) {
        int separator = externalIdClasse == null ? -1 : externalIdClasse.indexOf('$');
        return separator < 0 ? "" : externalIdClasse.substring(separator + 1);
    }

    /** Nom sans caractère pouvant casser l'en-tête de téléchargement : « 4e"1_Léa.pdf » -> « 4e_1_L_a.pdf ». */
    static String safeFileName(String name) {
        String safe = name == null ? "" : name.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (safe.isEmpty()) safe = "bulletin";
        return safe.toLowerCase().endsWith(".pdf") ? safe : safe + ".pdf";
    }
}
