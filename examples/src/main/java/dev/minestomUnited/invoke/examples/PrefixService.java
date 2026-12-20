package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Nats;
import dev.minestomUnited.invoke.PathPrefix;

@InvokeService
@PathPrefix("/api.v2/")
public interface PrefixService {

    String echo(String value);

    @Nats
    void publish(String value);

    @PathPrefix("admin.status")
    boolean ready();

    @Nats
    @PathPrefix("")
    void reset();
}
