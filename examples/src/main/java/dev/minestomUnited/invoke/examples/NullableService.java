package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.InvokeService;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

@InvokeService
public interface NullableService {

    record NoteResult(String id, @Nullable String maybeEcho) {

        public static final StructCodec<NoteResult> CODEC = StructCodec.struct(
            "id", Codec.STRING, NoteResult::id,
            "maybeEcho", Codec.STRING.optional(), NoteResult::maybeEcho,
            NoteResult::new);
    }

    NoteResult save(String id, @Nullable String maybe);

    class Example implements NullableService {
        @Override
        public NoteResult save(String id, @Nullable String maybe) {
            return new NoteResult(id, maybe);
        }
    }
}
