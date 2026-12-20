# Invoke

Typed JSON RPC for the JVM. You write a plain interface, zero or more arguments in and
a value or void out, and invoke handles the HTTP, the JSON, and the error mapping.
No builders, no hand-built requests, no `JsonObject` in your code.

```java
@InvokeService
public interface ReviewService {

    UUID resolveUUID(String username);
}

ReviewServiceClient client = ReviewServiceClient.create("http://localhost:8080");
UUID uuid = client.resolveUUID("Webhead1104");
```

## The envelope

HTTP clients send `POST /{ServiceSimpleName}/{methodName}` with a flat JSON
object keyed by parameter name or `@Name`. Calls without arguments send no body.
A value returns as `{"result":{"value":42}}`, a nullable null as `{"result":{}}`,
and a void result as `{"result":null}`.

Failures return `{"error":{"code":404,"message":"..."}}` with the same HTTP status.
Unknown routes return 404, invalid arguments return 400, and unexpected service
failures return 500. An `InvokeException` preserves its code and message.

Register implementations with `registry.register(impl)`. The registry loads each
method's generated records from the service client. If you set `clientSuffix`
in Gradle, pass the same suffix to `new InvokeRegistry(suffix)`.

Void methods marked `@Nats` publish to `ServiceSimpleName.methodName`. Pass the
subject and payload to `NatsInvoke.dispatch(subject, bytes, registry)`. For a
mixed HTTP and NATS service, implement the generated client's `NotifyListener`
to register only notification handlers. `@PathPrefix` can prefix either transport.

## Setup

Requires Java 25.

`build.gradle.kts`:

```kotlin
plugins {
    java
    id("dev.minestom-united.invoke") version "<version>"

}

repositories {
    mavenCentral()
}

dependencies {
    implementation("dev.minestom-united:invoke-runtime:<version>")
}
```