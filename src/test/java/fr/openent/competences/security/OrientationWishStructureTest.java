package fr.openent.competences.security;

import fr.openent.competences.security.utils.WorkflowActionUtils;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpServerRequest;
import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;

public class OrientationWishStructureTest {

    /** Le contrôleur lit l'établissement par la même méthode que le filtre : un second paramètre ne la contourne pas. */
    @Test
    public void unSeulEtablissementLuMemeAvecDeuxParametres() {
        HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
        Mockito.when(request.params()).thenReturn(MultiMap.caseInsensitiveMultiMap()
                .add("idStructure", "A").add("structureId", "B"));
        Assert.assertEquals("A", WorkflowActionUtils.getParamStructure(request));
    }
}
