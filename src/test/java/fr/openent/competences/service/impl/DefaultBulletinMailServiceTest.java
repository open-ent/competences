package fr.openent.competences.service.impl;

import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.Assert;

import java.util.ArrayList;
import java.util.List;

/**
 * Envoi du bulletin par e-mail : bulletins retrouvés, élèves sans bulletin, message au publipostage.
 * Les branchements simulés répondent tout de suite : les futurs sont terminés au retour de l'appel.
 */
public class DefaultBulletinMailServiceTest {

    static class FakeGateway implements DefaultBulletinMailService.Gateway {
        JsonArray archives = new JsonArray();
        JsonObject massmailReport = new JsonObject();
        final List<JsonObject> messages = new ArrayList<>();
        final List<String> read = new ArrayList<>();
        String lastClasse;
        Long lastPeriod;

        @Override
        public Future<JsonArray> archives(String structure, String classe, Long period, List<String> studentIds) {
            lastClasse = classe;
            lastPeriod = period;
            return Future.succeededFuture(archives);
        }

        @Override
        public Future<String> readBase64(String fileId) {
            read.add(fileId);
            return Future.succeededFuture("B64-" + fileId);
        }

        @Override
        public Future<JsonObject> massmail(JsonObject message) {
            messages.add(message);
            return Future.succeededFuture(massmailReport);
        }
    }

    private static JsonObject succeeded(Future<JsonObject> future) {
        Assert.assertTrue("envoi attendu réussi : " + future.cause(), future.succeeded());
        return future.result();
    }

    private FakeGateway gateway;
    private DefaultBulletinMailService service;

    @Before
    public void setUp() {
        gateway = new FakeGateway();
        service = new DefaultBulletinMailService(gateway);
    }

    private static JsonObject archive(String student, String file) {
        return new JsonObject().put("id_eleve", student).put("id_file", file).put("file_name", "6A_" + student + ".pdf");
    }

    private static JsonObject request(String... students) {
        JsonArray ids = new JsonArray();
        for (String s : students) ids.add(s);
        return new JsonObject().put("structure", "S1").put("classe", "C1").put("period", 3L)
                .put("periodLabel", "Trimestre 1").put("studentIds", ids)
                .put("author", new JsonObject().put("id", "U1").put("name", "Directrice Test"))
                .put("domain", "ent.test").put("locale", "fr").put("baseUrl", "https://ent.test");
    }

    @Test
    public void leBulletinDeChaqueEleveEstJointAuMessage() {
        gateway.archives = new JsonArray().add(archive("E1", "F1")).add(archive("E2", "F2"));
        gateway.massmailReport = new JsonObject().put("disabled", false).put("sent", new JsonArray().add(new JsonObject().put("student_id", "E1")));
        JsonObject report = succeeded(service.send(request("E1", "E2")));
        Assert.assertEquals(1, gateway.messages.size());
            JsonObject message = gateway.messages.get(0);
        Assert.assertEquals("send-bulletins", message.getString("action"));
        Assert.assertEquals("S1", message.getString("structure"));
        Assert.assertEquals("Trimestre 1", message.getString("period"));
        Assert.assertEquals("U1", message.getJsonObject("author").getString("id"));
            JsonArray bulletins = message.getJsonArray("bulletins");
        Assert.assertEquals(2, bulletins.size());
        Assert.assertEquals("E1", bulletins.getJsonObject(0).getString("student_id"));
        Assert.assertEquals("6A_E1.pdf", bulletins.getJsonObject(0).getString("file_name"));
        Assert.assertEquals("B64-F1", bulletins.getJsonObject(0).getString("content"));
        Assert.assertEquals("C1", gateway.lastClasse);
        Assert.assertEquals(Long.valueOf(3L), gateway.lastPeriod);
        Assert.assertEquals(1, report.getJsonArray("sent").size());
        Assert.assertFalse(report.getBoolean("disabled"));
    }

