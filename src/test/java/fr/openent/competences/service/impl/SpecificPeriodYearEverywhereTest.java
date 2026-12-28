package fr.openent.competences.service.impl;

import fr.openent.competences.constants.Field;
import fr.openent.competences.model.Group;
import fr.openent.competences.model.Matiere;
import fr.openent.competences.model.Service;
import fr.openent.competences.model.Structure;
import fr.openent.competences.model.Teacher;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.sql.Sql;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Une période spécifique (famille 4 : brevet blanc…) ne compte pas dans la moyenne de l'année, quel que soit le
 * chemin de calcul (relève de classe, relève élève, graphe annuel, bulletin, statistiques, « mes notes »),
 * mais compte toujours dans sa propre moyenne.
 */
public class SpecificPeriodYearEverywhereTest {

    private Vertx vertx;
    private DefaultNoteService noteService;
    private final List<String> sqlSent = Collections.synchronizedList(new ArrayList<>());

    @Before
    public void setUp() {
        fr.openent.competences.Competences.DELIVERY_OPTIONS = new io.vertx.core.eventbus.DeliveryOptions();
        vertx = Vertx.vertx();
        // Capture des requêtes SQL envoyées au persistor
        vertx.eventBus().consumer("test.sql", message -> {
            JsonObject body = (JsonObject) message.body();
            sqlSent.add(body.getString("statement", ""));
            message.reply(new JsonObject().put("status", "ok").put("result", new JsonArray()).put("results", new JsonArray()));
        });
        Sql.getInstance().init(vertx.eventBus(), "test.sql");
        noteService = new DefaultNoteService("notes", "notes", vertx.eventBus());
    }

    @After
    public void tearDown() {
        vertx.close();
    }

    private JsonObject note(String eleve, long idPeriode, Integer typePeriode, String valeur) {
        JsonObject n = new JsonObject().put(Field.VALEUR, valeur).put(Field.DIVISEUR, "20").put(Field.RAMENER_SUR, false)
                .put(Field.COEFFICIENT, "1").put(Field.ID_ELEVE, eleve).put(Field.IS_EVALUATED, true)
                .put(Field.ID_PERIODE, idPeriode).put(Field.ID_MATIERE, "maths").put(Field.OWNER, "prof")
                .put(Field.ID_GROUPE, "classe").put(Field.ID_DEVOIR, idPeriode * 100).put("formative", false);
        if (typePeriode != null) {
            n.put("type_periode", typePeriode);
        }
        return n;
    }

    /** 1) Les requêtes de la relève de classe sélectionnent la famille de la période. */
    @Test
    public void releveQueriesSelectTypePeriode() throws Exception {
        Method m = DefaultNoteService.class.getDeclaredMethod("getNotesReleveEleves", JsonArray.class, String.class,
                String.class, Long.class, Boolean.class, JsonArray.class, JsonArray.class, io.vertx.core.Handler.class);
        m.setAccessible(true);
        CountDownLatch latch = new CountDownLatch(1);
        m.invoke(noteService, new JsonArray().add("eleve"), "struct", "classe", null, false, null, null,
                (io.vertx.core.Handler<Object>) r -> latch.countDown());
        Assert.assertTrue(latch.await(10, TimeUnit.SECONDS));
        String sql = sqlSent.get(sqlSent.size() - 1).replaceAll("\\s+", " ");
        // une occurrence par branche de l'UNION (notes + annotations)
        Assert.assertEquals(2, sql.split("rel_periode\\.type AS type_periode", -1).length - 1);
        Assert.assertEquals(2, sql.split("viesco\\.rel_type_periode rel_periode ON rel_periode\\.id = devoirs\\.id_periode", -1).length - 1);
    }

