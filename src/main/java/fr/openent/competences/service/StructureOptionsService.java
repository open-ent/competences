package fr.openent.competences.service;

import fr.openent.competences.enums.AverageRounding;
import fr.wseduc.webutils.Either;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;
import org.entcore.common.service.CrudService;

public interface StructureOptionsService extends CrudService {

    /**
     *
     * @param body contain structureId String and isSkillAverage boolean
     * @param handler response empty JsonObject
     */
    void createOrUpdateIsAverageSkills (JsonObject body, Handler<Either<String, JsonObject>> handler);

    /**
     *
     * @param structureId structureId
     * @param handler response contains is_average_skill boolean
     */
    void getIsAverageSkills (String structureId, Handler<Either<String, JsonObject>> handler);

    /**
     *
     * @param structureId structure id
     * @return response
     */
    Future<Boolean> isAverageSkills(String structureId);

    /**
     * change sync state of data from presenecs
     * @param idStructure id of the structure
     * @param state state
     * @param handler response
     */
    void activeDeactiveSyncStatePresences(String idStructure, Boolean state, Handler<Either<String, JsonObject>> handler);

    /**
     * get sync state of data from presenecs
     * @param idStructure id of the structure
     * @param handler response
     */
    void getSyncStatePresences(String idStructure, Handler<Either<String, JsonObject>> handler);

    /**
     * get config viescolaire and activation state of presences modules
     * @param idStructure id of the structure
     * @param handler response
     */
    void getActiveStatePresences (final String idStructure, Handler<Either<String,JsonObject>> handler);

    /**
     * Mode d'arrondi d'affichage des moyennes de l'établissement (au dixième par défaut).
     * @param structureId structure id
     * @return le mode (jamais null)
     */
    Future<AverageRounding> getAverageRounding(String structureId);

    /**
     * Enregistre le mode d'arrondi d'affichage des moyennes de l'établissement.
     * @param structureId structure id
     * @param mode le mode
     * @param handler response
     */
    void setAverageRounding(String structureId, AverageRounding mode, Handler<Either<String, JsonObject>> handler);

    /**
     * Les familles peuvent-elles consulter les bulletins des années précédentes ? (non par défaut)
     * @param structureId structure id
     */
    Future<Boolean> isFamilyArchivedBulletins(String structureId);

    /**
     * Ouvre ou ferme aux familles les bulletins des années précédentes.
     * @param structureId structure id
     * @param enabled true pour ouvrir
     * @param handler response
     */
    void setFamilyArchivedBulletins(String structureId, boolean enabled, Handler<Either<String, JsonObject>> handler);
}
