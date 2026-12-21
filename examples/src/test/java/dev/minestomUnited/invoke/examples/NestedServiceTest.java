package dev.minestomUnited.invoke.examples;

import java.util.List;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NestedServiceTest {

    @Test
    void nestedRecordRoundTripsThroughClientAndRegistry() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new NestedService.Example());
        LoopbackHttp http = new LoopbackHttp(registry);
        NestedService client = NestedServiceClient.create("http://localhost:8080", http);

        String out = client.describe(new NestedService.Turn("SPEAKER_01", 1.5, 2.5), List.of("x"));

        assertEquals("http://localhost:8080/NestedService/describe", http.lastUrl);
        assertEquals(
            "{\"turn\":{\"speaker\":\"SPEAKER_01\",\"start\":1.5,\"end\":2.5},\"tags\":[\"x\"]}",
            http.lastBody);
        assertEquals("SPEAKER_01 1.5-2.5 x", out);
    }
}
