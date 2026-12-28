package fr.openent.competences.service.impl;

import fr.openent.competences.Competences;
import fr.openent.competences.constants.Field;
import fr.openent.competences.service.NoteService;
import fr.openent.competences.service.ServiceFactory;
import fr.wseduc.webutils.Either;
import io.vertx.core.Vertx;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.powermock.reflect.Whitebox;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Relevé d'un élève sur une période (GET /competences/releve?idEleve=..&idPeriode=..) :
 * aucune exception non gérée, aucune clause SQL "IN ()" vide.
 * Le bus d'événements est réel : un consommateur joue le rôle du service SQL.
 */
public class DefaultNoteServiceReleveEleveTest {

    private static final String ADRESSE_SQL = "test.sql";
    private Vertx vertx;
    private DefaultNoteService noteService;
    private final List<JsonObject> requetesSql = new ArrayList<>();
    private volatile String statutReponse = "ok";

    @Before
    public void setUp() {
        vertx = Vertx.vertx();
        EventBus eb = vertx.eventBus();
        Sql.getInstance().init(eb, ADRESSE_SQL);
        Competences.TRANSITION_CONFIG = new JsonObject().put("timeout-transaction", 5);
        Competences.DELIVERY_OPTIONS = new io.vertx.core.eventbus.DeliveryOptions().setSendTimeout(5000L);
        eb.consumer(ADRESSE_SQL, message -> {
            requetesSql.add((JsonObject) message.body());
            message.reply(new JsonObject().put("status", statutReponse).put("message", "erreur simulée")
                    .put("results", new JsonArray()).put("fields", new JsonArray()).put("rows", 0));
        });
        noteService = (DefaultNoteService) new ServiceFactory(vertx, null, Sql.getInstance(), null).noteService();
    }

    @After
    public void tearDown() {
        vertx.close();
    }

    /** Avant correction : String.format à deux %s pour un argument => exception à l'appel, requête HTTP sans réponse. */
    @Test
    public void getNoteStudentPeriod_ne_leve_pas_d_exception_et_echoue_proprement() throws Exception {
        statutReponse = "error";
        io.vertx.core.Future<JsonArray> futur = noteService.getNoteStudentPeriod("eleve1", "struct1",
                new JsonArray().add("classe1"), "matiere1", 3L);
        attendre(futur);
        assertTrue("le futur doit être en échec (et non une exception)", futur.failed());
    }

    @Test
    public void getNoteStudentPeriod_reussit_avec_eleve_et_periode() throws Exception {
        io.vertx.core.Future<JsonArray> futur = noteService.getNoteStudentPeriod("eleve1", "struct1",
                new JsonArray().add("classe1"), "matiere1", 3L);
        attendre(futur);
        assertTrue(futur.succeeded());
        assertEquals(1, requetesSql.size());
        JsonArray valeurs = requetesSql.get(0).getJsonArray("values");
        // eleve, classe, établissement, matière, période
        assertEquals(5, valeurs.size());
        assertEquals("eleve1", valeurs.getString(0));
        assertEquals(3L, valeurs.getLong(4).longValue());
    }

    /** Exemple : idEleves = [] (classe sans élève) => aucune requête "IN ()" et réponse vide immédiate. */
    @Test
    public void getColonneReleve_liste_vide_ne_genere_pas_de_requete() {
        AtomicInteger appels = new AtomicInteger();
        List<Either<String, JsonArray>> reponses = new ArrayList<>();
        noteService.getColonneReleve(new JsonArray(), 3L, "matiere1", new JsonArray().add("classe1"),
                Field.MOYENNE, false, e -> { appels.incrementAndGet(); reponses.add(e); });
        assertEquals(1, appels.get());
        assertTrue(reponses.get(0).isRight());
        assertTrue(reponses.get(0).right().getValue().isEmpty());
        assertTrue(requetesSql.isEmpty());
    }

    @Test
    public void getColonneReleve_un_eleve_genere_in_avec_un_parametre() throws Exception {
        List<Either<String, JsonArray>> reponses = new ArrayList<>();
        noteService.getColonneReleve(new JsonArray().add("eleve1"), 3L, "matiere1", new JsonArray().add("classe1"),
                Field.MOYENNE, false, reponses::add);
        long fin = System.currentTimeMillis() + 3000;
        while (requetesSql.isEmpty() && System.currentTimeMillis() < fin) Thread.sleep(20);
        assertEquals(1, requetesSql.size());
        String statement = requetesSql.get(0).getString("statement");
        assertTrue(statement, statement.contains("id_eleve IN (?)"));
        assertFalse(statement, statement.contains("IN ()"));
    }

    /** Colonne non gérée : une seule réponse d'erreur, pas de requête SQL ensuite. */
    @Test
    public void getColonneReleve_colonne_inconnue_repond_une_seule_fois() {
        AtomicInteger appels = new AtomicInteger();
        List<Either<String, JsonArray>> reponses = new ArrayList<>();
        noteService.getColonneReleve(new JsonArray().add("eleve1"), 3L, "matiere1", null,
                "colonne_inconnue", false, e -> { appels.incrementAndGet(); reponses.add(e); });
        assertEquals(1, appels.get());
        assertTrue(reponses.get(0).isLeft());
        assertTrue(requetesSql.isEmpty());
    }

    @Test
    public void getNotesReleveEleves_liste_vide_ne_genere_pas_de_requete() throws Exception {
        List<Either<String, JsonArray>> reponses = new ArrayList<>();
        Whitebox.invokeMethod(noteService, "getNotesReleveEleves", new JsonArray(), "struct1", "classe1",
                3L, false, (JsonArray) null, new JsonArray().add("matiere1"),
                (io.vertx.core.Handler<Either<String, JsonArray>>) reponses::add);
        assertEquals(1, reponses.size());
        assertTrue(reponses.get(0).right().getValue().isEmpty());
        assertTrue(requetesSql.isEmpty());
    }

    /** Avant correction : "IN ()" vide => erreur SQL. Maintenant : résultat vide, aucune requête. */
    @Test
    public void getColonneReleveTotale_liste_vide_ne_genere_pas_de_requete() {
        List<Either<String, JsonArray>> reponses = new ArrayList<>();
        noteService.getColonneReleveTotale(new JsonArray(), 3L, new JsonArray().add("matiere1"), null,
                "struct1", reponses::add);
        assertEquals(1, reponses.size());
        assertTrue(reponses.get(0).right().getValue().isEmpty());
        assertTrue(requetesSql.isEmpty());
    }

    @Test
    public void competencesNotes_sans_eleve_ne_genere_pas_de_requete() {
        List<Either<String, JsonArray>> reponses = new ArrayList<>();
        noteService.getCompetencesNotesReleveEleves(new JsonArray(), "struct1", "matiere1", null, 3L, null,
                true, false, reponses::add);
        assertEquals(1, reponses.size());
        assertTrue(reponses.get(0).right().getValue().isEmpty());
        assertTrue(requetesSql.isEmpty());
    }

    private void attendre(io.vertx.core.Future<?> futur) throws InterruptedException {
        long fin = System.currentTimeMillis() + 5000;
        while (!futur.isComplete() && System.currentTimeMillis() < fin) Thread.sleep(20);
        assertTrue("futur non terminé : attente infinie", futur.isComplete());
    }
}
