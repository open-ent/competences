package fr.openent.competences.service.impl;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Assert;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class WishRulesTest {

    private static final Set<Long> ACTIVES = new HashSet<>(Arrays.asList(1L, 2L));

    private static JsonObject voeu(int option) {
        return new JsonObject().put("id_option", option);
    }

    @Test
    public void lesDeuxJoursDeLaCampagneSontCompris() {
        Assert.assertTrue(WishRules.isOpen("2027-03-01", "2027-03-15", LocalDate.of(2027, 3, 1)));
        Assert.assertTrue(WishRules.isOpen("2027-03-01", "2027-03-15", LocalDate.of(2027, 3, 15)));
        Assert.assertFalse(WishRules.isOpen("2027-03-01", "2027-03-15", LocalDate.of(2027, 3, 16)));
        Assert.assertFalse(WishRules.isOpen("2027-03-01", "2027-03-15", LocalDate.of(2027, 2, 28)));
    }

    @Test
    public void listeDeVoeux() {
        Assert.assertNull(WishRules.invalidWishes(new JsonArray(), 3, ACTIVES));
        Assert.assertNull(WishRules.invalidWishes(new JsonArray().add(voeu(2)).add(voeu(1)), 2, ACTIVES));
        Assert.assertEquals("nombre", WishRules.invalidWishes(new JsonArray().add(voeu(1)).add(voeu(2)), 1, ACTIVES));
        Assert.assertEquals("doublon", WishRules.invalidWishes(new JsonArray().add(voeu(1)).add(voeu(1)), 3, ACTIVES));
        Assert.assertEquals("orientation", WishRules.invalidWishes(new JsonArray().add(voeu(9)), 3, ACTIVES));
        Assert.assertEquals("voeux", WishRules.invalidWishes(null, 3, ACTIVES));
        Assert.assertEquals("commentaire", WishRules.invalidWishes(
                new JsonArray().add(voeu(1).put("commentaire", new String(new char[501]).replace('\0', 'x'))), 3, ACTIVES));
    }

    @Test
    public void reponses() {
        Assert.assertTrue(WishRules.isReply(null));
        Assert.assertTrue(WishRules.isReply("RESERVE"));
        Assert.assertFalse(WishRules.isReply("OUI"));
    }
}
