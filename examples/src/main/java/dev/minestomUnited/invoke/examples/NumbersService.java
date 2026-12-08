package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.InvokeService;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;

@InvokeService
public interface NumbersService {

    record MeasureResult(long projected, boolean healthy) {

        public static final StructCodec<MeasureResult> CODEC = StructCodec.struct(
            "projected", Codec.LONG, MeasureResult::projected,
            "healthy", Codec.BOOLEAN, MeasureResult::healthy,
            MeasureResult::new);
    }

    MeasureResult measure(int count, long total, double ratio, boolean ok);

    class Example implements NumbersService {

        @Override
        public MeasureResult measure(int count, long total, double ratio, boolean ok) {
            long projected = total + (long) (count * ratio);
            return new MeasureResult(projected, ok && projected > 0);
        }
    }
}
