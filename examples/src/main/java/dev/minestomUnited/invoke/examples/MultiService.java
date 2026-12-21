package dev.minestomUnited.invoke.examples;

import java.util.HashMap;
import java.util.Map;

import dev.minestomUnited.invoke.InvokeService;

@InvokeService
public interface MultiService {


    String get(String key);

    boolean put(String key, String value);

    void clear(String prefix);

    class Example implements MultiService {

        private final Map<String, String> store = new HashMap<>();

        @Override
        public String get(String key) {
            return store.getOrDefault(key, "");
        }

        @Override
        public boolean put(String key, String value) {
            return store.put(key, value) != null;
        }

        @Override
        public void clear(String prefix) {
            store.keySet().removeIf(key -> key.startsWith(prefix));
        }
    }
}
