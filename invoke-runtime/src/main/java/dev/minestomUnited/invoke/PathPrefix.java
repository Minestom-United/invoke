package dev.minestomUnited.invoke;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * If it is a NATS method, it will convert the "/" to a "." and vise versa
 */
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface PathPrefix {

    String value();
}