    @Test
    public void unEleveSansBulletinGenereEstListeEtNEstPasEnvoye() {
        gateway.archives = new JsonArray().add(archive("E1", "F1"));
        JsonObject report = succeeded(service.send(request("E1", "E2")));
        Assert.assertEquals(new JsonArray().add("E2"), report.getJsonArray("withoutBulletin"));
        Assert.assertEquals(1, gateway.messages.get(0).getJsonArray("bulletins").size());
        Assert.assertEquals(1, gateway.read.size());
    }

    @Test
    public void sansAucunBulletinLePublipostageEstQuandMemeInterrogePourLeReglage() {
        gateway.massmailReport = new JsonObject().put("disabled", true);
        JsonObject report = succeeded(service.send(request("E1")));
        Assert.assertEquals(1, gateway.messages.size());
        Assert.assertTrue(gateway.messages.get(0).getJsonArray("bulletins").isEmpty());
        Assert.assertTrue(report.getBoolean("disabled"));
        Assert.assertEquals(new JsonArray().add("E1"), report.getJsonArray("withoutBulletin"));
    }

    @Test
    public void leCompteRenduDuPublipostageEstRepris() {
        gateway.archives = new JsonArray().add(archive("E1", "F1"));
        gateway.massmailReport = new JsonObject().put("disabled", true).put("withoutContact", new JsonArray().add("E1"))
                .put("failed", new JsonArray().add(new JsonObject().put("student_id", "E1")));
        JsonObject report = succeeded(service.send(request("E1")));
        Assert.assertTrue(report.getBoolean("disabled"));
        Assert.assertEquals(1, report.getJsonArray("withoutContact").size());
        Assert.assertEquals(1, report.getJsonArray("failed").size());
    }

    @Test
    public void listeVideOuTropLongueRefusee() {
        Future<JsonObject> empty = service.send(request());
        Assert.assertTrue(empty.failed());
        Assert.assertTrue(empty.cause().getMessage().startsWith("studentIds"));
        String[] many = new String[DefaultBulletinMailService.MAX_STUDENTS + 1];
        for (int i = 0; i < many.length; i++) many[i] = "E" + i;
        Assert.assertTrue(service.send(request(many)).failed());
    }

    @Test
    public void unBulletinParResponsableQuandLesParentsOntDeuxAdresses() {
        gateway.archives = new JsonArray().add(archive("E1", "F1").put("id_parent", "X1")).add(archive("E1", "F2").put("id_parent", "X2"))
                .add(archive("E2", "F3"));
        gateway.massmailReport = new JsonObject().put("notAddressed", new JsonArray().add(new JsonObject().put("student_id", "E1")));
        JsonObject report = succeeded(service.send(request("E1", "E2")));
        JsonArray bulletins = gateway.messages.get(0).getJsonArray("bulletins");
        Assert.assertEquals(3, bulletins.size());
        Assert.assertEquals("X1", bulletins.getJsonObject(0).getString("relative_external_id"));
        Assert.assertEquals("B64-F2", bulletins.getJsonObject(1).getString("content"));
        Assert.assertEquals("X2", bulletins.getJsonObject(1).getString("relative_external_id"));
        Assert.assertNull(bulletins.getJsonObject(2).getString("relative_external_id"));
        Assert.assertTrue(report.getJsonArray("withoutBulletin").isEmpty());
        Assert.assertEquals(1, report.getJsonArray("notAddressed").size());
    }

    @Test
    public void requeteDesArchivesPrendLaPlusRecenteParDestinataireDeLAnneeEnCours() {
        String query = DefaultBulletinMailGateway.archivesQuery(3);
        Assert.assertTrue(query.contains("DISTINCT ON (id_eleve, COALESCE(id_parent, 'NULL'))"));
        Assert.assertTrue(query.contains("modified DESC"));
        Assert.assertTrue(query.contains("id_annee ="));
        Assert.assertTrue(query.contains("IN (?,?,?)"));
        Assert.assertEquals(4 + 3, query.chars().filter(c -> c == '?').count());
    }
}
