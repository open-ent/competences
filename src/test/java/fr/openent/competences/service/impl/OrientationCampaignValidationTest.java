package fr.openent.competences.service.impl;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Assert;
import org.junit.Test;

public class OrientationCampaignValidationTest {

    private static JsonObject campagne() {
        return new JsonObject().put("libelle", "Vœux de 3ème").put("id_classes", new JsonArray().add("c1"))
                .put("date_ouverture", "2027-03-01").put("date_fermeture", "2027-03-15").put("nb_voeux", 3);
    }

    private static String refus(String champ, Object valeur) {
        return DefaultOrientationCampaignService.invalidField(campagne().put(champ, valeur));
    }

    @Test
    public void campagneCompleteAcceptee() {
        Assert.assertNull(DefaultOrientationCampaignService.invalidField(campagne()));
        Assert.assertNull(refus("date_fermeture", "2027-03-01"));
        Assert.assertNull(refus("nb_voeux", 10));
    }

    @Test
    public void champsRefuses() {
        Assert.assertEquals("libelle", refus("libelle", "  "));
        Assert.assertEquals("libelle", refus("libelle", 12));
        Assert.assertEquals("id_classes", refus("id_classes", new JsonArray()));
        Assert.assertEquals("id_classes", refus("id_classes", new JsonArray().add(1)));
        Assert.assertEquals("id_classes", refus("id_classes", "c1"));
        Assert.assertEquals("nb_voeux", refus("nb_voeux", 0));
        Assert.assertEquals("nb_voeux", refus("nb_voeux", 11));
        Assert.assertEquals("nb_voeux", refus("nb_voeux", "3"));
        Assert.assertEquals("dates", refus("date_fermeture", "2027-02-28"));
        Assert.assertEquals("dates", refus("date_ouverture", "01/03/2027"));
        Assert.assertEquals("dates", refus("date_ouverture", null));
    }
}
