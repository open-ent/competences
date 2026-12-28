package fr.openent.competences.service.impl;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.powermock.reflect.Whitebox;

import java.util.LinkedHashMap;
import java.util.Map;

import static fr.openent.competences.constants.Field.STATISTIQUES;
import static fr.openent.competences.constants.Field.MOYENNE_GENERALE;

/**
 * Ticket 8 (parité PRONOTE) : une matière en option facultative (modalité « F ») garde sa moyenne
 * mais n'entre pas dans les moyennes générales (élève, classe, minimum, maximum, annuelle, bulletin).
 */
public class MoyenneGeneraleFacultatifTest {

    private static final JsonArray MATIERES = new JsonArray().add("latin").add("maths");

    private static JsonObject service(String idMatiere, String modalite) {
        return new JsonObject().put("id_matiere", idMatiere).put("modalite", modalite).put("coefficient", 1);
    }

    private static double nombre(Object texte) {
        return Double.parseDouble(String.valueOf(texte).replace(',', '.'));
    }

    private Map<String, JsonObject> eleves;
    private JsonObject resultat;

    @Before
    public void preparer() {
        eleves = new LinkedHashMap<>();
        // élève 1 : 18 en latin (facultatif), 10 en mathématiques ; élève 2 : 4 et 12
        eleves.put("e1", new JsonObject().put("moyenneFinale", new JsonObject().put("latin", "18").put("maths", "10")));
        eleves.put("e2", new JsonObject().put("moyenneFinale", new JsonObject().put("latin", "4").put("maths", "12")));
        resultat = new JsonObject().put(STATISTIQUES, new JsonObject());
    }

    @Test
    public void critere1_laMoyenneGeneraleIgnoreLaMatiereFacultative() {
        JsonArray services = new JsonArray().add(service("latin", "F")).add(service("maths", "S"));
        DefaultNoteService.getMoyenneGeneraleMinMax(eleves, 1L, MATIERES, services, false, resultat);
        Assert.assertEquals(10.0, nombre(eleves.get("e1").getValue(MOYENNE_GENERALE)), 0.001);
        Assert.assertEquals(12.0, nombre(eleves.get("e2").getValue(MOYENNE_GENERALE)), 0.001);
    }

    @Test
    public void critere3_classeMinimumEtMaximumAppliquentLaMemeRegle() {
        JsonArray services = new JsonArray().add(service("latin", "F")).add(service("maths", "S"));
        DefaultNoteService.getMoyenneGeneraleMinMax(eleves, 1L, MATIERES, services, false, resultat);
        JsonObject stats = resultat.getJsonObject(STATISTIQUES).getJsonObject(MOYENNE_GENERALE);
        Assert.assertEquals(11.0, nombre(stats.getValue("moyenne")), 0.001);
        Assert.assertEquals(10.0, nombre(stats.getValue("minimum")), 0.001);
        Assert.assertEquals(12.0, nombre(stats.getValue("maximum")), 0.001);
    }

    @Test
    public void critere4_sansModaliteFLeCalculNeChangePas() {
        JsonArray services = new JsonArray().add(service("latin", "S")).add(service("maths", "O"));
        DefaultNoteService.getMoyenneGeneraleMinMax(eleves, 1L, MATIERES, services, false, resultat);
        Assert.assertEquals(14.0, nombre(eleves.get("e1").getValue(MOYENNE_GENERALE)), 0.001);
        Assert.assertEquals(8.0, nombre(eleves.get("e2").getValue(MOYENNE_GENERALE)), 0.001);
        JsonObject stats = resultat.getJsonObject(STATISTIQUES).getJsonObject(MOYENNE_GENERALE);
        Assert.assertEquals(11.0, nombre(stats.getValue("moyenne")), 0.001);
    }

    @Test
    public void uneSeuleMatiereFacultativeDonneNN() {
        JsonArray services = new JsonArray().add(service("latin", "F")).add(service("maths", "F"));
        DefaultNoteService.getMoyenneGeneraleMinMax(eleves, 1L, MATIERES, services, false, resultat);
        Assert.assertEquals("NN", eleves.get("e1").getString(MOYENNE_GENERALE));
        Assert.assertEquals("NN", resultat.getJsonObject(STATISTIQUES).getJsonObject(MOYENNE_GENERALE).getString("moyenne"));
    }

    @Test
    public void critere2_lesMoyennesDeMatiereRestentDansLesDonnees() {
        JsonArray services = new JsonArray().add(service("latin", "F")).add(service("maths", "S"));
        DefaultNoteService.getMoyenneGeneraleMinMax(eleves, 1L, MATIERES, services, false, resultat);
        Assert.assertEquals("18", eleves.get("e1").getJsonObject("moyenneFinale").getString("latin"));
    }

    private static JsonObject matiere(String id, double moyenne, boolean facultatif) {
        return new JsonObject().put("id_matiere", id).put("coef", "1").put("facultatif", facultatif)
                .put("moyenneEleve", String.valueOf(moyenne))
                .put("moyennes", new JsonArray().add(new JsonObject().put("id", 1L).put("moyenne", moyenne)))
                .put("moyennesFinales", new JsonArray());
    }

    @Test
    public void bulletin_moyenneGeneraleEtAnnuelleIgnorentLaMatiereFacultative() throws Exception {
        DefaultExportBulletinService service = Mockito.mock(DefaultExportBulletinService.class, Mockito.CALLS_REAL_METHODS);
        Whitebox.setInternalState(service, "noteService", Mockito.mock(DefaultNoteService.class));
        JsonArray matieres = new JsonArray().add(matiere("latin", 18, true)).add(matiere("maths", 10, false));

        JsonObject eleve = new JsonObject();
        Whitebox.invokeMethod(service, "setMoyenneGenerale", eleve, matieres, new JsonObject(), 1L, "e1", new JsonArray().add("e1"));
        Assert.assertEquals(10.0, nombre(eleve.getValue("moyenneGenerale")), 0.001);

        Whitebox.invokeMethod(service, "setMoyenneAnnuelle", eleve, matieres, new JsonObject());
        Assert.assertEquals(10.0, nombre(eleve.getValue("moyenneAnnuelle")), 0.001);

        // sans la marque, la matière compte (18 et 10 donnent 14)
        JsonArray sansMarque = new JsonArray().add(matiere("latin", 18, false)).add(matiere("maths", 10, false));
        JsonObject autre = new JsonObject();
        Whitebox.invokeMethod(service, "setMoyenneGenerale", autre, sansMarque, new JsonObject(), 1L, "e1", new JsonArray().add("e1"));
        Assert.assertEquals(14.0, nombre(autre.getValue("moyenneGenerale")), 0.001);
    }
}
