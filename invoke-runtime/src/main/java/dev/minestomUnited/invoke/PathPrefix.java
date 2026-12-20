package dev.minestomUnited.invoke;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * Prefixes the service and method name. Both dots and slashes separate segments. HTTP paths use slashes and NATS
 * subjects use dots. A method prefix replaces the service prefix. An empty method prefix clears it.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface PathPrefix {

    String value();
}
