package fr.openent.competences.security;

import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.impl.headers.HeadersAdaptor;
import org.entcore.common.user.UserInfos;
import org.junit.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Filtre de gestion du corrigé : type Enseignant/Personnel, devoir existant, propriétaire ou administration. */
public class AccessCorrigeDevoirFilterTest {

    private static UserInfos user(String type, boolean viescolaireView) {
        UserInfos user = new UserInfos();
        user.setUserId("u1");
        user.setType(type);
        if (viescolaireView) {
            UserInfos.Action action = new UserInfos.Action();
            action.setDisplayName("Viescolaire.view");
            user.setAuthorizedActions(Collections.singletonList(action));
        } else {
            user.setAuthorizedActions(Collections.emptyList());
        }
        return user;
    }

    private static class Result {
        Boolean decision;
        int lookups;
    }

    /** exists/manageable : ce que la « base » répond ; idDevoir : valeur du paramètre de la route. */
    private Result run(UserInfos user, String idDevoir, boolean exists, boolean manageable) {
        HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
        MultiMap params = new HeadersAdaptor(new DefaultHttpHeaders());
        if (idDevoir != null) params.set("idDevoir", idDevoir);
        Mockito.doReturn(params).when(request).params();
        io.vertx.core.http.HttpServerResponse response = Mockito.mock(io.vertx.core.http.HttpServerResponse.class, Mockito.RETURNS_SELF);
        Mockito.doReturn(response).when(request).response();
        Result result = new Result();
        AtomicInteger lookups = new AtomicInteger();
        new AccessCorrigeDevoirFilter((id, userId, handler) -> {
            lookups.incrementAndGet();
            handler.handle(new boolean[]{exists, manageable});
        }).authorize(request, null, user, decision -> result.decision = decision);
        result.lookups = lookups.get();
        return result;
    }

    @Test
    public void eleveEtResponsableRefusesMemeAvecViescolaireView() {
        // Constat e2e : élève et parent de l'établissement fictif portent « Viescolaire.view ».
        Result eleve = run(user("Student", true), "999999", true, true);
        assertEquals(Boolean.FALSE, eleve.decision);
        assertEquals(0, eleve.lookups);
        assertEquals(Boolean.FALSE, run(user("Relative", true), "12", true, true).decision);
    }

    @Test
    public void devoirInexistantNEstPasAutorise() {
        // 404 rendu par le filtre : le gestionnaire d'autorisation n'est jamais appelé.
        assertNull(run(user("Teacher", false), "999999", false, false).decision);
        assertNull(run(user("Personnel", true), "999999", false, false).decision);
    }

    @Test
    public void enseignantProprietaireOuPartageAutorise() {
        assertEquals(Boolean.TRUE, run(user("Teacher", false), "12", true, true).decision);
        assertEquals(Boolean.FALSE, run(user("Teacher", false), "12", true, false).decision);
    }

    @Test
    public void personnelAdministrationAutoriseSeulementSurDevoirExistant() {
        assertEquals(Boolean.TRUE, run(user("Personnel", true), "12", true, false).decision);
        assertEquals(Boolean.FALSE, run(user("Personnel", false), "12", true, false).decision);
    }

    @Test
    public void identifiantInvalideOuAbsentRefuse() {
        assertEquals(Boolean.FALSE, run(user("Teacher", false), "abc", true, true).decision);
        assertEquals(Boolean.FALSE, run(user("Teacher", false), null, true, true).decision);
        assertEquals(Boolean.FALSE, run(null, "12", true, true).decision);
    }
}
