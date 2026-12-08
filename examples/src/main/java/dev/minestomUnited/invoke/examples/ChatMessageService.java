package dev.minestomUnited.invoke.examples;

import java.util.UUID;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Nats;
import net.minestom.server.codec.StructCodec;

@InvokeService
public interface ChatMessageService {

    @Nats
    boolean chatAction(
        UUID id,
        UUID playerId,
        Action action
    );

    interface Action {

        StructCodec<Action> CODEC = StructCodec.struct(new Action() {
        });
    }

    @Nats
    void chatMessageNoArgs();

    void checkChatMessage();

    class Example implements ChatMessageService {

        @Override
        public boolean chatAction(UUID id, UUID playerId, Action action) {
            return false;
        }

        @Override
        public void chatMessageNoArgs() {
        }

        @Override
        public void checkChatMessage() {
        }
    }
}
