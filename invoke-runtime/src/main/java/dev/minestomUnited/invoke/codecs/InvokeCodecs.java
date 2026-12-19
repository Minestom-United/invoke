package dev.minestomUnited.invoke.codecs;

import java.time.Instant;

import net.minestom.server.codec.Codec;

@SuppressWarnings("unused")
public class InvokeCodecs {

    public static final Codec<Instant> INSTANT = Codec.STRING.transform(Instant::parse, Instant::toString);

    private InvokeCodecs() {
    }
}
