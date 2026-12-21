package dev.minestomUnited.invoke.types;

import net.strokkur.jap.code.type.CodeClassType;
import net.strokkur.jap.code.type.CodeTypes;

public class InvokeTypes {

    public static final CodeClassType INVOKE_HTTP = CodeTypes.of("dev.minestomUnited.invoke.runtime.InvokeHttp");
    public static final CodeClassType INVOKE_CLIENT = CodeTypes.of("dev.minestomUnited.invoke.runtime.InvokeClient");
    public static final CodeClassType NATS_INVOKE_CLIENT = CodeTypes.of(
        "dev.minestomUnited.invoke.runtime.nats.NatsInvokeClient");
    public static final CodeClassType INVOKE_CODECS = CodeTypes.of("dev.minestomUnited.invoke.codecs.InvokeCodecs");
    public static final CodeClassType STRUCT_CODEC = CodeTypes.of("net.minestom.server.codec.StructCodec");
    public static final CodeClassType CODEC = CodeTypes.of("net.minestom.server.codec.Codec");
    public static final CodeClassType NATS_CONNECTION = CodeTypes.of("io.nats.client.Connection");
    public static final CodeClassType JETBRAINS_NULLABLE = CodeTypes.of("org.jetbrains.annotations.Nullable");
    public static final CodeClassType JSPECIFY_NULLABLE = CodeTypes.of("org.jspecify.annotations.Nullable");
}
