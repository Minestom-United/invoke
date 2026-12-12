package dev.minestomUnited.invoke.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minestom.server.codec.Result;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;
import org.jetbrains.annotations.Nullable;

/**
 * In-process service registry and dispatcher. register() reflects over the impl's interfaces and exposes each method at
 * ServiceSimpleName/methodName. dispatch() decodes the flat args object, invokes the impl, and wraps the outcome in a
 * result or error envelope. Registration is all-or-nothing: a bad method rejects the whole register() call and leaves
 * existing routes untouched.
 */
@SuppressWarnings("unchecked")
public final class InvokeRegistry {

    /**
     * Outcome of one dispatch: an HTTP-style status plus the full response body. Status mirrors the envelope inside, so
     * 200 always pairs with a result body and anything else pairs with an error body.
     *
     * @param status HTTP-style status code (200, 400, 404, or 500)
     * @param body   the complete JSON response body, never null
     */
    public record DispatchResult(int status, String body) {

        public DispatchResult {
            Objects.requireNonNull(body, "body");
        }
    }

    private record Entry(
        Object impl,
        Method method,
        @Nullable StructCodec<Record> argCodec,
        @Nullable StructCodec<Record> resultCodec,
        boolean returnsVoid,
        boolean hasArgs
    ) {

    }

    private final Map<String, Entry> routes = new ConcurrentHashMap<>();

    /**
     * Exposes every service method found on the impl's interfaces. Rejects the whole call with IllegalArgumentException
     * on overloaded names, zero or multiple parameters, non-record args, non-record non-void returns, or a missing
     * static CODEC field. Interfaces inherited through superclasses count. Default methods are skipped: they are not
     * implemented by this impl (e.g. the non-@Nats stubs on a generated NotifyListener). A generated
     * {@code <Service>Client.NotifyListener} resolves back to {@code <Service>} for route and codec naming.
     *
     * @param impl the service implementation, must implement at least one interface
     * @throws IllegalArgumentException if any method breaks the service contract
     */
    public void register(Object impl) {
        Objects.requireNonNull(impl, "impl");
        Set<Class<?>> interfaces = new LinkedHashSet<>();
        collectDirectInterfaces(impl.getClass(), interfaces);
        if (interfaces.isEmpty()) {
            throw new IllegalArgumentException("impl implements no interfaces");
        }
        Map<Class<?>, Map<String, Method>> methodsByService = new LinkedHashMap<>();
        for (Class<?> iface : interfaces) {
            Class<?> service = resolveServiceInterface(iface);
            Map<String, Method> byName = methodsByService.computeIfAbsent(service, _ -> new HashMap<>());
            for (Method method : iface.getMethods()) {
                if (method.getDeclaringClass() == Object.class) {
                    continue;
                }
                if (method.isDefault()) {
                    continue;
                }
                Method existing = byName.get(method.getName());
                if (existing != null) {
                    // the same inherited method seen through another interface
                    if (Arrays.equals(existing.getParameterTypes(), method.getParameterTypes())) {
                        continue;
                    }
                    throw new IllegalArgumentException(
                        "overloaded method not allowed: " + service.getSimpleName() + "/" + method.getName());
                }
                byName.put(method.getName(), method);
            }
        }
        Map<String, Entry> pending = new HashMap<>();
        for (Map.Entry<Class<?>, Map<String, Method>> serviceMethods : methodsByService.entrySet()) {
            Class<?> service = serviceMethods.getKey();
            for (Method method : serviceMethods.getValue().values()) {
                boolean hasArgs = method.getParameterCount() > 0;

                StructCodec<Record> argCodec = hasArgs ? argCodec(service, method.getName()) : null;
                Entry entry = new Entry(
                    impl,
                    method,
                    argCodec,
                    resultCodec(service, method),
                    method.getReturnType() == void.class,
                    hasArgs
                );
                String key = routeKey(service.getSimpleName(), method.getName());
                if (pending.containsKey(key)) {
                    throw new IllegalArgumentException("duplicate route: " + key);
                }
                pending.put(key, entry);
            }
        }
        routes.putAll(pending);
    }