    /** 2) Relève (année, matière) : le devoir de la période spécifique ne change ni la moyenne élève ni celle de la classe. */
    @Test
    @SuppressWarnings("unchecked")
    public void releveYearAverageIgnoresSpecificPeriod() throws Exception {
        Method m = DefaultNoteService.class.getDeclaredMethod("calculMoyennesNotesForReleve", JsonArray.class,
                JsonObject.class, Long.class, Map.class, Boolean.class, Boolean.class, Boolean.class, String.class,
                String.class, List.class, JsonArray.class);
        m.setAccessible(true);
        Service svc = new Service(new Matiere("maths"), new Teacher("prof"), new Group("classe"), new Structure());
        JsonArray notes = new JsonArray()
                .add(note("e1", 1, 3, "10")).add(note("e1", 9, 4, "20"))
                .add(note("e2", 1, 3, "14")).add(note("e2", 9, 4, "0"));

        Map<String, JsonObject> eleves = new HashMap<>();
        eleves.put("e1", new JsonObject().put("moyennes", new JsonObject()).put("moyennesFinales", new JsonObject()));
        eleves.put("e2", new JsonObject().put("moyennes", new JsonObject()).put("moyennesFinales", new JsonObject()));
        JsonObject result = new JsonObject();
        m.invoke(noteService, notes, result, null, eleves, true, false, false, "maths", "classe",
                new ArrayList<>(Collections.singletonList(svc)), new JsonArray());

        Assert.assertEquals(10.0, eleves.get("e1").getJsonObject(Field.MOYENNE).getDouble("maths"), 0.001);
        Assert.assertEquals(14.0, eleves.get("e2").getJsonObject(Field.MOYENNE).getDouble("maths"), 0.001);
        Assert.assertEquals(12.0, Double.parseDouble(result.getValue("moyenne_classe").toString().replace(',', '.')), 0.001);
    }

    /** 2 bis) Même relève sur la période spécifique elle-même : ses devoirs comptent. */
    @Test
    @SuppressWarnings("unchecked")
    public void releveOwnSpecificPeriodStillCounts() throws Exception {
        Method m = DefaultNoteService.class.getDeclaredMethod("calculMoyennesNotesForReleve", JsonArray.class,
                JsonObject.class, Long.class, Map.class, Boolean.class, Boolean.class, Boolean.class, String.class,
                String.class, List.class, JsonArray.class);
        m.setAccessible(true);
        Service svc = new Service(new Matiere("maths"), new Teacher("prof"), new Group("classe"), new Structure());
        // la requête filtrée sur la période 9 ne renvoie que ses devoirs
        JsonArray notes = new JsonArray().add(note("e1", 9, 4, "20"));
        Map<String, JsonObject> eleves = new HashMap<>();
        eleves.put("e1", new JsonObject());
        m.invoke(noteService, notes, new JsonObject(), 9L, eleves, true, false, false, "maths", "classe",
                new ArrayList<>(Collections.singletonList(svc)), new JsonArray());
        Assert.assertEquals(20.0, eleves.get("e1").getJsonObject(Field.MOYENNE).getDouble("maths"), 0.001);
    }

    /** 3) Graphe annuel : la période spécifique (et sa moyenne finale, sans devoir) est écartée. */
    @Test
    public void yearGraphDropsSpecificPeriod() {
        JsonArray rows = new JsonArray()
                .add(note("e1", 1, 3, "10"))
                .add(note("e1", 9, 4, "20"))
                // ligne de moyenne finale de la période 9 : pas de devoir, donc pas de famille
                .add(new JsonObject().put("id_periode_moyenne_finale", 9).put("id_matiere", "maths"));
        Map<Integer, JsonArray> year = noteService.getListNotesByPeriode(rows, false, true);
        Assert.assertEquals(Collections.singleton(1), year.keySet());
        // sans exclusion (périodes unitaires) le comportement ne change pas
        Assert.assertEquals(2, noteService.getListNotesByPeriode(rows, false, false).size());
    }

