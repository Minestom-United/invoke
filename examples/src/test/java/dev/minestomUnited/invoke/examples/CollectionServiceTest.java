package dev.minestomUnited.invoke.examples;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CollectionServiceTest {

    static CollectionServiceClient lobby() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new CollectionService.Example());
        LoopbackHttp http = new LoopbackHttp(registry);
        return CollectionServiceClient.create("http://localhost:8080", http);
    }

    @Test
    void listsAndMapsRoundTripThroughClient() {
        CollectionService client = lobby();
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("a", 1);
        counts.put("b", 2);
        CollectionService.BagResult out = client.summarize(List.of("a", "b"), List.of(0.5, 0.25), counts);

        assertEquals(new CollectionService.BagResult(4, 0.375), out);
    }
}
