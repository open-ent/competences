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
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;

/** Les devoirs d'une période spécifique (brevet blanc…) ne comptent pas dans la moyenne de l'année. */
public class SpecificPeriodAverageTest {

    private JsonObject note(long idPeriode, Integer typePeriode, String valeur) {
        JsonObject n = new JsonObject().put(Field.VALEUR, valeur).put(Field.DIVISEUR, "20").put(Field.RAMENER_SUR, false)
                .put(Field.COEFFICIENT, "1").put(Field.ID_ELEVE, "eleve").put(Field.IS_EVALUATED, true)
                .put(Field.ID_PERIODE, idPeriode).put(Field.ID_MATIERE, "maths").put(Field.OWNER, "prof")
                .put(Field.ID_GROUPE, "classe").put("formative", false);
        if (typePeriode != null) {
            n.put("type_periode", typePeriode);
        }
        return n;
    }

    /** Moyenne de la période demandée (null = année) dans le résultat de calculMoyennesEleveByPeriode. */
    private Double moyenneOf(JsonObject result, Long idPeriode) {
        for (Object o : result.getJsonArray("moyennes")) {
            JsonObject m = (JsonObject) o;
            if (idPeriode == null ? m.getValue("id") == null : idPeriode.equals(m.getLong("id"))) {
                return m.getDouble("moyenne");
            }
        }
        return null;
    }

    private JsonObject compute(JsonArray notes) {
        DefaultNoteService service = new DefaultNoteService("notes", "notes", Vertx.vertx().eventBus());
        Service matiere = new Service(new Matiere("maths"), new Teacher("prof"), new Group("classe"), new Structure());
        JsonObject result = new JsonObject();
        service.calculMoyennesEleveByPeriode(notes, result, "eleve", new JsonArray(), new ArrayList<>(), null,
                new ArrayList<>(Collections.singletonList(matiere)), new JsonArray());
        return result;
    }

    @Test
    public void specificPeriodNotesCountInTheirPeriodButNotInTheYear() {
        // trimestre 1 (id 1, famille 3) : 10/20 ; brevet blanc (id 9, famille 4) : 20/20
        JsonObject result = compute(new JsonArray().add(note(1, 3, "10")).add(note(9, 4, "20")));
        Assert.assertEquals(Double.valueOf(10.0), moyenneOf(result, 1L));
        Assert.assertEquals(Double.valueOf(20.0), moyenneOf(result, 9L));
        // l'année ne compte pas le brevet blanc : 10 et non 15
        Assert.assertEquals(Double.valueOf(10.0), moyenneOf(result, null));
    }

    @Test
    public void withoutSpecificPeriodTheYearStaysTheSame() {
        // trimestres 1 et 2 (10 et 20), et un devoir sans famille connue (requête sans jointure) : tout compte dans l'année
        JsonObject result = compute(new JsonArray().add(note(1, 3, "10")).add(note(2, 3, "20")).add(note(2, null, "30")));
        Assert.assertEquals(Double.valueOf(20.0), moyenneOf(result, null));
    }

    @Test
    public void onlyFamilyFourIsSpecific() {
        Assert.assertTrue(DefaultNoteService.isSpecificPeriodType(4));
        Assert.assertFalse(DefaultNoteService.isSpecificPeriodType(3));
        Assert.assertFalse(DefaultNoteService.isSpecificPeriodType(null));
    }
}
