package fr.openent.competences.security;

import fr.openent.competences.constants.Field;
import fr.openent.competences.security.utils.WorkflowActions;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.impl.headers.HeadersAdaptor;
import org.entcore.common.user.UserInfos;
import org.junit.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;

/** Réglage d'établissement (arrondi des moyennes) : direction / habilités de l'établissement concerné seulement. */
public class AdministratorPersonnelRightTest {

    private static UserInfos user(String type, boolean viesco, boolean competences, String... structures) {
        UserInfos user = new UserInfos();
        user.setUserId("u1");
        user.setType(type);
        List<UserInfos.Action> actions = new ArrayList<>();
        if (viesco) actions.add(action(WorkflowActions.ADMIN_RIGHT.toString()));
        if (competences) actions.add(action(WorkflowActions.COMPETENCES_ACCESS.toString()));
        user.setAuthorizedActions(actions);
        user.setStructures(Arrays.asList(structures));
        return user;
    }

    private static UserInfos.Action action(String name) {
        UserInfos.Action action = new UserInfos.Action();
        action.setDisplayName(name);
        return action;
    }

    private Boolean authorize(UserInfos user, String urlStructure) {
        HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
        MultiMap params = new HeadersAdaptor(new DefaultHttpHeaders());
        if (urlStructure != null) params.set(Field.STRUCTUREID, urlStructure);
        Mockito.doReturn(params).when(request).params();
        AtomicReference<Boolean> result = new AtomicReference<>();
        new AdministratorPersonnelRight().authorize(request, null, user, result::set);
        return result.get();
    }

    @Test
    public void directionDeLEtablissementAutorisee() {
        assertEquals(Boolean.TRUE, authorize(user("Personnel", true, true, "A"), "A"));
    }

    @Test
    public void eleveResponsableEtEnseignantRefusesMemeAvecLesDroits() {
        // Constat e2e : ces profils portent « Viescolaire.view » dans l'établissement fictif de démo.
        assertEquals(Boolean.FALSE, authorize(user("Student", true, true, "A"), "A"));
        assertEquals(Boolean.FALSE, authorize(user("Relative", true, true, "A"), "A"));
        assertEquals(Boolean.FALSE, authorize(user("Teacher", true, true, "A"), "A"));
    }

    @Test
    public void personnelSansLesDroitsOuDUnAutreEtablissementRefuse() {
        assertEquals(Boolean.FALSE, authorize(user("Personnel", false, true, "A"), "A"));
        assertEquals(Boolean.FALSE, authorize(user("Personnel", true, false, "A"), "A"));
        assertEquals(Boolean.FALSE, authorize(user("Personnel", true, true, "A"), "B"));
        assertEquals(Boolean.FALSE, authorize(user("Personnel", true, true, "A"), null));
    }

    @Test
    public void etablissementDuCorpsIdentiqueACeluiDeLURL() {
        assertEquals(true, AdministratorPersonnelRight.isSameStructure(false, Arrays.asList("A"), "A", "A"));
        // Droit contrôlé pour A, corps visant B : refusé.
        assertEquals(false, AdministratorPersonnelRight.isSameStructure(false, Arrays.asList("A"), "A", "B"));
        assertEquals(false, AdministratorPersonnelRight.isSameStructure(false, Arrays.asList("A"), "B", "B"));
        assertEquals(false, AdministratorPersonnelRight.isSameStructure(false, Arrays.asList("A"), "A", null));
        assertEquals(true, AdministratorPersonnelRight.isSameStructure(true, Arrays.asList("A"), null, "B"));
    }
}
