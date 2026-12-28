package fr.openent.competences.service;

import io.vertx.core.Future;
import io.vertx.core.json.JsonObject;

import java.util.List;

/** Corrigé d'un devoir (table notes.devoir_corrige) : un fichier au plus par devoir. */
public interface CorrigeService {
    /** Ligne du corrigé du devoir, null s'il n'y en a pas. */
    Future<JsonObject> get(long idDevoir);

    /** Dépose (ou remplace) le corrigé ; un corrigé remplacé repasse non publié. */
    Future<Void> save(long idDevoir, String fileId, String name, String contentType, long size, String userId);

    /** Publie ou dépublie ; échoue s'il n'y a aucun corrigé. */
    Future<Void> setPublished(long idDevoir, boolean published);

    Future<Void> delete(long idDevoir);

    /**
     * Après une suppression de devoirs : efface les lignes de corrigé dont le devoir n'existe plus et renvoie leurs identifiants
     * de fichiers (que l'appelant retire du stockage). Exemple : devoir 12 supprimé -> sa ligne part, son fichier est renvoyé.
     */
    Future<List<String>> purgeOrphans();

    /** Établissement et groupes (classes) auxquels le devoir est donné ; { id_etablissement, groups: [..] }. */
    Future<JsonObject> devoirScope(long idDevoir);
}
