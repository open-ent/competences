package fr.openent.competences.security;

import fr.openent.competences.security.utils.FamilyAccessUtils;
import fr.wseduc.webutils.http.Binding;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.impl.headers.HeadersAdaptor;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.UserInfos;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Un élève ou un responsable dont le rôle porte des droits de personnel n'obtient que ses propres données. */
public class FamilyAccessTest {
    /** Les droits que portait le rôle « competences - Lecture » le 30/12/2026. */
    private static final String[] ROLE_LECTURE = {"competences.access", "access.releve", "access.suivi.eleve", "access.suivi.classe",
            "access.conseil.de.classe", "export.bulletins.periodique", "competences.canUpdateRetardsAndAbsences",
            "competences.set.visibility.bfc.average", "create.synthese.bilan.periodique",
            "set.avis.conseil.orientation.bilan.periodique", "competences.lsun.export"};
    private HttpServerRequest request;
    private MultiMap params;

    @Before
    public void setUp() {
        params = new HeadersAdaptor(new DefaultHttpHeaders());
        request = Mockito.mock(HttpServerRequest.class);
        Mockito.doReturn(params).when(request).params();
        Mockito.doReturn(HttpMethod.GET).when(request).method();
    }

    private static UserInfos user(String type) {
        UserInfos user = new UserInfos();
        user.setType(type);
        user.setUserId("moi");
        user.setStructures(Collections.singletonList("A"));
        user.setChildrenIds("Relative".equals(type) ? Arrays.asList("enfant1", "enfant2") : Collections.emptyList());
        user.setAuthorizedActions(Arrays.stream(ROLE_LECTURE).map(name -> {
            UserInfos.Action action = new UserInfos.Action();
            action.setDisplayName(name);
            return action;
        }).collect(Collectors.toList()));
        return user;
    }

    private boolean run(ResourcesProvider filter, UserInfos user) {
        AtomicReference<Boolean> result = new AtomicReference<>();
        filter.authorize(request, Mockito.mock(Binding.class), user, result::set);
        return Boolean.TRUE.equals(result.get());
    }

    @Test
    public void lesArchivesEtExportsSontReservesAuxPersonnelsDeLEtablissement() {
        params.set("idStructure", "A");
        for (ResourcesProvider filter : Arrays.asList(new HasExportLSURight(), new AccessExportBulletinFilter(), new AccessSuiviClasse())) {
            assertFalse(run(filter, user("Student")));
            assertFalse(run(filter, user("Relative")));
            assertTrue(run(filter, user("Personnel")));
        }
        params.set("idStructure", "B");
        assertFalse(run(new HasExportLSURight(), user("Personnel")));
    }

    @Test
    public void lesLecturesDuConseilSontLimiteesASoiOuASesEnfants() {
        params.set("idEtablissement", "A");
        for (ResourcesProvider filter : Arrays.asList(new AccessConseilDeClasseStructureId(), new AccessConseilDeClasse())) {
            for (String name : Arrays.asList("idEleve", "id_eleve", "studentId", "idStudent")) {
                params.set(name, "moi");
                assertTrue(run(filter, user("Student")));
                assertFalse(run(filter, user("Relative")));
                params.set(name, "enfant2");
                assertTrue(run(filter, user("Relative")));
                assertFalse(run(filter, user("Student")));
                params.set(name, "autre");
                assertFalse(run(filter, user("Student")));
                assertFalse(run(filter, user("Relative")));
                assertTrue(run(filter, user("Teacher")));
                params.remove(name);
            }
        }
    }

    @Test
    public void unSecondIdentifiantNeContournePasLaLimite() {
        params.add("idEleve", "moi");
        params.add("id_eleve", "autre");
        assertFalse(FamilyAccessUtils.canReadStudents(user("Student"), params));
        params.remove("id_eleve");
        params.add("idEleve", "autre");
        assertFalse(FamilyAccessUtils.canReadStudents(user("Student"), params));
        assertFalse(FamilyAccessUtils.canReadStudents(null, params));
    }

    @Test
    public void laSyntheseEstReserveeAuxPersonnelsDeLEtablissement() {
        assertTrue(synthese("Personnel", "c1", "A"));
        assertFalse(synthese("Personnel", "c1", "B"));
        assertFalse(synthese("Personnel", null, "A"));
        assertFalse(synthese("Student", "c1", "A"));
        assertFalse(synthese("Relative", "c1", "A"));
    }

    private static boolean synthese(String type, String idClasse, String idStructure) {
        AtomicReference<Boolean> result = new AtomicReference<>();
        CreateSyntheseBilanPeriodiqueFilter.authorize(user(type), idClasse, idStructure, result::set);
        return Boolean.TRUE.equals(result.get());
    }
}
