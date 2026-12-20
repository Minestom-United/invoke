package dev.minestomUnited.invoke.runtime.nats;

import java.nio.charset.StandardCharsets;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;

public class NatsInvoke {

    public static void dispatch(String subject, byte[] bytes, InvokeRegistry registry) {
        String[] parts = subject.split("\\.", -1);
        if (parts.length < 2) {
            throw new IllegalArgumentException("Expected a NATS subject ending in service.method");
        }
        for (String part : parts) {
            if (part.isEmpty() || part.chars().anyMatch(Character::isWhitespace)) {
                throw new IllegalArgumentException("Invalid NATS subject token");
            }
        }
        String data = new String(bytes, StandardCharsets.UTF_8);
        registry.dispatch(parts[parts.length - 2], parts[parts.length - 1], data.equals("none") ? null : data);
    }
}
