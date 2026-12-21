package dev.minestomUnited.invoke.examples;

import java.util.HashSet;
import java.util.Set;

import dev.minestomUnited.invoke.InvokeService;

@InvokeService
public interface VoidService {

    void ping(String id);

    void pingNoArgs();

    class Example implements VoidService {

        private final Set<String> seen = new HashSet<>();

        @Override
        public void ping(String id) {
            seen.add(id);
        }

        @Override
        public void pingNoArgs() {
        }

        public boolean seen(String id) {
            return seen.contains(id);
        }
    }
}
