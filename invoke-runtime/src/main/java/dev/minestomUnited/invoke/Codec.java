package dev.minestomUnited.invoke;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@Target(ElementType.PARAMETER)
public @interface Codec {

    Class<?> value();

    String field() default "CODEC";
}
