package fr.openent.competences.helper;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class CorrigeHelperTest {

    @Test
    public void parentOuEleveSeulementPourLeBonEleve() {
        assertTrue(CorrigeHelper.isStudentOrParent("eleveA", Collections.emptyList(), "eleveA"));
        assertTrue(CorrigeHelper.isStudentOrParent("parent", Arrays.asList("eleveA"), "eleveA"));
        assertFalse(CorrigeHelper.isStudentOrParent("parent", Arrays.asList("eleveA"), "eleveB"));
        assertFalse(CorrigeHelper.isStudentOrParent("eleveA", Collections.emptyList(), "eleveB"));
        assertFalse(CorrigeHelper.isStudentOrParent("parent", null, "eleveA"));
        assertFalse(CorrigeHelper.isStudentOrParent(null, null, "eleveA"));
    }

    @Test
    public void corrigeNonPublieInaccessibleMemeDeLaBonneClasse() {
        assertFalse(CorrigeHelper.canOpen(false, Arrays.asList("6A"), Arrays.asList("6A")));
    }

    @Test
    public void corrigePublieOuvertParLaClasseDuDevoirSeulement() {
        assertTrue(CorrigeHelper.canOpen(true, Arrays.asList("6A"), Arrays.asList("6A", "groupe-anglais")));
        assertTrue(CorrigeHelper.canOpen(true, Arrays.asList("6A", "groupe-anglais"), Arrays.asList("groupe-anglais")));
        assertFalse(CorrigeHelper.canOpen(true, Arrays.asList("6A"), Arrays.asList("6B")));
        assertFalse(CorrigeHelper.canOpen(true, Collections.emptyList(), Arrays.asList("6A")));
        assertFalse(CorrigeHelper.canOpen(true, Arrays.asList("6A"), null));
        assertFalse(CorrigeHelper.canOpen(true, null, Arrays.asList("6A")));
    }

    @Test
    public void tailleMaximaleDixMo() {
        assertNull(CorrigeHelper.sizeError(10L * 1024 * 1024, "c.pdf"));
        assertNotNull(CorrigeHelper.sizeError(10L * 1024 * 1024 + 1, "c.pdf"));
        assertTrue(CorrigeHelper.sizeError(11L * 1024 * 1024, "c.pdf").contains("c.pdf"));
    }

    @Test
    public void vueEnseignantEtVueFamille() {
        JsonObject row = new JsonObject().put("id_fichier", "secret").put("nom", "corrige.pdf").put("type_contenu", "application/pdf")
                .put("taille", 2048).put("publie", true).put("date_publication", "2024-05-02T10:00:00").put("date_depot", "2024-05-01T09:00:00");
        JsonObject teacher = CorrigeHelper.forTeacher(row);
        assertTrue(teacher.getBoolean("exists"));
        assertTrue(teacher.getBoolean("published"));
        assertEquals("corrige.pdf", teacher.getString("name"));
        assertFalse(teacher.containsKey("id_fichier"));
        JsonObject family = CorrigeHelper.forFamily(row);
        assertEquals("corrige.pdf", family.getString("name"));
        assertEquals(2048, family.getInteger("size").intValue());
        assertFalse(family.containsKey("id_fichier"));
        assertFalse(family.containsKey("published"));
    }

    @Test
    public void aucunCorrigeEtNonPublie() {
        assertFalse(CorrigeHelper.forTeacher(null).getBoolean("exists"));
        assertFalse(CorrigeHelper.forTeacher(new JsonObject().put("nom", "a").put("taille", 1)).getBoolean("published"));
    }

    @Test
    public void colonneIgnoreLesValeursAbsentes() {
        JsonArray rows = new JsonArray().add(new JsonObject().put("id_groupe", "6A")).add(new JsonObject().putNull("id_groupe")).add(new JsonObject().put("id_groupe", "6B"));
        assertEquals(Arrays.asList("6A", "6B"), CorrigeHelper.column(rows, "id_groupe"));
        assertTrue(CorrigeHelper.column(null, "x").isEmpty());
    }

    @Test
    public void gestionReserveeAuPersonnelEtAuxEnseignants() {
        assertTrue(CorrigeHelper.isStaffType("Teacher"));
        assertTrue(CorrigeHelper.isStaffType("Personnel"));
        assertFalse(CorrigeHelper.isStaffType("Student"));
        assertFalse(CorrigeHelper.isStaffType("Relative"));
        assertFalse(CorrigeHelper.isStaffType(null));
    }

    @Test
    public void decisionDeGestionDuCorrige() {
        CorrigeHelper.ManageAccess nf = CorrigeHelper.ManageAccess.NOT_FOUND;
        CorrigeHelper.ManageAccess ok = CorrigeHelper.ManageAccess.ALLOWED;
        CorrigeHelper.ManageAccess ko = CorrigeHelper.ManageAccess.FORBIDDEN;
        assertEquals(nf, CorrigeHelper.manageAccess("Teacher", false, true, true));
        assertEquals(ko, CorrigeHelper.manageAccess("Student", true, true, true));
        assertEquals(ko, CorrigeHelper.manageAccess("Student", false, true, true));
        assertEquals(ok, CorrigeHelper.manageAccess("Teacher", true, false, true));
        assertEquals(ko, CorrigeHelper.manageAccess("Teacher", true, false, false));
        assertEquals(ok, CorrigeHelper.manageAccess("Personnel", true, true, false));
    }
}