    /** 4) Bulletin : la moyenne annuelle ignore la période spécifique repérée par le calcul des moyennes. */
    @Test
    public void bulletinAnnualAverageIgnoresSpecificPeriod() throws Exception {
        // la matière telle que construite par calculMoyennesEleveByPeriode
        JsonObject matiere = new JsonObject();
        noteService.calculMoyennesEleveByPeriode(
                new JsonArray().add(note("eleve", 1, 3, "10")).add(note("eleve", 9, 4, "20")),
                matiere, "eleve", new JsonArray(), new ArrayList<>(), null,
                new ArrayList<>(Collections.singletonList(
                        new Service(new Matiere("maths"), new Teacher("prof"), new Group("classe"), new Structure()))),
                new JsonArray());
        Assert.assertEquals(new JsonArray().add(9L), matiere.getJsonArray("periodes_specifiques"));
        matiere.put("moyennesFinales", new JsonArray()).put("coef", "1");

        DefaultExportBulletinService bulletin = new DefaultExportBulletinService(vertx.eventBus(), null);
        Method m = DefaultExportBulletinService.class.getDeclaredMethod("setMoyenneAnnuelle", JsonObject.class,
                JsonArray.class, JsonObject.class);
        m.setAccessible(true);
        JsonObject eleve = new JsonObject();
        m.invoke(bulletin, eleve, new JsonArray().add(matiere), new JsonObject().put("moyenneAnnuelle", true));
        // trimestre 1 seul : 10,0 (et non 15,0 avec le brevet blanc)
        Assert.assertEquals("10,0", eleve.getString("moyenneAnnuelle").replace('.', ','));
    }

    /** 5) Statistiques de l'année : les périodes de famille 4 ne sont pas interrogées. */
    @Test
    public void yearStatisticsSkipSpecificPeriods() throws Exception {
        JsonArray periodes = new JsonArray()
                .add(new JsonObject().put("id_classe", "classe").put("id_type", 9).put("type", 4));
        AtomicReference<Object> answer = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        noteService.getMoysEleveByMatByYear("struct", periodes, 0, "3A", new java.util.TreeMap<>(), new HashMap<>(),
                r -> { answer.set(r); latch.countDown(); });
        Assert.assertTrue("la période spécifique ne doit pas être interrogée", latch.await(5, TimeUnit.SECONDS));
        Assert.assertTrue(answer.get() instanceof fr.wseduc.webutils.Either.Right);
    }

    /** 6) « Mes notes » vue année : le devoir de période spécifique est écarté de la moyenne de la matière. */
    @Test
    public void studentYearSubjectAverageIgnoresSpecificPeriod() throws Exception {
        DefaultDevoirService devoirService = new DefaultDevoirService(vertx.eventBus());
        Method m = DefaultDevoirService.class.getDeclaredMethod("setAverageOfSubjects", JsonObject.class, List.class,
                JsonArray.class, Long.class);
        m.setAccessible(true);
        java.util.function.BiFunction<String, Integer, JsonObject> dev = (valeur, type) -> new JsonObject()
                .put("note", valeur).put(Field.FORMATIVE, false).put(Field.DIVISEUR, "20").put("ramener_sur", false)
                .put("coefficient", "1").put("_periode_type", type);
        JsonObject result = new JsonObject().put("maths", new JsonObject()
                .put("devoirs", new JsonArray().add(dev.apply("10", 3)).add(dev.apply("20", 4))));
        m.invoke(devoirService, result, new ArrayList<Service>(), new JsonArray(), null);
        Assert.assertEquals("10,0", result.getJsonObject("maths").getValue(Field.MOYENNE).toString().replace('.', ','));

        // sur la période spécifique elle-même (idPeriod renseigné), le devoir compte
        JsonObject own = new JsonObject().put("maths", new JsonObject()
                .put("devoirs", new JsonArray().add(dev.apply("20", 4))));
        m.invoke(devoirService, own, new ArrayList<Service>(), new JsonArray(), 9L);
        Assert.assertEquals("20,0", own.getJsonObject("maths").getValue(Field.MOYENNE).toString().replace('.', ','));
    }
}
