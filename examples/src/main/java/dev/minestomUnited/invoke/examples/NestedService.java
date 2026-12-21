package dev.minestomUnited.invoke.examples;

import java.util.List;

import dev.minestomUnited.invoke.InvokeService;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;

@InvokeService
public interface NestedService {

    record Turn(String speaker, double start, double end) {

        public static final StructCodec<Turn> CODEC = StructCodec.struct(
            "speaker", Codec.STRING, Turn::speaker,
            "start", Codec.DOUBLE, Turn::start,
            "end", Codec.DOUBLE, Turn::end,
            Turn::new);
    }

    String describe(Turn turn, List<String> tags);

    class Example implements NestedService {

        @Override
        public String describe(Turn turn, List<String> tags) {
            return turn.speaker() + " " + turn.start() + "-" + turn.end() + " " + String.join(",", tags);
        }
    }
}
