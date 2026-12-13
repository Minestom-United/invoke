package dev.minestomUnited.invoke.examples;

import dev.minestomUnited.invoke.InvokeService;
import net.minestom.server.codec.Codec;

@InvokeService
public interface TokenService {

    record Token(String value) {

    }

    Codec<Token> TOKEN_CODEC = Codec.STRING.transform(
        value -> new Token(value.substring("token:".length())),
        token -> "token:" + token.value());

    String echo(@JsonComponent Token token);

    class Example implements TokenService {

        @Override
        public String echo(Token token) {
            return token.value();
        }
    }
}
