package dev.minestomUnited.invoke.examples;

import java.util.List;
import java.util.Map;

import dev.minestomUnited.invoke.InvokeService;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;

@InvokeService
public interface CollectionService {

    record BagResult(int total, double mean) {

        public static final StructCodec<BagResult> CODEC = StructCodec.struct(
            "total", Codec.INT, BagResult::total,
            "mean", Codec.DOUBLE, BagResult::mean,
            BagResult::new);
    }

    BagResult summarize(List<String> items, List<Double> scores, Map<String, Integer> counts);

    class Example implements CollectionService {

        @Override
        public BagResult summarize(List<String> items, List<Double> scores, Map<String, Integer> counts) {
            int total = items.size() + counts.size();
            double mean = scores.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            return new BagResult(total, mean);
        }
    }
}
