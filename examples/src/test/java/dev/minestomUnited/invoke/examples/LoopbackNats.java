package dev.minestomUnited.invoke.examples;

import java.util.Objects;

import dev.minestomUnited.invoke.runtime.InvokeEnvelopes;
import dev.minestomUnited.invoke.runtime.InvokeRegistry;
import dev.minestomUnited.invoke.runtime.nats.NatsInvoke;
import dev.minestomUnited.invoke.runtime.nats.NatsInvokeClient;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnknownNullability;

final class LoopbackNats extends NatsInvokeClient {

    private final InvokeRegistry registry;
    @UnknownNullability
    String lastSubject;
    @UnknownNullability
    String lastData;

    LoopbackNats(InvokeRegistry registry) {
        super(null);
        this.registry = registry;
    }

    @Override
    public <A extends Record> void call(String subject, @Nullable StructCodec<A> argCodec, @Nullable A args,
        @Nullable Codec<?> returnCodec) {
        this.lastSubject = subject;
        this.lastData =
            argCodec == null ? "none" : InvokeEnvelopes.encodeRecord(argCodec, Objects.requireNonNull(args));
        NatsInvoke.dispatch(subject, lastData.getBytes(), registry);
    }
}
