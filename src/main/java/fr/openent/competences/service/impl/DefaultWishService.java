package fr.openent.competences.service.impl;

import fr.openent.competences.Competences;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;
import org.entcore.common.sql.SqlStatementsBuilder;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Vœux des élèves. Les appels supposent l'élève et la campagne déjà contrôlés par l'appelant. */
public class DefaultWishService {

    private static String table(String name) {
        return Competences.COMPETENCES_SCHEMA + "." + name;
    }

    private static final String CAMPAIGN_COLUMNS = "c.id, c.id_structure, c.id_annee, c.libelle, c.nb_voeux, " +
            "to_char(c.date_ouverture, 'YYYY-MM-DD') AS date_ouverture, to_char(c.date_fermeture, 'YYYY-MM-DD') AS date_fermeture";

    /**
     * Campagnes de l'année scolaire en cours qui visent l'une des classes, dans son établissement.
     *
     * @param classes [{ classId, structureId }]
     */
    public Future<JsonArray> campaignsFor(JsonArray classes) {
        if (classes.isEmpty()) return Future.succeededFuture(new JsonArray());
        JsonArray params = new JsonArray();
        classes.forEach(o -> params.add(((JsonObject) o).getString("structureId")).add(((JsonObject) o).getString("classId")));
        String couples = String.join(", ", Collections.nCopies(classes.size(), "(?, ?)"));
        return rows("SELECT DISTINCT " + CAMPAIGN_COLUMNS + " FROM " + table("voeux_campagne") + " c " +
                "INNER JOIN " + table("voeux_campagne_classe") + " k ON k.id_campagne = c.id " +
                "INNER JOIN viesco.setting_period y ON y.id_structure = c.id_structure AND y.code = 'YEAR' " +
                "AND c.id_annee = to_char(y.start_date, 'YYYY') " +
                "WHERE (c.id_structure, k.id_classe) IN (" + couples + ") ORDER BY date_ouverture, c.id", params);
    }

    /** La campagne, si elle appartient à l'établissement et vise la classe ; null sinon. */
    public Future<JsonObject> campaign(String structureId, long idCampagne, String idClasse) {
        return rows("SELECT " + CAMPAIGN_COLUMNS + " FROM " + table("voeux_campagne") + " c " +
                        "INNER JOIN " + table("voeux_campagne_classe") + " k ON k.id_campagne = c.id " +
                        "WHERE c.id_structure = ? AND c.id = ? AND k.id_classe = ?",
                new JsonArray().add(structureId).add(idCampagne).add(idClasse))
                .map(found -> found.isEmpty() ? null : found.getJsonObject(0));
    }

    /** Campagnes de l'établissement qui visent la classe, la plus récente d'abord. */
    public Future<JsonArray> classCampaigns(String structureId, String idClasse) {
        return rows("SELECT " + CAMPAIGN_COLUMNS + " FROM " + table("voeux_campagne") + " c " +
                        "INNER JOIN " + table("voeux_campagne_classe") + " k ON k.id_campagne = c.id " +
                        "WHERE c.id_structure = ? AND k.id_classe = ? ORDER BY c.id_annee DESC, c.date_ouverture DESC, c.id DESC",
                new JsonArray().add(structureId).add(idClasse));
    }

    public Future<JsonArray> options(String structureId) {
        return rows("SELECT id, libelle, actif FROM " + table("voeux_orientation_option") + " WHERE id_structure = ? ORDER BY id",
                new JsonArray().add(structureId));
    }

    public static Set<Long> activeIds(JsonArray options) {
        Set<Long> ids = new HashSet<>();
        options.forEach(o -> {
            if (Boolean.TRUE.equals(((JsonObject) o).getBoolean("actif"))) ids.add(((JsonObject) o).getLong("id"));
        });
        return ids;
    }

    /** Vœux des élèves donnés, avec libellé, réponse et date de publication de la réponse. */
    public Future<JsonArray> wishes(long idCampagne, JsonArray eleves) {
        if (eleves.isEmpty()) return Future.succeededFuture(new JsonArray());
        return rows("SELECT v.id_eleve, v.id_option, o.libelle, v.rang, v.commentaire, v.reponse, v.reponse_commentaire, " +
                        "(p.publie IS NOT NULL) AS publie FROM " + table("voeux") + " v " +
                        "INNER JOIN " + table("voeux_orientation_option") + " o ON o.id = v.id_option " +
                        "LEFT JOIN " + table("voeux_publication") + " p ON p.id_campagne = v.id_campagne AND p.id_eleve = v.id_eleve " +
                        "WHERE v.id_campagne = ? AND v.id_eleve IN " + Sql.listPrepared(eleves) + " ORDER BY v.id_eleve, v.rang",
                new JsonArray().add(idCampagne).addAll(eleves));
    }

