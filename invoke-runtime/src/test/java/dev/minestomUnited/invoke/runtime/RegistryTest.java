package dev.minestomUnited.invoke.runtime;

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistryTest {

    static class Reviews implements ReviewService {

        @Override
        public String resolveReview(String reviewId, String personId) {
            if (reviewId.equals("rv_missing")) {
                throw new InvokeException(404, "review not found");
            }
            if (reviewId.equals("rv_boom")) {
                throw new IllegalStateException("db connection pool exhausted");
            }
            return "ok:" + personId;
        }

        @Override
        public void pingReview(String reviewId, String personId) {
        }
    }

    private static InvokeRegistry registry() {
        InvokeRegistry registry = new InvokeRegistry("Stub");
        registry.register(new Reviews());
        return registry;
    }

    @Test
    void successDispatchIs200WithResultEnvelope() {
        InvokeRegistry.DispatchResult out = registry().dispatch(
            "ReviewService", "resolveReview", "{\"reviewId\":\"rv_abc\",\"personId\":\"p_80af\"}");
        assertEquals(200, out.status());
        assertEquals("{\"result\":{\"value\":\"ok:p_80af\"}}", out.body());
    }

    @Test
    void voidDispatchIs200WithNullResult() {
        InvokeRegistry.DispatchResult out = registry().dispatch(
            "ReviewService", "pingReview", "{\"reviewId\":\"rv_abc\",\"personId\":\"p_80af\"}");
        assertEquals(200, out.status());
        assertEquals("{\"result\":null}", out.body());
    }

    @Test
    void invokeExceptionPassesCodeThrough() {
        InvokeRegistry.DispatchResult out = registry().dispatch(
            "ReviewService", "resolveReview", "{\"reviewId\":\"rv_missing\",\"personId\":\"p_80af\"}");
        assertEquals(404, out.status());
        assertEquals("{\"error\":{\"code\":404,\"message\":\"review not found\"}}", out.body());
    }

    @Test
    void unexpectedExceptionMapsTo500WithoutLeak() {
        InvokeRegistry.DispatchResult out = registry().dispatch(
            "ReviewService", "resolveReview", "{\"reviewId\":\"rv_boom\",\"personId\":\"p_80af\"}");
        assertEquals(500, out.status());
        assertEquals("{\"error\":{\"code\":500,\"message\":\"internal error\"}}", out.body());
        assertFalse(out.body().contains("db connection pool"));
    }

    @Test
    void unknownMethodMapsTo404() {
        InvokeRegistry.DispatchResult out =
            registry().dispatch("ReviewService", "nope", "{}");
        assertEquals(404, out.status());
        InvokeEnvelopes.Envelope decoded = InvokeEnvelopes.decode(out.body());
        assertTrue(decoded instanceof InvokeEnvelopes.Envelope.Error error && error.code() == 404);
    }

    @Test
    void unknownServiceMapsTo404() {
        InvokeRegistry.DispatchResult out = registry().dispatch("NopeService", "go", "{}");
        assertEquals(404, out.status());
    }

    @Test
    void badArgsShapeMapsTo400() {
        @Nullable String[] bad = {"{}", "{\"reviewId\":\"rv_abc\"}",
            "{\"reviewId\":[\"rv_abc\"],\"personId\":\"p_80af\"}",
            "{\"reviewId\":{\"id\":\"rv_abc\"},\"personId\":\"p_80af\"}",
            null, "", "not json", "[1,2]", "null"};
        for (String body : bad) {
            InvokeRegistry.DispatchResult out =
                registry().dispatch("ReviewService", "resolveReview", body);
            assertEquals(400, out.status(), "body: " + body);
            InvokeEnvelopes.Envelope decoded = InvokeEnvelopes.decode(out.body());
            assertTrue(decoded instanceof InvokeEnvelopes.Envelope.Error error && error.code() == 400,
                "body: " + body);
        }
    }

    @Test
    void nullReturnForRequiredResultMapsTo500() {
        InvokeRegistry registry = new InvokeRegistry("Stub");
        registry.register(new ReviewService() {
            @Override
            public String resolveReview(String reviewId, String personId) {
                //noinspection DataFlowIssue
                return null;
            }

            @Override
            public void pingReview(String reviewId, String personId) {
            }
        });
        InvokeRegistry.DispatchResult out = registry.dispatch(
            "ReviewService", "resolveReview", "{\"reviewId\":\"rv_abc\",\"personId\":\"p_80af\"}");
        assertEquals(500, out.status());
    }
}
