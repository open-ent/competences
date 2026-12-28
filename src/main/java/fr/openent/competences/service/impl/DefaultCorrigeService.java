package fr.openent.competences.service.impl;

import fr.openent.competences.helper.CorrigeHelper;
import fr.openent.competences.service.CorrigeService;
import fr.wseduc.webutils.Either;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;

import java.util.List;

public class DefaultCorrigeService implements CorrigeService {
    private static final String TABLE = "notes.devoir_corrige";

    private Future<JsonArray> query(String sql, JsonArray params) {
        Promise<JsonArray> promise = Promise.promise();
        Sql.getInstance().prepared(sql, params, SqlResult.validResultHandler((Either<String, JsonArray> result) -> {
            if (result.isLeft()) promise.fail(result.left().getValue());
            else promise.complete(result.right().getValue());
        }));
        return promise.future();
    }

    @Override
    public Future<JsonObject> get(long idDevoir) {
        return query("SELECT id_fichier, nom, type_contenu, taille, publie, to_char(date_publication, 'YYYY-MM-DD\"T\"HH24:MI:SS') AS date_publication, "
                + "to_char(date_depot, 'YYYY-MM-DD\"T\"HH24:MI:SS') AS date_depot FROM " + TABLE + " WHERE id_devoir = ?",
                new JsonArray().add(idDevoir))
                .map(rows -> rows.isEmpty() ? null : rows.getJsonObject(0));
    }

    @Override
    public Future<Void> save(long idDevoir, String fileId, String name, String contentType, long size, String userId) {
        return query("INSERT INTO " + TABLE + " (id_devoir, id_fichier, nom, type_contenu, taille, publie, date_publication, depose_par, date_depot) "
                + "VALUES (?, ?, ?, ?, ?, false, NULL, ?, now()) "
                + "ON CONFLICT (id_devoir) DO UPDATE SET id_fichier = EXCLUDED.id_fichier, nom = EXCLUDED.nom, "
                + "type_contenu = EXCLUDED.type_contenu, taille = EXCLUDED.taille, publie = false, date_publication = NULL, "
                + "depose_par = EXCLUDED.depose_par, date_depot = now()",
                new JsonArray().add(idDevoir).add(fileId).add(name).add(contentType == null ? "" : contentType).add(size).add(userId))
                .mapEmpty();
    }

    @Override
    public Future<Void> setPublished(long idDevoir, boolean published) {
        return query("UPDATE " + TABLE + " SET publie = ?, date_publication = " + (published ? "now()" : "NULL")
                + " WHERE id_devoir = ? RETURNING id_devoir", new JsonArray().add(published).add(idDevoir))
                .compose(rows -> rows.isEmpty() ? Future.failedFuture("Aucun corrigé n'est déposé pour ce devoir.") : Future.<Void>succeededFuture());
    }

    @Override
    public Future<Void> delete(long idDevoir) {
        return query("DELETE FROM " + TABLE + " WHERE id_devoir = ?", new JsonArray().add(idDevoir)).mapEmpty();
    }

    @Override
    public Future<List<String>> purgeOrphans() {
        return query("DELETE FROM " + TABLE + " WHERE id_devoir NOT IN (SELECT id FROM notes.devoirs) RETURNING id_fichier", new JsonArray())
                .map(rows -> CorrigeHelper.column(rows, "id_fichier"));
    }

    @Override
    public Future<JsonObject> devoirScope(long idDevoir) {
        return query("SELECT d.id_etablissement, r.id_groupe FROM notes.devoirs d "
                + "LEFT JOIN notes.rel_devoirs_groupes r ON r.id_devoir = d.id WHERE d.id = ?", new JsonArray().add(idDevoir))
                .map(rows -> {
                    if (rows.isEmpty()) return null;
                    return new JsonObject()
                            .put("id_etablissement", rows.getJsonObject(0).getString("id_etablissement"))
                            .put("groups", new JsonArray(CorrigeHelper.column(rows, "id_groupe")));
                });
    }
}
