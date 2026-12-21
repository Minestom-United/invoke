package dev.minestomUnited.invoke.runtime;

import java.util.Objects;

import dev.minestomUnited.invoke.runtime.InvokeEnvelopes.Envelope;
import dev.minestomUnited.invoke.runtime.InvokeHttp.Response;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

public record InvokeClient(String baseUrl, InvokeHttp http) {

    public InvokeClient {
        baseUrl = stripTrailingSlash(Objects.requireNonNull(baseUrl, "baseUrl"));
        Objects.requireNonNull(http, "http");
    }

    private static String stripTrailingSlash(String baseUrl) {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Nullable
    public <A extends Record, R> R call(String path, @Nullable StructCodec<A> argCodec, @Nullable A args,
        @Nullable Codec<R> resultCodec) {
        Envelope envelope = callShared(path, argCodec, args).envelope();
        String payload = ((Envelope.Result) envelope).payloadJson();
        if (resultCodec == null) {
            return null;
        }
        try {
            return InvokeEnvelopes.decodeRecord(resultCodec, payload);
        } catch (RuntimeException e) {
            throw new InvokeException(500, "invoke: failed to decode result for " + path, e);
        }
    }

    @Nullable
    public <R> R call(String path, @Nullable StructCodec<R> resultCodec) {
        return call(path, null, null, resultCodec);
    }

    public void call(String path) {
        call(path, null, null);
    }

    public <A extends Record> void call(String path, @Nullable StructCodec<A> argCodec, @Nullable A args) {
        callShared(path, argCodec, args);
    }

    public <A extends Record> SharedResponse callShared(String path, @Nullable StructCodec<A> argCodec,
        @Nullable A args) {
        Response response;
        if (argCodec != null && args != null) {
            String body = InvokeEnvelopes.encodeRecord(argCodec, args);
            response = http().post(baseUrl() + path, body);
        } else {
            response = http.post(baseUrl + path, null);
        }
        Envelope envelope = InvokeEnvelopes.decode(response.body());
        if (envelope instanceof Envelope.Error(int code, String message)) throw new InvokeException(code, message);
        return new SharedResponse(response, envelope);
    }

    public record SharedResponse(Response response, Envelope envelope) {

    }
}
