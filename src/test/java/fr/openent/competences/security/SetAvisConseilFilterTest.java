package fr.openent.competences.security;

import fr.openent.competences.security.utils.WorkflowActions;
import fr.wseduc.webutils.http.Binding;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.impl.headers.HeadersAdaptor;
import org.entcore.common.user.UserInfos;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** L'avis du conseil ne s'écrit que dans l'établissement de la personne, jamais par un élève ou un responsable. */
public class SetAvisConseilFilterTest {
    private static final String DROIT = WorkflowActions.SET_AVIS_CONSEIL.toString();
    private HttpServerRequest request;
    private MultiMap params;

    @Before
    public void setUp() {
        params = new HeadersAdaptor(new DefaultHttpHeaders());
        params.set("id_eleve", "e1");
        params.set("id_structure", "A");
        request = Mockito.mock(HttpServerRequest.class);
        Mockito.doReturn(params).when(request).params();
        Mockito.doReturn(HttpMethod.DELETE).when(request).method();
    }

    private static UserInfos user(String type, String... structures) {
        UserInfos.Action action = new UserInfos.Action();
        action.setDisplayName(DROIT);
        UserInfos user = new UserInfos();
        user.setUserId("u1");
        user.setType(type);
        user.setStructures(Arrays.asList(structures));
        user.setAuthorizedActions(Collections.singletonList(action));
        return user;
    }

    /** Réponses du filtre : exactement une est attendue. */
    private List<Boolean> suppression(UserInfos user) {
        List<Boolean> reponses = new ArrayList<>();
        new SetAvisConseilFilter().authorize(request, Mockito.mock(Binding.class), user, reponses::add);
        return reponses;
    }

    private static List<Boolean> ecriture(UserInfos user, String eleve, String structure) {
        List<Boolean> reponses = new ArrayList<>();
        SetAvisConseilFilter.authorize(user, eleve, structure, reponses::add);
        return reponses;
    }

    private static final List<Boolean> OUI = Collections.singletonList(true);
    private static final List<Boolean> NON = Collections.singletonList(false);

    @Test
    public void accepteDansUnDesEtablissementsDeLaPersonne() {
        assertEquals(OUI, suppression(user("Personnel", "A")));
        assertEquals(OUI, suppression(user("Teacher", "B", "A")));
        assertEquals(OUI, ecriture(user("Personnel", "A"), "e1", "A"));
    }

    @Test
    public void refuseUnAutreEtablissement() {
        assertEquals(NON, suppression(user("Personnel", "B")));
        assertEquals(NON, ecriture(user("Personnel", "B"), "e1", "A"));
    }

    @Test
    public void refuseEleveEtResponsableMemeAvecLeDroit() {
        assertEquals(NON, suppression(user("Student", "A")));
        assertEquals(NON, suppression(user("Relative", "A")));
        Mockito.doReturn(HttpMethod.POST).when(request).method();
        assertEquals(NON, suppression(user("Student", "A")));
        assertEquals(NON, suppression(user("Relative", "A")));
    }

    @Test
    public void refuseUneDemandeIncompleteOuUneAutreMethode() {
        assertEquals(NON, ecriture(user("Personnel", "A"), null, "A"));
        assertEquals(NON, ecriture(user("Personnel", "A"), "e1", null));
        Mockito.doReturn(HttpMethod.GET).when(request).method();
        assertEquals(NON, suppression(user("Personnel", "A")));
    }
}
