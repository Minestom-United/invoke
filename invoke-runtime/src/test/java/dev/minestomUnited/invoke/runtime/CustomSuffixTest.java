package dev.minestomUnited.invoke.runtime;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Nats;
import dev.minestomUnited.invoke.runtime.nats.NatsInvoke;
import dev.minestomUnited.invoke.runtime.nats.NatsInvokeClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@InvokeService
interface AlertService {

    String lookup(String id);

    @Nats
    void refresh();
}

class CustomSuffixTest {

    @Test
    void mismatchedSuffixFailsAtRegistration() {
        InvokeRegistry registry = new InvokeRegistry();
        assertThrows(IllegalArgumentException.class, () -> registry.register(new RegistryTest.Reviews()));
        assertEquals(404, registry.dispatch("ReviewService", "resolveReview", null).status());
    }

    @Test
    void generatedListenerAndPublisherUseOriginalServiceName() {
        InvokeRegistry registry = new InvokeRegistry("Stub");
        class Listener implements AlertServiceStub.NotifyListener {

            int calls;

            @Override
            public void refresh() {
                calls++;
            }
        }
        Listener listener = new Listener();
        registry.register(listener);
        NatsInvokeClient nats = new NatsInvokeClient(null) {
            @Override
            public void call(String subject) {
                assertEquals("AlertService.refresh", subject);
                NatsInvoke.dispatch("events." + subject, new byte[0], registry);
            }
        };
        AlertServiceStub.create("http://localhost", new InvokeHttp(), nats).refresh();
        assertEquals(1, listener.calls);
        assertEquals(404, registry.dispatch("AlertService", "lookup", null).status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "refresh", ".refresh", "AlertService.", "AlertService.refresh.",
        "events..AlertService.refresh", "events.AlertService. "})
    void rejectsMalformedSubjects(String subject) {
        InvokeRegistry registry = new InvokeRegistry("Stub");
        assertThrows(IllegalArgumentException.class, () -> NatsInvoke.dispatch(subject, new byte[0], registry));
    }
}
