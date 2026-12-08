package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiServiceTest {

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
