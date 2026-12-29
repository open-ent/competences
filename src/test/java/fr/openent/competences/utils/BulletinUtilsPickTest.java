package fr.openent.competences.utils;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Assert;
import org.junit.Test;

/** Parents à deux adresses : chacun a son bulletin (il porte son adresse). Lignes du plus récent au plus ancien. */
public class BulletinUtilsPickTest {

    private static JsonArray rows(String... parents) {
        JsonArray rows = new JsonArray();
        for (String parent : parents) rows.add(new JsonObject().put("id_file", "bulletin-" + parent).put("id_parent", parent));
        return rows;
    }

    private static String file(JsonObject row) {
        return row == null ? null : row.getString("id_file");
    }

    @Test
    public void chaqueResponsableRecoitLeSien() {
        Assert.assertEquals("bulletin-p1", file(BulletinUtils.pick(rows("p2", "p1"), "p1", true)));
        Assert.assertEquals("bulletin-p2", file(BulletinUtils.pick(rows("p2", "p1"), "p2", true)));
    }

    @Test
    public void leBulletinDeLAutreResponsableNEstJamaisServi() {
        Assert.assertNull(BulletinUtils.pick(rows("p2"), "p1", true));
        Assert.assertNull(BulletinUtils.pick(rows("p2"), null, true));
    }

    @Test
    public void aDefautLeResponsableRecoitLeBulletinCommun() {
        Assert.assertEquals("bulletin-NULL", file(BulletinUtils.pick(rows("p2", "NULL"), "p1", true)));
        Assert.assertEquals("bulletin-null", file(BulletinUtils.pick(rows((String) null), "p1", true)));
    }

    @Test
    public void lEleveEtLesPersonnelsGardentLePlusRecent() {
        Assert.assertEquals("bulletin-p2", file(BulletinUtils.pick(rows("p2", "NULL"), null, false)));
        Assert.assertEquals("bulletin-p2", file(BulletinUtils.pick(rows("p2"), null, false)));
        Assert.assertNull(BulletinUtils.pick(new JsonArray(), null, false));
    }
}
