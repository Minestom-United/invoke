package dev.minestomUnited.invoke.examples;

import java.util.Map;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.runtime.InvokeException;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;

@InvokeService
public interface LookupService {

    record ItemResult(String id, String label) {

        public static final StructCodec<ItemResult> CODEC = StructCodec.struct(
            "id", Codec.STRING, ItemResult::id,
            "label", Codec.STRING, ItemResult::label,
            ItemResult::new);
    }

    ItemResult lookup(String id);

    void delete();

    class Example implements LookupService {

        private final Map<String, String> items;

        public Example(Map<String, String> items) {
            this.items = Map.copyOf(items);
        }

        @Override
        public ItemResult lookup(String id) {
            String label = items.get(id);
            if (label == null) {
                throw new InvokeException(404, "item not found: " + id);
            }
            return new ItemResult(id, label);
        }

        @Override
        public void delete() {

        }
    }
}
