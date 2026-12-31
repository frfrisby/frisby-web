# frisby-web

[![CI](https://github.com/frfrisby/frisby-web/actions/workflows/ci.yml/badge.svg)](https://github.com/frfrisby/frisby-web/actions/workflows/ci.yml)
[![CodeQL](https://github.com/frfrisby/frisby-web/actions/workflows/codeql.yml/badge.svg)](https://github.com/frfrisby/frisby-web/actions/workflows/codeql.yml)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=frfrisby_frisby-web&metric=alert_status)](https://sonarcloud.io/project/overview?id=frfrisby_frisby-web)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=frfrisby_frisby-web&metric=coverage)](https://sonarcloud.io/project/overview?id=frfrisby_frisby-web)
[![Maven Central](https://img.shields.io/maven-central/v/software.frisby.web/bom)](https://central.sonatype.com/artifact/software.frisby.web/bom)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A lightweight, production-ready Java library for building HTTP clients and embedded HTTP
servers.  The HTTP client depends only on the JDK — no external libraries required.  The
embedded server is built on JAX-RS (Jersey + Jetty), giving you a mature, spec-compliant
foundation without Spring Boot's weight.  Both modules let you bring your own serializer,
plug in your own metrics backend, and take only the modules you actually use.  First-class
SSE support is available for both client and server use cases via dedicated modules.

---

## Modules

| Artifact                 | Purpose                                                                     |
|--------------------------|-----------------------------------------------------------------------------|
| `serial`                 | `JsonSerializer` and `GenericType` interfaces — shared by client and server |
| `client`                 | HTTP client built on JDK `java.net.http.HttpClient`                         |
| `client-sse`             | Typed SSE listener with reconnect, replay, and backpressure handling        |
| `basic-security`         | Client-side HTTP Basic Auth and Bearer Token providers                      |
| `oauth2-security`        | Client-side OAuth 2.0 client-credentials provider                           |
| `server`                 | Embedded HTTP server (Jersey 3.x + Jetty 12)                                |
| `server-sse`             | Server-side SSE emitters and event builders                                 |
| `server-basic-security`  | Server-side Basic Auth authentication                                       |
| `server-oauth2-security` | Server-side Bearer Token authentication                                     |
| `jackson-serializer`     | Jackson-backed `JsonSerializer` with sensible defaults                      |
| `client-test-support`    | Fakes for `Client` and its verb specs — unit test client code with no HTTP call, no mocking framework |

---

## Requirements

- Java 17+
- Maven 3.6.3+

---

## Maven Setup

Import the BOM in your project's `dependencyManagement` section, then declare dependencies
without a version.  Replace `LATEST_VERSION` with the version shown in the Maven Central
badge above:

```xml
<!-- dependencyManagement -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>bom</artifactId>
    <version>LATEST_VERSION</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

```xml
<!-- HTTP Client -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client</artifactId>
</dependency>

<!-- Typed SSE client listener -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client-sse</artifactId>
</dependency>

<!-- Client Basic Auth / Bearer Token authentication -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>basic-security</artifactId>
</dependency>

<!-- Client OAuth 2.0 client-credentials authentication -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>oauth2-security</artifactId>
</dependency>

<!-- Embedded Server -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>server</artifactId>
</dependency>

<!-- Server-side SSE support -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>server-sse</artifactId>
</dependency>

<!-- Server Basic Auth / Bearer Token authentication -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>server-basic-security</artifactId>
</dependency>

<!-- Server OAuth 2.0 Bearer Token authentication -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>server-oauth2-security</artifactId>
</dependency>

<!-- Jackson serializer — usable with both client and server -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>jackson-serializer</artifactId>
</dependency>

<!-- Unit test support for Client — no real HTTP call, no mocking framework -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client-test-support</artifactId>
    <scope>test</scope>
</dependency>
```

---

## Quick Start — HTTP Client

```java
import software.frisby.web.client.Client;
import software.frisby.web.client.Configuration;
import software.frisby.web.serial.GenericType;
import software.frisby.web.serial.jackson.JacksonSerializer;

// One client instance per target service — reuse for the lifetime of the application
Client client = Client.builder()
        .configuration(c -> c
                .uri(URI.create("https://api.example.com"))
                .connectTimeout(Duration.ofSeconds(5))
                .readTimeout(Duration.ofSeconds(30))
                .serializer(JacksonSerializer.builder().build()))
        .build();

// GET — typed response
User user = client.get()
        .path("/users/{id}", "id", userId)
        .send(User.class)
        .body();

// GET — generic collection
List<Order> orders = client.get()
        .path("/orders")
        .send(new GenericType<List<Order>>() {})
        .body();

// POST — JSON body, typed response
Order order = client.post()
        .path("/orders")
        .body(new CreateOrderRequest(userId, items))
        .send(Order.class)
        .body();

// DELETE — no response body
client.delete()
        .path("/orders/{id}", "id", orderId)
        .send();
```

See the [full client guide](docs/client.md) for compression, authentication, async requests,
logging, multipart upload, and more.

---

## Quick Start — Unit Testing `Client`

```java
import software.frisby.web.client.test.FakeClient;
import software.frisby.web.client.test.FakeGetSpec;
import software.frisby.web.client.test.FakeHttpResponse;

@Test
void getUser_returnsDeserializedUser() {
    FakeGetSpec spec = FakeGetSpec.builder()
            .response(FakeHttpResponse.<User>builder()
                    .statusCode(200)
                    .body(new User("42", "Ada"))
                    .build())
            .build();

    Client client = FakeClient.builder()
            .get(() -> spec)
            .build();

    User result = new DefaultUserClient(client).getUser("42");

    assertEquals("Ada", result.name());
    assertEquals("/users/{id}", spec.recordedPath().orElseThrow());
}
```

See [§20 of the client guide](docs/client.md#20-unit-testing--client-test-support) for
the full `client-test-support` API — fakes for every verb spec, canned responses and
exceptions, and `recorded*` assertions, with no real HTTP call or mocking framework.

---

## Quick Start — HTTP Server

```java
import software.frisby.web.server.Server;
import software.frisby.web.serial.jackson.JacksonSerializer;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/orders")
public class OrderResource {
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Order> list() {
        return orderService.findAll();
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response create(CreateOrderRequest request) {
        Order order = orderService.create(request);
        return Response.status(201).entity(order).build();
    }
}

Server server = Server.builder()
        .configuration(c -> c
                .port(8080)
                .serializer(JacksonSerializer.builder().build()))
        .resources(new OrderResource(orderService))
        .staticAssets(
                StaticAssetsConfiguration.classpath("/web")
                        .spaFallback()
                        .build()
        )
        .healthCheck()
        .build();

server.start();
Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
```

`HttpErrors` provides static factory methods for throwing clean, properly-configured HTTP
error responses from any resource method or authentication provider — no `Response`
boilerplate, no Jersey constructor quirks:

```java
throw HttpErrors.badRequest("'name' must not be blank.");
throw HttpErrors.unauthorized("Token has expired.");
throw HttpErrors.conflict("Record has changed — please refresh and retry.");
throw HttpErrors.unprocessableEntity(new ValidationErrorBody(violations));  // JSON body
throw HttpErrors.serviceUnavailable("Key service unreachable.", upstreamEx); // + cause
```

See the [full server guide](docs/server.md) for TLS, HTTP/2, CORS, authentication, static
assets, virtual threads, graceful shutdown, structured logging, and more.

---

## Documentation

| Guide                                | Contents                                                                                                     |
|--------------------------------------|--------------------------------------------------------------------------------------------------------------|
| [HTTP Client](docs/client.md)        | `Client`, `Configuration`, verb specs, compression, auth, logging, events, exception hierarchy               |
| [HTTP Server](docs/server.md)        | `Server`, `ServerConfiguration`, concurrency, TLS, HTTP/2, CORS, static assets, auth, logging, observability |
| [SSE](docs/sse.md)                   | `client-sse` and `server-sse` overview, reconnect/replay, heartbeat, and end-to-end usage patterns           |
| [Architecture](docs/architecture.md) | Design decisions, module structure, extension points                                                         |

### AI agent reference docs

Concise API references designed to give AI coding agents the exact information needed to
use this library correctly — covering method signatures, required vs. optional options,
defaults, and complete usage examples.

| Document                                         | Contents                                                                                    |
|--------------------------------------------------|---------------------------------------------------------------------------------------------|
| [serialization.md](docs/ai/serialization.md)     | `JsonSerializer`, `GenericType`, `JacksonSerializer`                                        |
| [client.md](docs/ai/client.md)                   | `Client`, all verb specs, body types, compression, decompression, events, exceptions        |
| [client-test-support.md](docs/ai/client-test-support.md) | Fakes for `Client` and its verb specs for unit testing — no HTTP call, no mocking framework |
| [client-sse.md](docs/ai/client-sse.md)           | `SseListener`, `SseListenerBuilder`, `SseHandler`/`SseBatchHandler`, replay and backpressure |
| [client-security.md](docs/ai/client-security.md) | `BasicSecurityProvider`, `BearerTokenSecurityProvider`, `ClientCredentialsSecurityProvider` |
| [server.md](docs/ai/server.md)                   | `Server`, `ServerConfiguration`, static assets, CORS, health check, logging, events         |
| [server-sse.md](docs/ai/server-sse.md)           | `SseEmitter`, `SseEmitterBuilder`, events, heartbeat, and disconnect handling guidance       |
| [server-security.md](docs/ai/server-security.md) | `BasicAuthAuthenticationProvider`, `BearerTokenAuthenticationProvider`, RBAC, mixed auth    |

---

## Building

```bash
mvn verify          # compile + unit tests + JaCoCo coverage report
mvn clean verify    # full clean build
mvn install         # install all modules to local Maven repository
```

---

## License

[MIT](LICENSE)
