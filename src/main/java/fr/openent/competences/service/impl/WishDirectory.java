package fr.openent.competences.service.impl;

import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.neo4j.Neo4j;
import org.entcore.common.neo4j.Neo4jResult;

/** Lectures de l'annuaire utiles aux vœux. */
public class WishDirectory {

    private static final String IN_CLASS = "MATCH (s:User)-[:IN]->(:ProfileGroup)-[:DEPENDS]->(c:Class)-[:BELONGS]->(st:Structure) ";

    /** Classes d'un élève : [{ classId, structureId }]. */
    public Future<JsonArray> classesOf(String idEleve) {
        return query(IN_CLASS + "WHERE s.id = $id AND 'Student' IN s.profiles RETURN DISTINCT c.id as classId, st.id as structureId",
                new JsonObject().put("id", idEleve));
    }

    /** Élèves des classes données, limitées à l'établissement : [{ id, name, relativeId }], une ligne par responsable. */
    public Future<JsonArray> students(String structureId, JsonArray classes) {
        return query(IN_CLASS + "WHERE st.id = $structure AND c.id IN $classes AND 'Student' IN s.profiles " +
                        "OPTIONAL MATCH (s)-[:RELATED]->(r:User) " +
                        "RETURN DISTINCT s.id as id, s.lastName + ' ' + s.firstName as name, r.id as relativeId ORDER BY name",
                new JsonObject().put("structure", structureId).put("classes", classes));
    }

    private Future<JsonArray> query(String query, JsonObject params) {
        Promise<JsonArray> promise = Promise.promise();
        Neo4j.getInstance().execute(query, params, Neo4jResult.validResultHandler(result -> {
            if (result.isLeft()) promise.fail(result.left().getValue());
            else promise.complete(result.right().getValue());
        }));
        return promise.future();
    }
}
