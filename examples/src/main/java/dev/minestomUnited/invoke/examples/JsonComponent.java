package dev.minestomUnited.invoke.examples;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

import dev.minestomUnited.invoke.Codec;

@Target(ElementType.PARAMETER)
@Codec(value = TokenService.class, field = "TOKEN_CODEC")
public @interface JsonComponent {

}