    /**
     * Runs one call: unknown routes yield 404, undecodable args yield 400, an impl-thrown InvokeException keeps its
     * code, any other impl failure yields 500 with "internal error" (the real message never leaks). A null return from
     * a non-void method is also a 500. Never throws for bad input.
     *
     * @param service  the service simple name, as in the route path
     * @param method   the method name, as in the route path
     * @param bodyJson the flat args object, no envelope wrapper
     * @return status plus the full envelope body
     */
    public DispatchResult dispatch(String service, String method, @Nullable String bodyJson) {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(method, "method");

        Entry entry = routes.get(routeKey(service, method));
        if (entry == null) {
            return error(404, "unknown method: " + service + "/" + method);
        }
        List<Object> args = new ArrayList<>();
        if (bodyJson != null) {
            try {
                JsonElement element = JsonParser.parseString(bodyJson);
                assert entry.argCodec() != null;
                Result<Record> decoded = entry.argCodec().decode(Transcoder.JSON, element);
                if (decoded instanceof Result.Ok<Record>(Record value)) {
                    for (Field field : value.getClass().getDeclaredFields()) {
                        if (Modifier.isStatic(field.getModifiers())) continue;
                        field.setAccessible(true);
                        args.add(field.get(value));
                    }
                } else {
                    return error(400, "bad args shape");
                }
            } catch (Exception e) {
                return error(400, "bad args shape");
            }
        }
        Object returned;
        try {
            returned = bodyJson == null ? entry.method.invoke(entry.impl) :
                entry.method().invoke(entry.impl(), args.toArray());
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof InvokeException invoke) {
                return error(invoke.code(), invoke.getMessage());
            }
            return error(500, "internal error");
        } catch (Exception e) {
            return error(500, "internal error");
        }
        if (entry.returnsVoid()) {
            return new DispatchResult(200, InvokeEnvelopes.encodeVoidResult());
        }
        if (returned == null) {
            return error(500, "internal error");
        }

        try {
            Class<?> record = entry.impl.getClass().getInterfaces()[0];
            if (record == Object.class) {
                record = entry.impl.getClass();
            }
            returned = getResultRecord(record, method).getDeclaredConstructors()[0].newInstance(returned);
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException(e);
        }

        assert entry.resultCodec() != null;
        Result<JsonElement> encoded = entry.resultCodec().encode(Transcoder.JSON, (Record) returned);
        if (encoded instanceof Result.Ok<JsonElement>(JsonElement value)) {
            return new DispatchResult(200, InvokeEnvelopes.encodeResult(value.toString()));
        }
        return error(500, "internal error");
    }

    private static InvokeRegistry.DispatchResult error(int code, String message) {
        return new DispatchResult(code, InvokeEnvelopes.encodeError(code, message));
    }

    private static Class<Record> getResultRecord(Class<?> service, String method) {
        try {
            String subClass = Character.toUpperCase(method.charAt(0)) + method.substring(1);

            return (Class<Record>) Class.forName(
                service.getPackageName() + "." + service.getSimpleName() + "Client$" + subClass + "Result");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    private static String routeKey(String service, String method) {
        return service + "/" + method;
    }

    @SuppressWarnings("unchecked")
    private static StructCodec<Record> argCodec(Class<?> serviceClass, String methodName) {
        try {
            String subClass = Character.toUpperCase(methodName.charAt(0)) + methodName.substring(1);
            Class<? extends Record> clazz = (Class<? extends Record>) Class.forName(
                serviceClass.getPackageName() + "." + serviceClass.getSimpleName() + "Client$" + subClass + "Args");

            return loadCodec(clazz);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Nullable
    private static StructCodec<Record> resultCodec(Class<?> serviceClass, Method method) {
        if (method.getReturnType() == void.class) {
            return null;
        }
        return loadCodec(getResultRecord(serviceClass, method.getName()));
    }

    private static <T> StructCodec<T> loadCodec(Class<?> type) {
        try {
            Field field = type.getDeclaredField("CODEC");
            field.setAccessible(true);
            return (StructCodec<T>) field.get(null);
        } catch (IllegalAccessException | NoSuchFieldException e) {
            throw new RuntimeException("Error at " + type.getName(), e);
        }
    }

    private static void collectDirectInterfaces(@Nullable Class<?> type, Set<Class<?>> into) {
        if (type == null || type == Object.class) {
            return;
        }
        into.addAll(Arrays.asList(type.getInterfaces()));
        collectDirectInterfaces(type.getSuperclass(), into);
    }

    /**
     * Maps a generated {@code <Service>Client.NotifyListener} back to {@code <Service>} so routes and codec
     * lookups use the service name. Anything else resolves to itself.
     */
    private static Class<?> resolveServiceInterface(Class<?> iface) {
        if (!iface.getSimpleName().equals("NotifyListener")) {
            return iface;
        }
        Class<?> enclosing = iface.getEnclosingClass();
        if (enclosing == null || !enclosing.getSimpleName().endsWith("Client")) {
            return iface;
        }
        String serviceName = enclosing.getSimpleName().substring(0,
            enclosing.getSimpleName().length() - "Client".length());
        try {
            Class<?> service = Class.forName(iface.getPackageName() + "." + serviceName);
            return service.isInterface() ? service : iface;
        } catch (ClassNotFoundException e) {
            return iface;
        }
    }
}
