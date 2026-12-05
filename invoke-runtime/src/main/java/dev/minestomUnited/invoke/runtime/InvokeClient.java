package dev.minestomUnited.invoke.runtime;

import java.util.Objects;

import dev.minestomUnited.invoke.runtime.InvokeEnvelopes.Envelope;
import dev.minestomUnited.invoke.runtime.InvokeHttp.Response;
import net.minestom.server.codec.StructCodec;

public record InvokeClient(String baseUrl, InvokeHttp http) {

    public InvokeClient {
        baseUrl = stripTrailingSlash(Objects.requireNonNull(baseUrl, "baseUrl"));
        Objects.requireNonNull(http, "http");
    }

    private static String stripTrailingSlash(String baseUrl) {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public <A extends Record, R extends Record> R call(String path, StructCodec<A> argCodec, A args,
        StructCodec<R> resultCodec) {
        SharedResponse response = callShared(path, argCodec, args);
        Envelope envelope = response.envelope();

        if (envelope instanceof Envelope.Error(int code, String message)) throw new InvokeException(code, message);
        String payload = ((Envelope.Result) envelope).payloadJson();
        if ("null".equals(payload))
            throw new InvokeException(500, "invoke: null result for " + path);
        try {
            return InvokeEnvelopes.decodeRecord(resultCodec, payload);
        } catch (InvokeException e) {
            throw new InvokeException(500, "invoke: failed to decode result for " + path);
        }
    }

    public <A extends Record> void call(String path, StructCodec<A> argCodec, A args) {
        callShared(path, argCodec, args);
    }

    public <A extends Record> SharedResponse callShared(String path, StructCodec<A> argCodec, A args) {
        String body = InvokeEnvelopes.encodeRecord(argCodec, args);
        Response response = http().post(baseUrl() + path, body);
        Envelope envelope = InvokeEnvelopes.decode(response.body());
        if (envelope instanceof Envelope.Error(int code, String message)) throw new InvokeException(code, message);
        return new SharedResponse(response, envelope);
    }

    public record SharedResponse(Response response, Envelope envelope) {

    }
}
