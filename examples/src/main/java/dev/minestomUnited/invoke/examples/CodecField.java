package dev.minestomUnited.invoke.examples;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@Target(ElementType.PARAMETER)
public @interface CodecField {

    Class<?> value();

    String codecFieldName() default "CODEC";
}
