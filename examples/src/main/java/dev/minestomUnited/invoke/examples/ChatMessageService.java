package dev.minestomUnited.invoke.examples;

import java.util.UUID;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Name;
import dev.minestomUnited.invoke.Nats;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

@InvokeService
public interface ChatMessageService {

    @Nats
    void chatAction(
        UUID id,
        @Name("player_id") UUID playerId,
        @Nullable Action action
    );

    interface Action {

        StructCodec<Action> CODEC = StructCodec.struct(new Action() {
        });
    }

    @Nats
    void chatMessageNoArgs();

    boolean checkChatMessage();

    class Example implements ChatMessageService {

        @Override
        public void chatAction(UUID id, UUID playerId, @Nullable Action action) {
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
