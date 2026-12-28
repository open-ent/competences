package fr.openent.competences.service.impl;

import io.vertx.core.Vertx;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** La période est transmise au module vie scolaire, qui renvoie alors le coefficient de cette période. */
public class ServicesByPeriodRequestTest {

    private Vertx vertx;
    private DefaultUtilsService utilsService;
    private final AtomicReference<JsonObject> received = new AtomicReference<>();

    @Before
    public void setUp() {
        // normalement posé au démarrage du module
        fr.openent.competences.Competences.DELIVERY_OPTIONS = new io.vertx.core.eventbus.DeliveryOptions();
        vertx = Vertx.vertx();
        EventBus eb = vertx.eventBus();
        eb.consumer("viescolaire", message -> {
            received.set((JsonObject) message.body());
            message.reply(new JsonObject().put("status", "ok").put("results", new JsonArray()));
        });
        utilsService = new DefaultUtilsService(eb);
    }

    @After
    public void tearDown() {
        vertx.close();
    }

    private JsonObject request(java.util.function.Supplier<io.vertx.core.Future<JsonArray>> call) throws Exception {
        received.set(null);
        call.get().toCompletionStage().toCompletableFuture().get(10, TimeUnit.SECONDS);
        return received.get();
    }

    @Test
    public void periodIsSentWhenGiven() throws Exception {
        JsonObject action = request(() -> utilsService.getServices("struct", new JsonArray().add("3A"), 9L));
        Assert.assertEquals("service.getServices", action.getString("action"));
        Assert.assertEquals(Long.valueOf(9L), action.getLong("idPeriode"));
    }

    @Test
    public void withoutPeriodTheRequestIsUnchanged() throws Exception {
        JsonObject action = request(() -> utilsService.getServices("struct", new JsonArray().add("3A")));
        Assert.assertFalse(action.containsKey("idPeriode"));
        JsonObject nullPeriod = request(() -> utilsService.getServices("struct", new JsonArray().add("3A"), (Long) null));
        Assert.assertFalse(nullPeriod.containsKey("idPeriode"));
    }
}
