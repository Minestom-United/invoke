package dev.minestomUnited.invoke.plugin;

import org.gradle.api.provider.Property;

/**
 * The `invoke { }` block in a consuming build. clientSuffix renames the clients when the default "Client" clashes with
 * an existing class.
 */

public abstract class InvokeExtension {

    /**
     * Suffix appended to the service name for the client name. "Client" by default.
     */
    public abstract Property<String> getClientSuffix();
}
