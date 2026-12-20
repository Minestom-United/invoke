package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathPrefixTest {

    private final InvokeRegistry registry = new InvokeRegistry();
    private final LoopbackHttp http = new LoopbackHttp(registry);
    private final LoopbackNats nats = new LoopbackNats(registry);
    private final PrefixServiceClient client = PrefixServiceClient.create("http://localhost/", http, nats);
    @Nullable
    private String received;

    PathPrefixTest() {
        registry.register(new PrefixService() {
            @Override
            public String echo(String value) {
                return value;
            }

            @Override
            public void publish(String value) {
                received = value;
            }

            @Override
            public boolean ready() {
                return true;
            }

            @Override
            public void reset() {
                received = null;
            }
        });
    }

    @Test
    void servicePrefixUsesTransportSeparators() {
        assertEquals("hello", client.echo("hello"));
        assertEquals("http://localhost/api/v2/PrefixService/echo", http.lastUrl);
        client.publish("event");
        assertEquals("api.v2.PrefixService.publish", nats.lastSubject);
        assertEquals("event", received);
    }

    @Test
    void methodPrefixReplacesOrClearsServicePrefix() {
        assertTrue(client.ready());
        assertEquals("http://localhost/admin/status/PrefixService/ready", http.lastUrl);
        received = "before";
        client.reset();
        assertEquals("PrefixService.reset", nats.lastSubject);
        assertNull(received);
    }
}
