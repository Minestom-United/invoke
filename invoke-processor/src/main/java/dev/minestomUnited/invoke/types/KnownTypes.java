package dev.minestomUnited.invoke.types;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.util.TriState;
import net.minestom.server.codec.Codec.RawValue;
import net.strokkur.jap.code.expression.FieldAccess;
import net.strokkur.jap.code.type.CodeClassType;
import net.strokkur.jap.code.type.CodeTypes;
import org.jetbrains.annotations.Nullable;

public class KnownTypes {

    private static final Map<CodeClassType, FoundCodec> FOUND_CODEC_MAP = Map.ofEntries(
        // Built into CODEC
        Map.entry(CodeTypes.of(RawValue.class), new FoundCodec(InvokeTypes.CODEC, "RAW_VALUE")),
        Map.entry(CodeTypes.of(Boolean.class), new FoundCodec(InvokeTypes.CODEC, "BOOLEAN")),
        Map.entry(CodeTypes.of(TriState.class), new FoundCodec(InvokeTypes.CODEC, "TRI_STATE")),
        Map.entry(CodeTypes.of(Byte.class), new FoundCodec(InvokeTypes.CODEC, "BYTE")),
        Map.entry(CodeTypes.of(Short.class), new FoundCodec(InvokeTypes.CODEC, "SHORT")),
        Map.entry(CodeTypes.of(Integer.class), new FoundCodec(InvokeTypes.CODEC, "INT")),
        Map.entry(CodeTypes.of(Long.class), new FoundCodec(InvokeTypes.CODEC, "LONG")),
        Map.entry(CodeTypes.of(Float.class), new FoundCodec(InvokeTypes.CODEC, "FLOAT")),
        Map.entry(CodeTypes.of(Double.class), new FoundCodec(InvokeTypes.CODEC, "DOUBLE")),
        Map.entry(CodeTypes.of(String.class), new FoundCodec(InvokeTypes.CODEC, "STRING")),
        Map.entry(CodeTypes.of(Key.class), new FoundCodec(InvokeTypes.CODEC, "KEY")),
        Map.entry(CodeTypes.of(byte[].class), new FoundCodec(InvokeTypes.CODEC, "BYTE_ARRAY")),
        Map.entry(CodeTypes.of(int[].class), new FoundCodec(InvokeTypes.CODEC, "INT_ARRAY")),
        Map.entry(CodeTypes.of(long[].class), new FoundCodec(InvokeTypes.CODEC, "LONG_ARRAY")),
        Map.entry(CodeTypes.of(UUID.class), new FoundCodec(InvokeTypes.CODEC, "UUID_STRING")),
        Map.entry(CodeTypes.of(BinaryTag.class), new FoundCodec(InvokeTypes.CODEC, "NBT")),
        Map.entry(CodeTypes.of(CompoundBinaryTag.class), new FoundCodec(InvokeTypes.CODEC, "NBT_COMPOUND")),
        // Common JDK types
        Map.entry(CodeTypes.of(Instant.class), new FoundCodec(InvokeTypes.INVOKE_CODECS, "INSTANT"))
    );

    @Nullable
    public static FoundCodec tryFindCodecField(CodeClassType type) {
        return FOUND_CODEC_MAP.get(type);
    }


    public record FoundCodec(CodeClassType type, String fieldName) {

        public FieldAccess getField() {
            return type.chainField(fieldName);
        }
    }
}
