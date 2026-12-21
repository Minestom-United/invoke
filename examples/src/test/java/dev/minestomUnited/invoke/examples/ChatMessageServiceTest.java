package dev.minestomUnited.invoke.examples;

import java.util.UUID;

import dev.minestomUnited.invoke.examples.ChatMessageService.Action;
import dev.minestomUnited.invoke.examples.ChatMessageService.Type;
import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ChatMessageServiceTest {

    @Test
    void works() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new ChatMessageService.Example());
        LoopbackHttp loopbackHttp = new LoopbackHttp(registry);
        LoopbackNats loopbackNats = new LoopbackNats(registry);
        ChatMessageServiceClient client = ChatMessageServiceClient.create("http://localhost:8080", loopbackHttp,
            loopbackNats);

        client.chatAction(UUID.fromString("e0c001e7-1bfe-479a-9d3d-ead990f61b7b"),
            UUID.fromString("1e27cf68-9d59-45ba-8190-e4b55fabaf57"),
            new Action() {
            },
            Type.GLOBAL
        );

        assertEquals("chat.action.ChatMessageService.chatAction", loopbackNats.lastSubject);
        assertEquals(
            "{\"id\":\"e0c001e7-1bfe-479a-9d3d-ead990f61b7b\",\"player_id\":\"1e27cf68-9d59-45ba-8190-e4b55fabaf57\",\"action\":{},\"type\":\"global\"}",
            loopbackNats.lastData);

        registry.register(new ChatMessageServiceClient.NotifyListener() {
            @Override
            public void chatAction(UUID id, UUID playerId, @Nullable ChatMessageService.Action action, Type type) {

            }

            @Override
            public void chatMessageNoArgs() {

            }
        });
    }

    @Test
    void notifyListenerWorks() {
        InvokeRegistry registry = new InvokeRegistry();
        UUID[] receivedId = new UUID[1];
        registry.register(new ChatMessageServiceClient.NotifyListener() {
            @Override
            public void chatAction(UUID id, UUID playerId, @Nullable ChatMessageService.Action action, Type type) {
                receivedId[0] = id;
            }

            @Override
            public void chatMessageNoArgs() {

            }
        });

        var result = registry.dispatch("ChatMessageService", "chatAction",
            "{\"id\":\"e0c001e7-1bfe-479a-9d3d-ead990f61b7b\",\"player_id\":\"1e27cf68-9d59-45ba-8190-e4b55fabaf57\",\"action\":{},\"type\":\"global\"}");

        assertEquals(200, result.status());
        assertEquals(UUID.fromString("e0c001e7-1bfe-479a-9d3d-ead990f61b7b"), receivedId[0]);

        // non-@Nats methods are not advertised by a listener
        assertEquals(404, registry.dispatch("ChatMessageService", "checkChatMessage", null).status());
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

        assertEquals("chat.nothing.ChatMessageService.chatMessageNoArgs", loopbackNats.lastSubject);
        assertEquals("none", loopbackNats.lastData);
    }

    @Test
    void normalHttpWorks() {
        InvokeRegistry registry = new InvokeRegistry();
        registry.register(new ChatMessageService.Example());
        LoopbackHttp loopback = new LoopbackHttp(registry);
        ChatMessageServiceClient client = ChatMessageServiceClient.create("http://localhost:8080", loopback,
            new LoopbackNats(registry));

        boolean result = client.checkChatMessage();

        assertEquals("http://localhost:8080/chat/nothing/ChatMessageService/checkChatMessage", loopback.lastUrl);
        assertFalse(result);
    }
}
