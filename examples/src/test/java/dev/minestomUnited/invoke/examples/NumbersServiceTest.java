package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumbersServiceTest {

    @Test
    void intLongDoubleBooleanRoundTripThroughClient() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new NumbersService.Example());

        LoopbackHttp http = new LoopbackHttp(registry);
        NumbersServiceClient client = NumbersServiceClient.create("http://localhost:8080", http);

        NumbersService.MeasureResult out =
            client.measure(4, 9_000_000_000L, 1.5, true);

        assertEquals("{\"count\":4,\"total\":9000000000,\"ratio\":1.5,\"ok\":true}", http.lastBody);
        assertEquals(new NumbersService.MeasureResult(9_000_000_006L, true), out);
    }
}
