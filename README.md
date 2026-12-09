# Invoke

Typed JSON RPC for the JVM. You write a plain interface, one argument in and
one value out, and invoke handles the HTTP, the JSON, and the error mapping.
No builders, no hand-built requests, no `JsonObject` in your code.

```java
@InvokeService
public interface ReviewService {
    
    UUID resolveUUID(String username);
}

ReviewServiceClient client = ReviewServiceClient.create("http://localhost:8080");
UUID uuid = client.resolveReview("Webhead1104");
```

## The envelope

Every call is `POST /{ServiceSimpleName}/{methodName}` with the args object as
a flat JSON body, no wrapper. Success returns `{"result":{...}}` (or
`{"result":null}` for void methods). Failure returns
`{"error":{"code":N,"message":"..."}}` with the HTTP status set to the same
code: unknown method is 404, bad args shape is 400, an impl-thrown
`InvokeException` keeps its code, and any other impl crash becomes a 500 with
the message `"internal error"`. Field names stay lowerCamel as written.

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