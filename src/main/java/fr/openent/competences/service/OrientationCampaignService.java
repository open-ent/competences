package fr.openent.competences.service;

import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

/** Vœux d'orientation : orientations proposées et campagnes de saisie d'un établissement. */
public interface OrientationCampaignService {

    /** Orientations de l'établissement ; la liste de départ est créée à la première lecture. */
    Future<JsonArray> listOptions(String structureId);

    /** @return false si le libellé existe déjà dans l'établissement */
    Future<Boolean> addOption(String structureId, String libelle);

    /** @return false si l'orientation n'appartient pas à l'établissement */
    Future<Boolean> setOptionActive(String structureId, long id, boolean actif);

    Future<JsonArray> listCampaigns(String structureId);

    /** @return false si aucune année scolaire n'est paramétrée dans l'établissement */
    Future<Boolean> createCampaign(String structureId, JsonObject campagne);

    /** @return false si la campagne n'appartient pas à l'établissement */
    Future<Boolean> updateCampaign(String structureId, long id, JsonObject campagne);

    Future<Boolean> deleteCampaign(String structureId, long id);
}
