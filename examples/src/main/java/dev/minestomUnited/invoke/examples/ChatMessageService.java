package dev.minestomUnited.invoke.examples;

import java.time.Instant;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Nats;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;

@InvokeService
public interface ChatMessageService {

    record ChatMessageArgs(String user, String message, Instant sentTime) {

        public static final StructCodec<ChatMessageArgs> CODEC = StructCodec.struct(
            "user", Codec.STRING, ChatMessageArgs::user,
            "message", Codec.STRING, ChatMessageArgs::message,
            "sent_time", Codec.STRING.transform(Instant::parse, Instant::toString), ChatMessageArgs::sentTime,
            ChatMessageArgs::new
        );
    }

    @Nats
    void chatMessage(ChatMessageArgs args);

    @Nats
    void chatMessageNoArgs();

    void checkChatMessage();

    class Example implements ChatMessageService {

        @Override
        public void chatMessage(ChatMessageArgs args) {
        }

        @Override
        public void chatMessageNoArgs() {
        }

        @Override
        public void checkChatMessage() {
        }
    }
}
