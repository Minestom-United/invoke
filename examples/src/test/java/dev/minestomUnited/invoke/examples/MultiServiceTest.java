package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiServiceTest {

    @Test
    void inheritedAndDirectServicesUseTheirOwnRecords() {
        class Combined extends MultiService.Example implements LookupService, Runnable {

            @Override
            public ItemResult lookup(String id) {
                return new ItemResult(id, get(id));
            }

            @Override
            public void delete() {
                clear("");
            }

            @Override
            public void run() {
            }
        }

        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new Combined());
        LoopbackHttp http = new LoopbackHttp(registry);
        MultiServiceClient store = MultiServiceClient.create("http://localhost", http);
        LookupServiceClient lookup = LookupServiceClient.create("http://localhost", http);
        assertFalse(store.put("id", "label"));
        assertEquals(new LookupService.ItemResult("id", "label"), lookup.lookup("id"));
        assertEquals(400, registry.dispatch("LookupService", "delete", "{}").status());
        assertEquals(404, registry.dispatch("Runnable", "run", null).status());
        lookup.delete();
        assertEquals("", store.get("id"));
    }

    @Test
    void threeMethodsShareOneServiceAndOneClient() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new MultiService.Example());
        LoopbackHttp http = new LoopbackHttp(registry);
        MultiServiceClient client =
            MultiServiceClient.create("http://localhost:8080", http);

        assertFalse(client.put("k", "v"));
        assertEquals("v", client.get("k"));
        assertTrue(client.put("k", "v2"));
        client.clear("k");
        assertEquals("http://localhost:8080/MultiService/clear", http.lastUrl);
        assertEquals("", client.get("k"));
    }
}
