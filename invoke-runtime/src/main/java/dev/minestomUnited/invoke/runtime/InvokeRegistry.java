package dev.minestomUnited.invoke.runtime;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import dev.minestomUnited.invoke.InvokeService;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

/**
 * In-process service registry and dispatcher. register() reflects over the impl's interfaces and exposes each method at
 * ServiceSimpleName/methodName. dispatch() decodes the flat args object, invokes the impl, and wraps the outcome in a
 * result or error envelope. Registration is all-or-nothing: a bad method rejects the whole register() call and leaves
 * existing routes untouched.
 */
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

    private record Arguments(StructCodec<Record> codec, Method[] accessors) {

        Object[] decode(String body) throws ReflectiveOperationException {
            Record record = InvokeEnvelopes.decodeRecord(codec, body);
            Object[] values = new Object[accessors.length];
            for (int i = 0; i < accessors.length; i++) {
                values[i] = accessors[i].invoke(record);
            }
            return values;
        }
    }

    private record ResultBinding(StructCodec<Record> codec, Constructor<? extends Record> constructor) {

    }

    private record Entry(Object impl, Method method, @Nullable Arguments arguments, @Nullable ResultBinding result) {

    }

    private final Map<String, Entry> routes = new ConcurrentHashMap<>();
    private final String clientSuffix;

    public InvokeRegistry() {
        this("Client");
    }

    public InvokeRegistry(String clientSuffix) {
        this.clientSuffix = Objects.requireNonNull(clientSuffix);
    }

    public void register(Object impl) {
        Objects.requireNonNull(impl, "impl");
        Set<Class<?>> interfaces = new LinkedHashSet<>();
        collectDirectInterfaces(impl.getClass(), interfaces);

        Map<Class<?>, Map<String, Method>> methodsByService = new LinkedHashMap<>();
        for (Class<?> iface : interfaces) {
            Class<?> service = resolveServiceInterface(iface);
            if (!service.isAnnotationPresent(InvokeService.class)) continue;
            Map<String, Method> byName = methodsByService.computeIfAbsent(service, _ -> new HashMap<>());
            for (Method method : iface.getMethods()) {
                if (!Modifier.isAbstract(method.getModifiers())) {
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
        if (methodsByService.isEmpty()) {
            throw new IllegalArgumentException("impl implements no @InvokeService interfaces");
        }
        Map<String, Entry> pending = new HashMap<>();
        for (Map.Entry<Class<?>, Map<String, Method>> serviceMethods : methodsByService.entrySet()) {
            Class<?> service = serviceMethods.getKey();
            for (Method method : serviceMethods.getValue().values()) {
                Entry entry = bind(impl, service, method);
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
     * code, any other impl failure yields 500 with "internal error" (the real message never leaks). Never throws for
     * bad input.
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
        Object[] args;
        try {
            if (bodyJson == null || bodyJson.isBlank()) {
                if (entry.arguments() != null) return error(400, "bad args shape");
                args = new Object[0];
            } else {
                if (entry.arguments() == null) return error(400, "bad args shape");
                args = entry.arguments().decode(bodyJson);
            }
        } catch (RuntimeException e) {
            return error(400, "bad args shape");
        } catch (ReflectiveOperationException e) {
            return error(500, "internal error");
        }

        Object returned;
        try {
            returned = entry.method().invoke(entry.impl(), args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof InvokeException invoke) {
                return error(invoke.code(), invoke.getMessage());
            }
            return error(500, "internal error");
        } catch (Exception e) {
            return error(500, "internal error");
        }
        ResultBinding result = entry.result();
        if (result == null) {
            return new DispatchResult(200, InvokeEnvelopes.encodeVoidResult());
        }
        try {
            // The generated codec decides whether a null value is permitted.
            Record wrapper = result.constructor().newInstance(returned);
            String payload = InvokeEnvelopes.encodeRecord(result.codec(), wrapper);
            return new DispatchResult(200, InvokeEnvelopes.encodeResult(payload));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return error(500, "internal error");
        }
    }

    private static InvokeRegistry.DispatchResult error(int code, String message) {
        return new DispatchResult(code, InvokeEnvelopes.encodeError(code, message));
    }

    private static String routeKey(String service, String method) {
        return service + "/" + method;
    }

    private Entry bind(Object impl, Class<?> service, Method method) {
        String name = method.getName();
        String prefix = service.getPackageName() + "." + service.getSimpleName() + clientSuffix + "$"
            + Character.toUpperCase(name.charAt(0)) + name.substring(1);
        try {
            Arguments arguments = null;
            if (method.getParameterCount() > 0) {
                Class<? extends Record> type = loadRecord(service, prefix + "Args");
                type.getConstructor(method.getParameterTypes());
                Method[] accessors = Arrays.stream(type.getRecordComponents())
                    .map(RecordComponent::getAccessor).toArray(Method[]::new);
                arguments = new Arguments(loadCodec(type), accessors);
            }
            ResultBinding result = null;
            if (method.getReturnType() != void.class) {
                Class<? extends Record> type = loadRecord(service, prefix + "Result");
                result = new ResultBinding(loadCodec(type), type.getConstructor(method.getReturnType()));
            }
            return new Entry(impl, method, arguments, result);
        } catch (ReflectiveOperationException | ClassCastException e) {
            throw new IllegalArgumentException("Cannot bind generated records for " + method, e);
        }
    }

    private static Class<? extends Record> loadRecord(Class<?> service, String name) throws ClassNotFoundException {
        return Class.forName(name, true, service.getClassLoader()).asSubclass(Record.class);
    }

    @SuppressWarnings("unchecked")
    private static StructCodec<Record> loadCodec(Class<?> type) throws ReflectiveOperationException {
        if (type.getField("CODEC").get(null) instanceof StructCodec<?> codec) {
            return (StructCodec<Record>) codec;
        }
        throw new IllegalArgumentException("Missing StructCodec on " + type.getName());
    }

    private static void collectDirectInterfaces(@Nullable Class<?> type, Set<Class<?>> into) {
        if (type == null || type == Object.class) {
            return;
        }
        into.addAll(Arrays.asList(type.getInterfaces()));
        collectDirectInterfaces(type.getSuperclass(), into);
    }

    /**
     * Maps a generated {@code <Service>Client.NotifyListener} back to {@code <Service>} so routes and codec lookups use
     * the service name. Anything else resolves to itself.
     */
    private static Class<?> resolveServiceInterface(Class<?> iface) {
        if (!iface.getSimpleName().equals("NotifyListener")) {
            return iface;
        }
        Class<?>[] parents = iface.getInterfaces();
        return iface.getEnclosingClass() != null && parents.length == 1 ? parents[0] : iface;
    }
}
