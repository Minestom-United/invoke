package dev.minestomUnited.invoke.runtime.nats;

import dev.minestomUnited.invoke.runtime.InvokeRegistry;

public class NatsInvoke {

    public static void dispatch(String subject, byte[] bytes, InvokeRegistry registry) {
        String data = new String(bytes);
        String[] parts = subject.split("\\.");

        registry.dispatch(parts[parts.length - 2], parts[parts.length - 1], data.equals("none") ? null : data);
    }
}
