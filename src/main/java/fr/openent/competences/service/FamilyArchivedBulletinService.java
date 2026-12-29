package fr.openent.competences.service;

import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

/** Bulletins des années précédentes, tels que la famille ou l'élève peut les consulter. */
public interface FamilyArchivedBulletinService {

    /**
     * Bulletins visibles d'un élève : années terminées, établissements ayant ouvert la consultation, bulletins communs
     * ou adressés à ce responsable.
     *
     * @param idEleve        élève (déjà contrôlé par le filtre d'accès)
     * @param idExternalUser identifiant externe de l'utilisateur connecté, lu dans sa session et jamais dans la requête
     * @param isStudent      vrai pour l'élève lui-même : il lit aussi les bulletins adressés à un seul de ses parents
     * @return [{id, id_annee, id_etablissement, id_periode, type, ordre, class_name}], de l'année la plus récente à la plus ancienne
     */
    Future<JsonArray> list(String idEleve, String idExternalUser, boolean isStudent);

    /**
     * Un bulletin de cette même liste, avec le nom de fichier à proposer.
     *
     * @return {id, file_name}, ou null si le bulletin n'existe pas ou n'est pas visible de l'utilisateur
     */
    Future<JsonObject> get(String idEleve, String idExternalUser, boolean isStudent, String idFile);
}
