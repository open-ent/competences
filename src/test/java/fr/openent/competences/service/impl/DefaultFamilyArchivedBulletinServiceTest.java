package fr.openent.competences.service.impl;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Assert;
import org.junit.Test;

public class DefaultFamilyArchivedBulletinServiceTest {

    private static JsonObject row(String file, String year, int period) {
        return new JsonObject().put("id_file", file).put("id_annee", year).put("id_etablissement", "s1").put("id_classe", "c1")
                .put("external_id_classe", "0211234A$4EME1").put("id_periode", period).put("type", 2).put("ordre", period)
                .put("file_name", "4EME1_Léa.pdf");
    }

    @Test
    public void unSeulBulletinParPeriodeLePremierDeLaRequete() {
        JsonArray kept = DefaultFamilyArchivedBulletinService.onePerPeriod(new JsonArray()
                .add(row("adresse", "2025", 1)).add(row("commun", "2025", 1)).add(row("p2", "2025", 2)).add(row("ancien", "2024", 1)));
        Assert.assertEquals(3, kept.size());
        Assert.assertEquals("adresse", kept.getJsonObject(0).getString("id_file"));
        Assert.assertEquals("ancien", kept.getJsonObject(2).getString("id_file"));
    }

    @Test
    public void sansIdentifiantExterneSeulsLesBulletinsCommunsSontDemandes() {
        Assert.assertEquals(new JsonArray().add("e1").add("NULL").add("NULL").add("NULL"),
                DefaultFamilyArchivedBulletinService.values("e1", null, false));
        Assert.assertEquals(new JsonArray().add("e1").add("NULL").add("ext1").add("ext1"),
                DefaultFamilyArchivedBulletinService.values("e1", "ext1", false));
    }

    @Test
    public void laRequeteAAutantDeParametresQueDeValeurs() {
        for (boolean isStudent : new boolean[]{false, true}) {
            long marks = DefaultFamilyArchivedBulletinService.query(isStudent).chars().filter(c -> c == '?').count();
            Assert.assertEquals(DefaultFamilyArchivedBulletinService.values("e1", "ext1", isStudent).size(), marks);
        }
    }

    @Test
    public void lEleveLitAussiLesBulletinsAdressesAUnParent() {
        Assert.assertFalse(DefaultFamilyArchivedBulletinService.query(true).contains("archive.id_parent IN"));
        Assert.assertTrue(DefaultFamilyArchivedBulletinService.query(false).contains("archive.id_parent IN"));
    }

    @Test
    public void laReponseNeDivulguePasLeResponsable() {
        JsonObject bulletin = DefaultFamilyArchivedBulletinService.toBulletin(row("f1", "2025", 1).put("id_parent", "ext1"));
        Assert.assertEquals("4EME1", bulletin.getString("class_name"));
        Assert.assertFalse(bulletin.containsKey("id_parent"));
    }

    @Test
    public void nomsDeClasseEtDeFichier() {
        Assert.assertEquals("", DefaultFamilyArchivedBulletinService.className("SANS-SEPARATEUR"));
        Assert.assertEquals("", DefaultFamilyArchivedBulletinService.className(null));
        Assert.assertEquals("4e_1_L_a.pdf", DefaultFamilyArchivedBulletinService.safeFileName("4e\"1_Léa.pdf"));
        Assert.assertEquals("bulletin.pdf", DefaultFamilyArchivedBulletinService.safeFileName(null));
    }
}
