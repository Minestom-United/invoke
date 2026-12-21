package dev.minestomUnited.invoke.runtime.nats;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import dev.minestomUnited.invoke.runtime.InvokeEnvelopes;
import io.nats.client.Connection;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

public class NatsInvokeClient {

    @Nullable
    private final Connection connection;

    public NatsInvokeClient(@Nullable Connection connection) {
        this.connection = connection;
    }

    public void call(String subject) {
        call(subject, null, null, null);
    }

    public <A extends Record> void call(String subject, @Nullable StructCodec<A> argCodec, @Nullable A args,
        @Nullable Codec<?> returnCodec) {
        String data = argCodec == null ? "none" : InvokeEnvelopes.encodeRecord(argCodec, Objects.requireNonNull(args));

        if (connection != null) {
            connection.publish(subject, data.getBytes(StandardCharsets.UTF_8));
        }
    }
}