    /** Dernière saisie de chaque élève : [{ id_eleve, nom_auteur, modifie }]. */
    public Future<JsonArray> lastChanges(long idCampagne, JsonArray eleves) {
        if (eleves.isEmpty()) return Future.succeededFuture(new JsonArray());
        return rows("SELECT DISTINCT ON (id_eleve) id_eleve, nom_auteur, to_char(modifie, 'YYYY-MM-DD') AS modifie FROM " +
                        table("voeux_historique") + " WHERE id_campagne = ? AND id_eleve IN " + Sql.listPrepared(eleves) +
                        " ORDER BY id_eleve, id DESC",
                new JsonArray().add(idCampagne).addAll(eleves));
    }

    /**
     * Remplace la liste d'un élève en une transaction. Une orientation conservée garde sa réponse ; l'auteur et la date
     * de chaque saisie sont gardés.
     */
    public Future<Void> save(long idCampagne, String idEleve, JsonArray voeux, String idAuteur, String nomAuteur) {
        SqlStatementsBuilder statements = new SqlStatementsBuilder();
        JsonArray kept = new JsonArray();
        voeux.forEach(v -> kept.add(((JsonObject) v).getLong("id_option")));
        JsonArray removal = new JsonArray().add(idCampagne).add(idEleve).addAll(kept);
        statements.prepared("DELETE FROM " + table("voeux") + " WHERE id_campagne = ? AND id_eleve = ?" +
                (kept.isEmpty() ? "" : " AND id_option NOT IN " + Sql.listPrepared(kept)), removal);
        for (int i = 0; i < voeux.size(); i++) {
            JsonObject voeu = voeux.getJsonObject(i);
            String commentaire = voeu.getString("commentaire", "");
            statements.prepared("INSERT INTO " + table("voeux") + " (id_campagne, id_eleve, id_option, rang, commentaire) " +
                            "VALUES (?, ?, ?, ?, ?) ON CONFLICT (id_campagne, id_eleve, id_option) " +
                            "DO UPDATE SET rang = EXCLUDED.rang, commentaire = EXCLUDED.commentaire",
                    new JsonArray().add(idCampagne).add(idEleve).add(voeu.getLong("id_option")).add(i + 1)
                            .add(commentaire == null ? "" : commentaire.trim()));
        }
        statements.prepared("INSERT INTO " + table("voeux_historique") + " (id_campagne, id_eleve, id_auteur, nom_auteur) VALUES (?, ?, ?, ?)",
                new JsonArray().add(idCampagne).add(idEleve).add(idAuteur).add(nomAuteur));
        return transaction(statements);
    }

    /** @return false si l'élève n'a pas ce vœu */
    public Future<Boolean> reply(long idCampagne, String idEleve, long idOption, String reponse, String commentaire) {
        JsonArray params = new JsonArray();
        if (reponse == null) params.addNull();
        else params.add(reponse);
        params.add(commentaire == null ? "" : commentaire.trim()).add(idCampagne).add(idEleve).add(idOption);
        return rows("UPDATE " + table("voeux") + " SET reponse = ?, reponse_commentaire = ? " +
                "WHERE id_campagne = ? AND id_eleve = ? AND id_option = ? RETURNING id_option", params)
                .map(updated -> !updated.isEmpty());
    }

    /** Publie pour les élèves qui ont au moins une réponse ; renvoie ceux qui viennent d'être publiés : [{ id_eleve }]. */
    public Future<JsonArray> publish(long idCampagne, JsonArray eleves) {
        if (eleves.isEmpty()) return Future.succeededFuture(new JsonArray());
        return rows("INSERT INTO " + table("voeux_publication") + " (id_campagne, id_eleve) " +
                        "SELECT DISTINCT id_campagne, id_eleve FROM " + table("voeux") +
                        " WHERE id_campagne = ? AND reponse IS NOT NULL AND id_eleve IN " + Sql.listPrepared(eleves) +
                        " ON CONFLICT DO NOTHING RETURNING id_eleve",
                new JsonArray().add(idCampagne).addAll(eleves));
    }

    private Future<Void> transaction(SqlStatementsBuilder statements) {
        Promise<Void> promise = Promise.promise();
        Sql.getInstance().transaction(statements.build(), Competences.DELIVERY_OPTIONS, SqlResult.validResultsHandler(either -> {
            if (either.isLeft()) promise.fail(either.left().getValue());
            else promise.complete();
        }));
        return promise.future();
    }

    private Future<JsonArray> rows(String query, JsonArray params) {
        Promise<JsonArray> promise = Promise.promise();
        Sql.getInstance().prepared(query, params, Competences.DELIVERY_OPTIONS, SqlResult.validResultHandler(either -> {
            if (either.isLeft()) promise.fail(either.left().getValue());
            else promise.complete(either.right().getValue());
        }));
        return promise.future();
    }
}
