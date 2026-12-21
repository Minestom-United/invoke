package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TokenServiceTest {

    @Test
    void metaCodecOnJsonComponentRoundTrips() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new TokenService.Example());

        LoopbackHttp http = new LoopbackHttp(registry);
        TokenServiceClient client = TokenServiceClient.create("http://localhost:8080", http);

        String out = client.echo(new TokenService.Token("abc"));

        assertEquals("{\"token\":\"token:abc\"}", http.lastBody);
        assertEquals("abc", out);
    }
}
