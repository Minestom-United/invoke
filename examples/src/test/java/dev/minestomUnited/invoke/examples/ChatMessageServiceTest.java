package dev.minestomUnited.invoke.examples;

import java.time.Instant;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatMessageServiceTest {

    @Test
    void works() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new ChatMessageService.Example());
        LoopbackHttp loopbackHttp = new LoopbackHttp(registry);
        LoopbackNats loopbackNats = new LoopbackNats(registry);
        ChatMessageServiceClient client = ChatMessageServiceClient.create("http://localhost:8080", loopbackHttp,
            loopbackNats);

        client.chatMessage("Webhead1104", "Minestom is cool!", Instant.EPOCH);

        assertEquals("ChatMessageService.chatMessage", loopbackNats.lastSubject);
        assertEquals(
            "{\"user\":\"Webhead1104\",\"message\":\"Minestom is cool!\",\"sent_time\":\"1970-01-01T00:00:00Z\"}",
            loopbackNats.lastData);
    }

    @Test
    void noArgsWorks() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new ChatMessageService.Example());
        LoopbackHttp loopbackHttp = new LoopbackHttp(registry);
        LoopbackNats loopbackNats = new LoopbackNats(registry);
        ChatMessageServiceClient client = ChatMessageServiceClient.create("http://localhost:8080", loopbackHttp,
            loopbackNats);

        client.chatMessageNoArgs();

        assertEquals("ChatMessageService.chatMessageNoArgs", loopbackNats.lastSubject);
        assertEquals("none", loopbackNats.lastData);
    }

    @Test
    void normalHttpWorks() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new ChatMessageService.Example());
        LoopbackHttp loopback = new LoopbackHttp(registry);
        ChatMessageServiceClient client = ChatMessageServiceClient.create("http://localhost:8080", loopback,
            new LoopbackNats(registry));

        client.checkChatMessage();

        assertEquals("http://localhost:8080/ChatMessageService/checkChatMessage", loopback.lastUrl);
    }
}
