package fr.openent.competences.service.impl;

import fr.openent.competences.Competences;
import fr.openent.competences.service.OrientationCampaignService;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.entcore.common.sql.SqlResult;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class DefaultOrientationCampaignService implements OrientationCampaignService {

    /** Liste de départ, complétée ensuite par l'établissement. */
    static final List<String> DEFAULT_OPTIONS = Arrays.asList("2nde générale et technologique",
            "2nde professionnelle", "1re année de CAP", "Apprentissage");

    static final int MAX_LABEL = 120;

    private static String table(String name) {
        return Competences.COMPETENCES_SCHEMA + "." + name;
    }

    /**
     * Contrôle le corps d'une campagne. Exemple : fermeture « 2027-03-01 » avant ouverture « 2027-03-15 » -> « dates ».
     * @return null si la campagne est valide, sinon le nom du champ refusé
     */
    public static String invalidField(JsonObject body) {
        Object libelle = body.getValue("libelle");
        if (!(libelle instanceof String) || !isLabel((String) libelle)) return "libelle";
        Object classes = body.getValue("id_classes");
        if (!(classes instanceof JsonArray) || ((JsonArray) classes).isEmpty()
                || !((JsonArray) classes).stream().allMatch(c -> c instanceof String && !((String) c).isEmpty()
                && ((String) c).length() <= 36)) return "id_classes";
        Object nombre = body.getValue("nb_voeux");
        if (!(nombre instanceof Integer) || (Integer) nombre < 1 || (Integer) nombre > 10) return "nb_voeux";
        try {
            if (LocalDate.parse(String.valueOf(body.getValue("date_fermeture")))
                    .isBefore(LocalDate.parse(String.valueOf(body.getValue("date_ouverture"))))) return "dates";
        } catch (DateTimeParseException e) {
            return "dates";
        }
        return null;
    }

    public static boolean isLabel(String libelle) {
        return libelle != null && !libelle.trim().isEmpty() && libelle.trim().length() <= MAX_LABEL;
    }

    @Override
    public Future<JsonArray> listOptions(String structureId) {
        String values = String.join(", ", Collections.nCopies(DEFAULT_OPTIONS.size(), "(?)"));
        String seed = "INSERT INTO " + table("voeux_orientation_option") + " (id_structure, libelle) " +
                "SELECT ?, depart.libelle FROM (VALUES " + values + ") AS depart(libelle) " +
                "WHERE NOT EXISTS (SELECT 1 FROM " + table("voeux_orientation_option") + " WHERE id_structure = ?) " +
                "ON CONFLICT DO NOTHING";
        JsonArray params = new JsonArray().add(structureId);
        DEFAULT_OPTIONS.forEach(params::add);
        params.add(structureId);
        String query = "SELECT id, libelle, actif FROM " + table("voeux_orientation_option") +
                " WHERE id_structure = ? ORDER BY id";
        return rows(seed, params).compose(ignored -> rows(query, new JsonArray().add(structureId)));
    }

    @Override
    public Future<Boolean> addOption(String structureId, String libelle) {
        return affected("INSERT INTO " + table("voeux_orientation_option") + " (id_structure, libelle) VALUES (?, ?) " +
                "ON CONFLICT DO NOTHING RETURNING id", new JsonArray().add(structureId).add(libelle.trim()));
    }

    @Override
    public Future<Boolean> setOptionActive(String structureId, long id, boolean actif) {
        return affected("UPDATE " + table("voeux_orientation_option") + " SET actif = ? WHERE id = ? AND id_structure = ? RETURNING id",
                new JsonArray().add(actif).add(id).add(structureId));
    }

    @Override
    public Future<JsonArray> listCampaigns(String structureId) {
        String query = "SELECT c.id, c.id_annee, c.libelle, to_char(c.date_ouverture, 'YYYY-MM-DD') AS date_ouverture, " +
                "to_char(c.date_fermeture, 'YYYY-MM-DD') AS date_fermeture, c.nb_voeux, " +
                "string_agg(k.id_classe, ',' ORDER BY k.id_classe) AS classes " +
                "FROM " + table("voeux_campagne") + " c " +
                "LEFT JOIN " + table("voeux_campagne_classe") + " k ON k.id_campagne = c.id " +
                "WHERE c.id_structure = ? GROUP BY c.id ORDER BY c.id_annee DESC, c.date_ouverture DESC, c.id DESC";
        return rows(query, new JsonArray().add(structureId)).map(campagnes -> {
            for (int i = 0; i < campagnes.size(); i++) {
                JsonObject campagne = campagnes.getJsonObject(i);
                String classes = (String) campagne.remove("classes");
                campagne.put("id_classes", classes == null ? new JsonArray() : new JsonArray(Arrays.asList((Object[]) classes.split(","))));
            }
            return campagnes;
        });
    }

    /** Une seule instruction : la campagne et ses classes sont écrites ensemble ou pas du tout. */
    @Override
    public Future<Boolean> createCampaign(String structureId, JsonObject campagne) {
        JsonArray classes = distinct(campagne.getJsonArray("id_classes"));
        String query = "WITH nouvelle AS (INSERT INTO " + table("voeux_campagne") +
                " (id_structure, id_annee, libelle, date_ouverture, date_fermeture, nb_voeux) " +
                "SELECT ?, to_char(start_date, 'YYYY'), ?, to_date(?, 'YYYY-MM-DD'), to_date(?, 'YYYY-MM-DD'), ? " +
                "FROM viesco.setting_period WHERE id_structure = ? AND code = 'YEAR' LIMIT 1 RETURNING id), " +
                "liees AS (INSERT INTO " + table("voeux_campagne_classe") + " (id_campagne, id_classe) " +
                "SELECT nouvelle.id, v.id_classe FROM nouvelle, (VALUES " + placeholders(classes) + ") AS v(id_classe)) " +
                "SELECT id FROM nouvelle";
        JsonArray params = new JsonArray().add(structureId).add(campagne.getString("libelle").trim())
                .add(campagne.getString("date_ouverture")).add(campagne.getString("date_fermeture"))
                .add(campagne.getInteger("nb_voeux")).add(structureId).addAll(classes);
        return affected(query, params);
    }

    @Override
    public Future<Boolean> updateCampaign(String structureId, long id, JsonObject campagne) {
        JsonArray classes = distinct(campagne.getJsonArray("id_classes"));
        String query = "WITH modifiee AS (UPDATE " + table("voeux_campagne") +
                " SET libelle = ?, date_ouverture = to_date(?, 'YYYY-MM-DD'), date_fermeture = to_date(?, 'YYYY-MM-DD'), nb_voeux = ? " +
                "WHERE id = ? AND id_structure = ? RETURNING id), " +
                "retirees AS (DELETE FROM " + table("voeux_campagne_classe") + " WHERE id_campagne IN (SELECT id FROM modifiee) " +
                "AND id_classe NOT IN " + Sql.listPrepared(classes) + "), " +
                "ajoutees AS (INSERT INTO " + table("voeux_campagne_classe") + " (id_campagne, id_classe) " +
                "SELECT modifiee.id, v.id_classe FROM modifiee, (VALUES " + placeholders(classes) + ") AS v(id_classe) " +
                "ON CONFLICT DO NOTHING) " +
                "SELECT id FROM modifiee";
        JsonArray params = new JsonArray().add(campagne.getString("libelle").trim())
                .add(campagne.getString("date_ouverture")).add(campagne.getString("date_fermeture"))
                .add(campagne.getInteger("nb_voeux")).add(id).add(structureId).addAll(classes).addAll(classes);
        return affected(query, params);
    }

    @Override
    public Future<Boolean> deleteCampaign(String structureId, long id) {
        // Une campagne qui a déjà des saisies est conservée (les vœux sont gardés d'une année à l'autre).
        return affected("DELETE FROM " + table("voeux_campagne") + " c WHERE c.id = ? AND c.id_structure = ? " +
                        "AND NOT EXISTS (SELECT 1 FROM " + table("voeux_historique") + " h WHERE h.id_campagne = c.id) RETURNING id",
                new JsonArray().add(id).add(structureId));
    }

    private static JsonArray distinct(JsonArray values) {
        JsonArray kept = new JsonArray();
        values.stream().distinct().forEach(kept::add);
        return kept;
    }

    private static String placeholders(JsonArray values) {
        return String.join(", ", Collections.nCopies(values.size(), "(?)"));
    }

    private Future<Boolean> affected(String query, JsonArray params) {
        return rows(query, params).map(rows -> !rows.isEmpty());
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
