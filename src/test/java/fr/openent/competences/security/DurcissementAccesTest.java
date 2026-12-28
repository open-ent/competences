package fr.openent.competences.security;

import fr.openent.competences.security.utils.WorkflowActionUtils;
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

import static org.junit.Assert.*;

/**
 * Durcissement : {@code Viescolaire.view} (porté aussi par le rôle de lecture des élèves et parents) ne vaut plus
 * droit d'administration pour ces deux profils.
 */
public class DurcissementAccesTest {
    private HttpServerRequest request;
    private MultiMap params;
    private final Binding binding = Mockito.mock(Binding.class);

    @Before
    public void setUp() {
        params = new HeadersAdaptor(new DefaultHttpHeaders());
        request = Mockito.mock(HttpServerRequest.class);
        Mockito.doReturn(params).when(request).params();
        Mockito.doReturn(HttpMethod.GET).when(request).method();
    }

    private static UserInfos user(String type, String structure, String... actions) {
        UserInfos user = new UserInfos();
        user.setType(type);
        user.setUserId("u1");
        user.setStructures(Collections.singletonList(structure));
        user.setAuthorizedActions(Arrays.stream(actions).map(a -> {
            UserInfos.Action action = new UserInfos.Action();
            action.setDisplayName(a);
            return action;
        }).collect(Collectors.toList()));
        return user;
    }

    private boolean run(ResourcesProvider filter, UserInfos user) {
        AtomicReference<Boolean> res = new AtomicReference<>();
        filter.authorize(request, binding, user, res::set);
        return Boolean.TRUE.equals(res.get());
    }

    @Test
    public void unEleveNeSaisitPasDeNotesParLeDroitDeLecture() {
        // Élève porteur de Viescolaire.view et competences.access : plus « administrateur ».
        params.set("structureId", "A");
        assertFalse(run(new AdministratorRight(), user("Student", "A", "Viescolaire.view", "competences.access")));
        assertFalse(run(new AccessEvaluationFilter(), user("Relative", "A", "Viescolaire.view")));
    }

    @Test
    public void unPersonnelPorteurDuDroitGardeLAcces() {
        params.set("structureId", "A");
        assertTrue(run(new AdministratorRight(), user("Personnel", "A", "Viescolaire.view", "competences.access")));
        assertTrue(run(new AccessEvaluationFilter(), user("Personnel", "A", "Viescolaire.view")));
    }

    @Test
    public void enseignantSansIdDevoirEstRefuseUneSeuleFois() {
        AtomicReference<Integer> appels = new AtomicReference<>(0);
        new AccessEvaluationFilter().authorize(request, binding, user("Teacher", "A", "competences.access"),
                ok -> appels.set(appels.get() + 1));
        assertEquals(Integer.valueOf(1), appels.get());
    }

    @Test
    public void parentNeVoitQueSesEnfantsMemeAvecViescolaireView() {
        params.set("idEleve", "e3");
        UserInfos parent = user("Relative", "A", "Viescolaire.view");
        parent.setChildrenIds(Arrays.asList("e1", "e2"));
        assertFalse(run(new AccessChildrenParentFilter(), parent));
        params.set("idEleve", "e2");
        assertTrue(run(new AccessChildrenParentFilter(), parent));
    }

    @Test
    public void enseignantEtPersonnelVoientToujoursLesEleves() {
        params.set("idEleve", "e9");
        assertTrue(run(new AccessChildrenParentFilter(), user("Teacher", "A")));
        assertTrue(run(new AccessChildrenParentFilter(), user("Personnel", "A")));
    }

    @Test
    public void hasAdminRightExclutElevesEtParents() {
        assertFalse(WorkflowActionUtils.hasAdminRight(user("Student", "A", "Viescolaire.view")));
        assertFalse(WorkflowActionUtils.hasAdminRight(user("Relative", "A", "Viescolaire.view")));
        assertTrue(WorkflowActionUtils.hasAdminRight(user("Teacher", "A", "Viescolaire.view")));
        assertFalse(WorkflowActionUtils.hasAdminRight(new UserInfos()));
    }
}
