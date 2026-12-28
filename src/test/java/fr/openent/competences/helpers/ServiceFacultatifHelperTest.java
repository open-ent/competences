package fr.openent.competences.helpers;

import fr.openent.competences.model.Matiere;
import fr.openent.competences.model.Service;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class ServiceFacultatifHelperTest {

    private static JsonObject service(String idMatiere, String modalite) {
        return new JsonObject().put("id_matiere", idMatiere).put("modalite", modalite);
    }

    private static Service objet(String idMatiere, String modalite) {
        Matiere matiere = new Matiere();
        matiere.setId(idMatiere);
        Service s = new Service();
        s.setMatiere(matiere);
        s.setModalite(modalite);
        return s;
    }

    @Test
    public void seuleLaModaliteFEstFacultative() {
        JsonArray services = new JsonArray()
                .add(service("latin", "F")).add(service("maths", "S")).add(service("grec", "O"))
                .add(service("sans", null));
        Assert.assertEquals(Collections.singleton("latin"), ServiceFacultatifHelper.matieresFacultatives(services));
    }

    @Test
    public void unSeulServiceObligatoireSuffitACompterLaMatiere() {
        JsonArray services = new JsonArray().add(service("latin", "F")).add(service("latin", "S"));
        Assert.assertTrue(ServiceFacultatifHelper.matieresFacultatives(services).isEmpty());
        // l'ordre des services ne change rien
        services = new JsonArray().add(service("latin", "S")).add(service("latin", "F"));
        Assert.assertTrue(ServiceFacultatifHelper.matieresFacultatives(services).isEmpty());
    }

    @Test
    public void tousLesServicesFacultatifsRendentLaMatiereFacultative() {
        JsonArray services = new JsonArray().add(service("latin", "F")).add(service("latin", "F"));
        Assert.assertEquals(Collections.singleton("latin"), ServiceFacultatifHelper.matieresFacultatives(services));
    }

    @Test
    public void entreesVidesOuNulles() {
        Assert.assertTrue(ServiceFacultatifHelper.matieresFacultatives((JsonArray) null).isEmpty());
        Assert.assertTrue(ServiceFacultatifHelper.matieresFacultatives(new JsonArray()).isEmpty());
        Assert.assertTrue(ServiceFacultatifHelper.matieresFacultatives(new JsonArray().add(service(null, "F"))).isEmpty());
    }

    @Test
    public void memeRegleSurLesObjetsService() {
        Assert.assertEquals(Collections.singleton("latin"),
                ServiceFacultatifHelper.matieresFacultatives(Arrays.asList(objet("latin", "F"), objet("maths", "S"))));
        Assert.assertTrue(ServiceFacultatifHelper.matieresFacultatives(
                Arrays.asList(objet("latin", "F"), objet("latin", "O"))).isEmpty());
    }

    @Test
    public void estFacultativeLitLaMarqueDeLaMatiere() {
        Assert.assertTrue(ServiceFacultatifHelper.estFacultative(new JsonObject().put("facultatif", true)));
        Assert.assertFalse(ServiceFacultatifHelper.estFacultative(new JsonObject().put("facultatif", false)));
        Assert.assertFalse(ServiceFacultatifHelper.estFacultative(new JsonObject()));
        Assert.assertFalse(ServiceFacultatifHelper.estFacultative(null));
    }
}
