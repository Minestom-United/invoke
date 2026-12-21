package dev.minestomUnited.invoke;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * This means it will be broadcast through NATS to all listening
 */
@Target(ElementType.METHOD)
public @interface Nats {

}
