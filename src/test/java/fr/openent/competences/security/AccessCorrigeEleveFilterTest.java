package fr.openent.competences.security;

import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.impl.headers.HeadersAdaptor;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import org.entcore.common.user.UserInfos;
import org.junit.Test;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;

public class AccessCorrigeEleveFilterTest {

    private Boolean authorize(UserInfos user, String idEleve) {
        HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
        MultiMap params = new HeadersAdaptor(new DefaultHttpHeaders());
        params.set("idEleve", idEleve);
        Mockito.doReturn(params).when(request).params();
        AtomicReference<Boolean> result = new AtomicReference<>();
        new AccessCorrigeEleveFilter().authorize(request, null, user, result::set);
        return result.get();
    }

    @Test
    public void filtreEleveParentEtAutres() {
        UserInfos student = new UserInfos();
        student.setUserId("eleveA");
        UserInfos parent = new UserInfos();
        parent.setUserId("parent");
        parent.setChildrenIds(Arrays.asList("eleveA"));
        UserInfos otherParent = new UserInfos();
        otherParent.setUserId("autre");
        otherParent.setChildrenIds(Arrays.asList("eleveB"));
        assertEquals(true, authorize(student, "eleveA"));
        assertEquals(true, authorize(parent, "eleveA"));
        assertEquals(false, authorize(otherParent, "eleveA"));
        assertEquals(false, authorize(student, "eleveB"));
    }
}
