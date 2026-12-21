package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NullableServiceTest {

    static NullableServiceClient lobby() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new NullableService.Example());
        LoopbackHttp http = new LoopbackHttp(registry);
        return NullableServiceClient.create("http://localhost:8080", http);
    }

    @Test
    void nullableResultRoundTrips() {
        NullableServiceClient client = lobby();
        assertNull(client.echo(null));
        assertEquals("hello", client.echo("hello"));
    }

    @Test
    void nullEchoesEndToEndThroughClientAndRegistry() {
        NullableService.NoteResult out = lobby().save("x", null);
        assertEquals("x", out.id());
        assertNull(out.maybeEcho());
    }

    @Test
    void presentValueEchoesEndToEnd() {
        NullableService.NoteResult out = lobby().save("x", "hi");
        assertEquals(new NullableService.NoteResult("x", "hi"), out);
    }

    @Test
    void dispatchOfExplicitNullIs200() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new NullableService.Example());
        InvokeRegistry.DispatchResult out =
            registry.dispatch("NullableService", "save", "{\"id\":\"x\",\"maybe\":null}");
        assertEquals(200, out.status());
        assertEquals("{\"result\":{\"value\":{\"id\":\"x\"}}}", out.body());
    }
}
