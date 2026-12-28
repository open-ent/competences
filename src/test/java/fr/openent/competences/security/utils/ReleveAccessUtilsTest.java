package fr.openent.competences.security.utils;

import org.entcore.common.user.UserInfos;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class ReleveAccessUtilsTest {
    private static final String ETAB = "etab-1";
    private UserInfos user;

    @Before
    public void setUp() {
        user = new UserInfos();
        user.setUserId("eleve-A");
        user.setStructures(Collections.singletonList(ETAB));
        user.setClasses(Collections.singletonList("classe-6A"));
        user.setGroupsIds(Arrays.asList("groupe-lv2", "classe-6A"));
    }

    private void student() { user.setType("Student"); }

    private void relative() {
        user.setUserId("parent-A");
        user.setType("Relative");
        user.setChildrenIds(Collections.singletonList("eleve-A"));
    }

    @Test public void eleveSonPropreReleve() {
        student();
        assertNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-6A", ETAB));
    }

    @Test public void eleveSonGroupe() {
        student();
        assertNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "groupe-lv2", ETAB));
    }

    @Test public void eleveReleveDeClasseSansIdEleve() {
        student();
        assertNotNull(ReleveAccessUtils.motifRefus(user, null, "classe-6A", ETAB));
        assertNotNull(ReleveAccessUtils.motifRefus(user, "", "classe-6A", ETAB));
    }

    @Test public void eleveAutreEleve() {
        student();
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-B", "classe-6A", ETAB));
    }

    @Test public void eleveAutreClasse() {
        student();
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-5B", ETAB));
    }

    @Test public void eleveAutreEtablissement() {
        student();
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-6A", "etab-2"));
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-6A", null));
    }

    @Test public void responsableSonEnfant() {
        relative();
        assertNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-6A", ETAB));
    }

    @Test public void responsableAutreEleve() {
        relative();
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-B", "classe-6A", ETAB));
    }

    @Test public void responsableSansEnfantsOuSansIdEleve() {
        relative();
        assertNotNull(ReleveAccessUtils.motifRefus(user, null, "classe-6A", ETAB));
        user.setChildrenIds(null);
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-6A", ETAB));
    }

    @Test public void responsableAutreEtablissement() {
        relative();
        assertNotNull(ReleveAccessUtils.motifRefus(user, "eleve-A", "classe-6A", "etab-2"));
    }

    @Test public void enseignantEtPersonnelInchanges() {
        for (String type : new String[]{"Teacher", "Personnel"}) {
            user.setType(type);
            assertNull(ReleveAccessUtils.motifRefus(user, null, "classe-6A", ETAB));
            assertNull(ReleveAccessUtils.motifRefus(user, "eleve-B", "classe-5B", "etab-2"));
        }
    }
}
