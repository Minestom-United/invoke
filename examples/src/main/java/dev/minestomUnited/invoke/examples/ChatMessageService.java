package dev.minestomUnited.invoke.examples;

import java.util.UUID;

import dev.minestomUnited.invoke.Codec;
import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Name;
import dev.minestomUnited.invoke.Nats;
import dev.minestomUnited.invoke.PathPrefix;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

@InvokeService
@PathPrefix("chat")
public interface ChatMessageService {

    enum Type {
        GLOBAL,
        PERSONAL;
        public static final net.minestom.server.codec.Codec<Type> CODEC = net.minestom.server.codec.Codec.Enum(
            Type.class);
    }

    @Nats
    @PathPrefix("chat/action")
    void chatAction(
        UUID id,
        @Name("player_id") @Codec(value = ChatMessageService.class, field = "UUID_CODEC") UUID playerId,
        @Nullable Action action,
        Type type
    );

    interface Action {

        StructCodec<Action> CODEC = StructCodec.struct(new Action() {
        });
    }

    net.minestom.server.codec.Codec<UUID> UUID_CODEC = net.minestom.server.codec.Codec.UUID_STRING;

    @Nats
    @PathPrefix("chat/nothing.")
    void chatMessageNoArgs();

    @PathPrefix("/chat/nothing/")
    boolean checkChatMessage();

    class Example implements ChatMessageService {

        @Override
        public void chatAction(UUID id, UUID playerId, @Nullable Action action, Type type) {
        }

        @Override
        public void chatMessageNoArgs() {
        }

        @Override
        public boolean checkChatMessage() {
            return false;
        }
    }
}
