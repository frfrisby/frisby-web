# frisby-web — HTTP Client

`software.frisby.web:client` provides a lightweight, type-safe HTTP client built on the
JDK 11+ `HttpClient`.  It handles JSON serialization, response deserialization, pluggable
authentication, request/response compression, structured logging with sensitive-value
redaction, and an observability callback interface — with a minimal, fluent API and zero
mandatory external dependencies beyond the JDK.

---

## Contents

1. [Why this library?](#1-why-this-library)
2. [Maven dependency](#2-maven-dependency)
3. [Quick start](#3-quick-start)
4. [ClientBuilder reference](#4-clientbuilder-reference)
5. [ConfigurationBuilder reference](#5-configurationbuilder-reference)
6. [Making requests — verb specs](#6-making-requests--verb-specs)
7. [Path parameters and query parameters](#7-path-parameters-and-query-parameters)
8. [Request headers and cookies](#8-request-headers-and-cookies)
9. [Request bodies](#9-request-bodies)
10. [Response handling](#10-response-handling)
11. [Asynchronous requests](#11-asynchronous-requests)
12. [Compression](#12-compression)
13. [Authentication — basic-security](#13-authentication--basic-security)
14. [Authentication — oauth2-security](#14-authentication--oauth2-security)
15. [Logging and redaction](#15-logging-and-redaction)
16. [Observability — ClientEventListener](#16-observability--clienteventlistener)
17. [Retry policy](#17-retry-policy)
18. [TLS / custom SSLContext](#18-tls--custom-sslcontext)
19. [Exception hierarchy](#19-exception-hierarchy)
20. [Unit testing — client-test-support](#20-unit-testing--client-test-support)
21. [Complete examples](#21-complete-examples)

---

## 1. Why this library?

| Property                                 | Detail                                                                                                                                                                |
|------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Zero mandatory external dependencies** | Backed by `java.net.http.HttpClient` — no OkHttp, no Apache HttpClient, no Netty                                                                                      |
| **Fully explicit**                       | No classpath scanning, no auto-configuration, no magic defaults                                                                                                       |
| **Pluggable serialization**              | Bring your own `JsonSerializer` (Jackson, Gson, etc.) — no hard serialization dependency                                                                              |
| **Pluggable authentication**             | `SecurityProvider` interface covers Basic, Bearer, OAuth 2.0, or any custom scheme                                                                                    |
| **Pluggable compression**                | `ContentCompressor` / `ContentDecompressor` interfaces allow gzip out of the box and brotli/zstd via caller-supplied implementations — no JNI transitive dependencies |
| **First-class observability**            | Structured per-request logging and a `ClientEventListener` callback interface — wire to any metrics backend                                                           |
| **Built-in retry policy**                | Declarative `RetryOn` conditions, exponential back-off with jitter, `Retry-After` header support, and proper non-blocking async retry — no extra dependency required  |
| **Per-request security override**        | Every verb spec has a `.security()` method to override the client default for one request                                                                             |

---

## 2. Maven dependency

> **Latest version:** check [Maven Central](https://central.sonatype.com/search?q=software.frisby.web)
> for the current release and replace `LATEST_VERSION` below.

Import the BOM in your project, then declare the dependency without a version:

```xml
<!-- In dependencyManagement -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>bom</artifactId>
    <version>LATEST_VERSION</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>

<!-- In dependencies -->
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client</artifactId>
</dependency>
```

For HTTP Basic / Bearer token authentication, also add:

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>basic-security</artifactId>
</dependency>
```

For OAuth 2.0 client-credentials authentication, also add:

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>oauth2-security</artifactId>
</dependency>
```

For a ready-made Jackson-backed `JsonSerializer`, also add:

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>jackson-serializer</artifactId>
</dependency>
```

> **Note — JacksonSerializer defaults.** `JacksonSerializer` (package
> `software.frisby.web.serial.jackson`) is an opinionated out-of-the-box serializer:
> ISO-8601 dates, plain `BigDecimal`, `Optional` support via `Jdk8Module`,
> `JavaTimeModule` registered, and `FAIL_ON_UNKNOWN_PROPERTIES = false`. Use
> `JacksonSerializer.builder().mapper(customMapper).build()` to supply your own
> `ObjectMapper` if the defaults do not suit your needs.

For unit testing code that uses `Client` — no real HTTP call, no mocking framework —
also add (test scope):

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client-test-support</artifactId>
    <scope>test</scope>
</dependency>
```

See [20. Unit testing — client-test-support](#20-unit-testing--client-test-support).

---

## 3. Quick start

```java
// Build a reusable client — one instance per target service, for the lifetime of the app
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

// POST — JSON body, typed response
Order order = client.post()
        .path("/orders")
        .body(new CreateOrderRequest(userId, items))
        .send(Order.class)
        .body();

// DELETE — no response body
client.delete()
        .path("/sessions/{id}", "id", sessionId)
        .send();
```

The `configuration(UnaryOperator<ConfigurationBuilder>)` overload accepts a lambda for
inline configuration.  For shared or reusable configuration, use the object overload:

```java
Configuration config = Configuration.builder()
        .uri(URI.create("https://api.example.com"))
        .connectTimeout(Duration.ofSeconds(5))
        .readTimeout(Duration.ofSeconds(30))
        .serializer(JacksonSerializer.builder().build())
        .build();

Client client = Client.builder()
        .configuration(config)
        .build();
```

---

## 4. ClientBuilder reference

Obtain a builder via `Client.builder()`.

| Method                                               | Required | Description                                                                               |
|------------------------------------------------------|----------|-------------------------------------------------------------------------------------------|
| `configuration(Configuration)`                       | ✓       | Sets the client runtime configuration.                                                    |
| `configuration(UnaryOperator<ConfigurationBuilder>)` | ✓       | Inline lambda convenience overload.                                                       |
| `security(SecurityProvider)`                         |          | Default security provider applied to every request. Overridable per request.              |
| `retryPolicy(RetryPolicy)`                           |          | Automatic retry behaviour. Defaults to no retries.  See [Retry policy](#17-retry-policy). |
| `eventListener(ClientEventListener)`                 |          | Receives a callback after every completed or failed request.                              |
| `build()`                                            |          | Returns a configured `Client` instance.                                                   |

`build()` throws `IllegalStateException` if no configuration is provided.

---

## 5. ConfigurationBuilder reference

Obtain a builder via `Configuration.builder()`.

| Method                                | Default                            | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
|---------------------------------------|------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `uri(URI)`                            | — *required*                       | Base URI of the target service.  All request paths are resolved against this.                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| `connectTimeout(Duration)`            | — *required*                       | Maximum time to wait for a TCP connection.                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| `readTimeout(Duration)`               | — *required*                       | Maximum time to wait for a response after a request is sent.  Applies to `send(...)`/`sendAsync(...)` calls only — fully-buffered JSON bodies.  For multipart `FormData` uploads on `PostSpec`/`PutSpec`/`PatchSpec`, it also bounds the time spent writing the request body (see [Multipart form-data](#multipart-form-data)).  This is the connection-wide default; `GetSpec`, `PostSpec`, `PutSpec`, `PatchSpec`, `DeleteSpec`, and `HeadSpec` each also expose a `readTimeout(Duration)` per-call override. |
| `serializer(JsonSerializer)`          | — *required*                       | JSON serializer used to serialize request bodies and deserialize response bodies.                                                                                                                                                                                                                                                                                                                                                                                                                               |
| `idleTimeout(Duration)`               | `readTimeout()`'s value            | Timeout for stream-producing calls only (`client.download()`, `client.sse()`) — bounds both time-to-first-byte and any subsequent post-first-byte stall with one value.  A per-call override is also available directly on the download/SSE spec.  Optional; defaults to the configured `readTimeout()` value so existing callers aren't forced to add a new required builder call.                                                                                                                             |
| `sslContext(SSLContext)`              | JDK default                        | Custom TLS context — private CA trust store, mutual TLS client certificate, etc.                                                                                                                                                                                                                                                                                                                                                                                                                                |
| `redirectPolicy(HttpClient.Redirect)` | `NORMAL`                           | Whether redirects are followed automatically.  See [Response handling](#10-response-handling).                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `httpVersion(HttpClient.Version)`     | `HTTP_1_1`                         | HTTP protocol version preference.                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| `decompress()`                        | off                                | Registers the built-in gzip response decompressor.  Additive — call multiple times for multiple encodings.  See [Compression](#12-compression).                                                                                                                                                                                                                                                                                                                                                                 |
| `decompress(ContentDecompressor)`     | off                                | Registers a custom response decompressor.  Additive.                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| `executor(ExecutorService)`           | shared default                     | Custom `ExecutorService` for the underlying `HttpClient`.  Virtual threads: `Executors.newVirtualThreadPerTaskExecutor()`.                                                                                                                                                                                                                                                                                                                                                                                      |
| `logging(ClientLoggingConfiguration)` | 8 KB body, built-in headers masked | Controls header masking, body field redaction, and body size limits for log entries.                                                                                                                                                                                                                                                                                                                                                                                                                            |
| `build()`                             |                                    | Returns a `Configuration` instance.                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |

`build()` throws `IllegalStateException` if any required option is absent, and
`DuplicateElementsException` if two registered decompressors share the same encoding token.

---

## 6. Making requests — verb specs

Every `Client` method returns a fluent spec object.  Configure the request by chaining
calls in any order, then call `send()` to execute.

```java
// GET
client.get().path("/resource").send(MyType.class);

// POST / PUT / PATCH — require a body
client.post().path("/resource").body(payload).send(MyType.class);
client.put().path("/resource/{id}", "id", id).body(payload).send(MyType.class);
client.patch().path("/resource/{id}", "id", id).body(patch).send(MyType.class);

// DELETE
client.delete().path("/resource/{id}", "id", id).send();

// HEAD — response headers only, no body
client.head().path("/resource").send();
```

All specs support:
- `path(String)` — path relative to the base URI
- `path(String, String, String)` — path with a single named placeholder
- `path(String, PathParameter...)` — path with multiple named placeholders
- `parameter(String, String)` — query parameter
- `parameter(String, String...)` — multivalued query parameter
- `header(String, String)` — request header
- `header(String, String...)` — multivalued request header
- `cookie(HttpCookie)` — adds a `Cookie` header entry
- `security(SecurityProvider)` — per-request security override
- `readTimeout(Duration)` — per-call override of the configured `readTimeout()` default (e.g. a
  long-polling `GET` endpoint that needs more time than the rest of the client's calls)
- `tag(String, String)` — attaches a low-cardinality metric label to the request; additive,
  flows through to `RequestCompletedEvent#tags()` / `RequestFailedEvent#tags()` (see
  [Observability — ClientEventListener](#16-observability--clienteventlistener))

`GET`, `HEAD`, and `DELETE` additionally support `send(GenericType<T>)` for generic
response types.  `POST`, `PUT`, and `PATCH` also support `compress()` /
`compress(ContentCompressor)`.

Two additional, dedicated specs cover raw streamed responses rather than fully-buffered
JSON bodies — each is its own spec (not an overload on `GetSpec`) specifically so its
`idleTimeout(Duration)` per-call override is never a silent no-op:

```java
// File / binary download
HttpResponse<InputStream> file = client.download().path("/documents/{id}", "id", docId).stream();

// Server-Sent Events — raw stream; see docs/sse.md for the full-featured client-sse module
HttpResponse<InputStream> events = client.sse().path("/notifications/stream").stream();
```

See [Timeouts](#5-configurationbuilder-reference) above for how `idleTimeout` bounds
these two specs, and `docs/sse.md` for everything SSE-related.

---

## 7. Path parameters and query parameters

### Named path placeholders

```java
// Single placeholder
client.get().path("/users/{id}", "id", userId).send(User.class);

// Multiple placeholders
client.get()
        .path("/teams/{team}/members/{member}",
                PathParameter.of("team", teamId),
                PathParameter.of("member", memberId))
        .send(Member.class);
```

The placeholder name must appear in the path template surrounded by braces.
`UriSyntaxException` is thrown if the name does not match any placeholder in the path.

### Query parameters

```java
// Single value
client.get()
        .path("/products")
        .parameter("category", "electronics")
        .parameter("page", "1")
        .send(new GenericType<List<Product>>() {});

// Multi-value (repeats the key)
client.get()
        .path("/products")
        .parameter("tag", "sale", "featured", "new")
        .send(new GenericType<List<Product>>() {});
// → /products?tag=sale&tag=featured&tag=new
```

---

## 8. Request headers and cookies

```java
client.get()
        .path("/reports")
        .header("X-Tenant-Id", tenantId)
        .header("Accept-Language", "en-US", "fr")         // multi-value
        .cookie(new HttpCookie("session", sessionToken))
        .send(Report.class);
```

The following headers are managed by the client and may not be set manually:
`Accept`, `Accept-Encoding`, `Content-Type`, `Content-Length`, `Content-Encoding`,
`Transfer-Encoding`.  Attempting to set any of these throws `IllegalArgumentException`.

---

## 9. Request bodies

### JSON body

Any object passed to `body(Object)` is serialized to JSON using the configured
`JsonSerializer`.  If the object is already a `String`, it is sent as-is.

```java
client.post()
        .path("/users")
        .body(new CreateUserRequest("alice", "alice@example.com"))
        .send(User.class);
```

### Multipart form-data

```java
client.post()
        .path("/documents")
        .body(FormData.of(
                FormPart.json("metadata", metadataObject),
                FormPart.file("file", new File("report.pdf"), MediaType.of("application/pdf"))
        ))
        .send(Document.class);
```

The `FormPart` factory methods are:

| Method                                             | Part type                                                           |
|----------------------------------------------------|---------------------------------------------------------------------|
| `FormPart.file(name, file)`                        | Local `File`; `Content-Type` guessed from extension; retryable      |
| `FormPart.file(name, file, mediaType)`             | Local `File`; explicit `Content-Type`; retryable                    |
| `FormPart.file(name, file, fileName)`              | Local `File`, renamed in-flight; `Content-Type` guessed; retryable  |
| `FormPart.file(name, file, fileName, mediaType)`   | Local `File`, renamed in-flight; explicit `Content-Type`; retryable |
| `FormPart.file(name, stream, fileName)`            | File stream; `Content-Type` guessed from extension; never retried   |
| `FormPart.file(name, stream, fileName, mediaType)` | File stream; explicit `Content-Type`; never retried                 |
| `FormPart.json(name, body)`                        | Object serialized to JSON by the configured `JsonSerializer`        |
| `FormPart.text(name, value)`                       | Plain string; `Content-Type: text/plain`                            |
| `FormPart.entity(name, content, mediaType)`        | Pre-serialized string with explicit `Content-Type`                  |

File-backed parts (`FormPart.file(name, file, ...)`) open a fresh stream from the file on
every request attempt, so a `FormData` built only from file-backed and/or scalar
(`json`/`text`/`entity`) parts is eligible for automatic retry. The file must exist, be a
regular file, and be readable when the part is created, and must remain so for the
lifetime of any retries. A single stream-backed part (`FormPart.file(name, stream, ...)`)
makes the entire `FormData` ineligible, since the stream can only be read once — see
`FormData.isReplayable()` and [Idempotency and multipart](#idempotency-and-multipart).

**Large file uploads and `readTimeout`.** The JDK `HttpClient` body publisher used for
multipart bodies streams directly from the file/stream part, so `readTimeout` bounds the
whole exchange including the time spent writing the body — not just the time waiting for
a response. There's no separate upload "stall" timeout; use the existing per-call
`readTimeout(Duration)` override on `PostSpec`/`PutSpec`/`PatchSpec` to set a value
generous enough for the endpoint's largest expected upload (it can also be computed
dynamically, e.g. from the file size), without raising the default applied to every
other call made through the same `Client`.

### URL-encoded form

```java
client.post()
        .path("/session")
        .body(FormUrlEncoded.builder()
                .field("username", "alice")
                .field("password", "s3cr3t")
                .build())
        .send(SessionToken.class);
```

---

## 10. Response handling

Every `send()` call returns `HttpResponse<T>`.  For `2xx` responses the body is
deserialized; for `4xx` / `5xx` responses an exception is thrown automatically (see
[Exception hierarchy](#19-exception-hierarchy)).

```java
HttpResponse<User> response = client.get()
        .path("/users/{id}", "id", userId)
        .send(User.class);

int status = response.statusCode();  // 200
User user  = response.body();        // deserialized
```

### Generic response types

```java
List<Order> orders = client.get()
        .path("/orders")
        .send(new GenericType<List<Order>>() {})
        .body();
```

### No response body

```java
// Returns HttpResponse<Void>
HttpResponse<Void> response = client.post()
        .path("/events")
        .body(event)
        .send();
```

### Redirect policy

The default `NORMAL` policy follows HTTP → HTTP and HTTPS → HTTPS redirects
transparently.  Set `redirectPolicy(HttpClient.Redirect.NEVER)` to receive `3xx`
responses directly — `response.body()` will be `null` for those; the redirect target
is in `response.headers().firstValue("Location")`.

---

## 11. Asynchronous requests

Every `send()` variant has a corresponding `sendAsync()` that returns
`CompletableFuture<HttpResponse<T>>`.

```java
// Fire and chain
client.get()
        .path("/users/{id}", "id", userId)
        .sendAsync(User.class)
        .thenAccept(response -> renderProfile(response.body()));

// Collect multiple results in parallel
CompletableFuture<HttpResponse<Product>> f1 =
        client.get().path("/products/1").sendAsync(Product.class);
CompletableFuture<HttpResponse<Product>> f2 =
        client.get().path("/products/2").sendAsync(Product.class);

CompletableFuture.allOf(f1, f2).join();
```

---

## 12. Compression

### Response decompression

Register one or more decompressors on `ConfigurationBuilder`.  The client derives the
`Accept-Encoding` header automatically from the registered encodings and decompresses
matching responses before deserialization.

```java
// Built-in gzip
Configuration.builder()
        .decompress()
        // ...
        .build();

// Custom algorithm (caller supplies the library)
Configuration.builder()
        .decompress()                                                       // gzip
        .decompress(ContentDecompressor.of("br", BrotliInputStream::new))  // brotli
        .build();
```

If the server responds with a `Content-Encoding` value that has no registered
decompressor, `UnsupportedContentEncodingException` is thrown immediately — the
client never attempts to deserialize compressed bytes as JSON.

### Request body compression

Call `compress()` on any `POST`, `PUT`, or `PATCH` spec to gzip-compress the JSON
request body.  Use `compress(ContentCompressor)` for a custom algorithm.

```java
// Built-in gzip
client.post()
        .path("/readings/ingest")
        .compress()
        .body(deviceReadingsBatch)
        .send(IngestResponse.class);

// Custom algorithm
client.post()
        .path("/ingest")
        .compress(ContentCompressor.of("br", bytes -> myBrotliLib.compress(bytes)))
        .body(payload)
        .send(IngestResponse.class);
```

`Content-Encoding` is set automatically.  Compression applies only to JSON bodies
(via `body(Object)`); using it with `FormData` or `FormUrlEncoded` throws
`IllegalStateException` at send time.

---

## 13. Authentication — basic-security

The `basic-security` module provides `BasicSecurityProvider` (HTTP Basic Auth) and
`BearerTokenSecurityProvider` (Bearer token).

### HTTP Basic Auth

```java
BasicSecurityProvider basic = BasicSecurityProvider.builder()
        .credentials(Credentials.of("alice", "s3cr3t"))
        .build();

Client client = Client.builder()
        .configuration(config)
        .security(basic)
        .build();
```

The provider encodes the credentials as `Base64(username:password)` and sets the
`Authorization: Basic <encoded>` header on every request, following RFC 7617.

`Credentials` redacts the password in `toString()` — it is safe to log.

### Bearer token — static

```java
BearerTokenSecurityProvider bearer = BearerTokenSecurityProvider.builder()
        .token("eyJhbGciOiJSUzI1NiJ9...")
        .build();
```

Sets `Authorization: Bearer <token>` on every request.

### Bearer token — dynamic (token supplier)

```java
BearerTokenSecurityProvider bearer = BearerTokenSecurityProvider.builder()
        .token(() -> tokenStore.currentToken())
        .build();
```

The supplier is called on every request, enabling tokens that rotate or expire to be
refreshed externally.

### Per-request override

```java
// Most requests use the client-level security provider
Client client = Client.builder()
        .configuration(config)
        .security(defaultBearer)
        .build();

// One privileged request uses a different token
client.get()
        .path("/admin/report")
        .security(adminBearer)
        .send(Report.class);
```

---

## 14. Authentication — oauth2-security

The `oauth2-security` module provides `ClientCredentialsSecurityProvider`, which
implements the OAuth 2.0 client-credentials flow:

- Fetches a token from the configured token endpoint before the first request.
- Caches the token and reuses it until it expires (with a configurable expiry buffer).
- Automatically refreshes the token when it expires.
- Thread-safe — concurrent requests will not trigger multiple simultaneous token fetches.

```java
ClientCredentialsSecurityProvider oauth2 =
        ClientCredentialsSecurityProvider.builder()
                .tokenEndpoint(URI.create("https://auth.example.com/oauth2/token"))
                .credentials(ClientCredentials.of("my-client-id", "my-client-secret"))
                .serializer(myJsonSerializer)            // required
                .scope("read:orders", "write:orders")    // optional
                .connectTimeout(Duration.ofSeconds(10))  // optional; default 10 s
                .requestTimeout(Duration.ofSeconds(30))  // optional; default 30 s
                .expiryBuffer(Duration.ofSeconds(30))    // optional; default 30 s
                .basicAuth()                             // optional; default is body params
                .sslContext(myCustomSslContext)          // optional
                .eventListener(myTokenMetricsListener)   // optional
                .build();

Client client = Client.builder()
        .configuration(config)
        .security(oauth2)
        .build();
```

`ClientCredentials` redacts the client secret in `toString()` — it is safe to log.

### Client auth method

By default, credentials are sent as `client_id` / `client_secret` form body parameters
(`client_secret_post`).  Call `basicAuth()` to send them as an `Authorization: Basic`
header instead (`client_secret_basic`), which many identity providers prefer or require:

```java
ClientCredentialsSecurityProvider.builder()
        .tokenEndpoint(...)
        .credentials(...)
        .serializer(...)
        .basicAuth()         // Authorization: Basic base64(clientId:clientSecret)
        .build();
```

### Expiry buffer

The `expiryBuffer` (default 30 seconds) causes the provider to treat a token as expired
slightly before its actual `expires_in` time, guarding against clock skew and tokens
that expire mid-flight.  Tune it for your environment:

```java
.expiryBuffer(Duration.ofSeconds(60))  // more conservative for high-latency networks
```

### Token event listener

Implement `TokenEventListener` to receive callbacks for metrics or alerting:

```java
public class MyTokenMetrics implements TokenEventListener {
    @Override
    public void onTokenFetched(Duration latency) {
        metrics.record("token.fetch.latency", latency);
    }

    @Override
    public void onTokenFetchFailed(Duration latency, Throwable cause) {
        metrics.increment("token.fetch.failures");
        alerts.notify("Token fetch failed: " + cause.getMessage());
    }
}
```

### Token endpoint logging

Token endpoint activity is logged under a separate logger name:
`software.frisby.web.client.security.oauth2.TokenRequestLogger`.

This lets you control token-fetch log verbosity independently of the main request
logger — for example, silence the frequent token refreshes in production while keeping
the main client at `INFO`:

```
software.frisby.web.client.security.oauth2.TokenRequestLogger = WARNING
```

Log level usage follows the same conventions as the main client logger:

| Level     | Content                                                                 |
|-----------|-------------------------------------------------------------------------|
| `TRACE`   | Full request and response headers for the token endpoint exchange       |
| `INFO`    | Method, URI, status code, and latency — successful token fetches only   |
| `WARNING` | Method, URI, status code, and latency — error responses (`4xx` / `5xx`) |
| `ERROR`   | Method, URI, and exception message — transport-level failures           |

**Request and response bodies are never logged**, regardless of log level.  The request
body contains the client credentials and the response body contains the access token —
both are sensitive and suppressed unconditionally.  The `Authorization` header is masked
as `[redacted]` when `basicAuth()` mode is active.

### Token endpoint errors

If the token endpoint returns a non-`2xx` response, `TokenEndpointException` is thrown.
It carries the HTTP status code, response headers, and a preview of the response body.

---

## 15. Logging and redaction

All HTTP client logging is emitted via `System.Logger` under the logger name
`software.frisby.web.client.RequestLogger`.  Configure it with any `java.util.logging`
(or SLF4J-JUL bridge) configuration.

OAuth 2.0 token endpoint activity uses a separate logger —
see [Token endpoint logging](#token-endpoint-logging) in section 14.

### Log levels

| Level     | Content                                                                                                                                                                    |
|-----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `TRACE`   | Full request + response: method, URI, all request headers (masked), optional request body (redacted), status, response headers, optional response body (redacted), latency |
| `INFO`    | Method, URI, status code, and latency — successful responses only                                                                                                          |
| `WARNING` | Full request + response block — HTTP error responses (`4xx` / `5xx`)                                                                                                       |
| `ERROR`   | Full request block — transport-level failures (connect timeout, read timeout, etc.)                                                                                        |

### Built-in redaction

The following are always masked regardless of configuration:
- `Authorization` header → `[redacted]`
- `Cookie` header → cookie names preserved, values replaced with `[redacted]`
- `Set-Cookie` header → cookie name and attributes preserved, value replaced with `[redacted]`

### Control-character sanitization

Before any log entry is written — the full detail block, the compact one-liner, and
the URI in `INFO` logs — control characters are replaced with a visible `\xHH` escape
sequence via `software.frisby.core.util.ControlCharacters`.  This covers ASCII C0/C1
control codes, including ANSI/VT100 terminal escape sequences, so a request or response
body (or header value) that happens to contain one cannot manipulate a terminal later
used to view the raw log file.  `\t` and `\n` are preserved unchanged since they are
purely structural for multi-line output; every other control character is escaped,
including `\r`.

This is unconditional — it applies at every log level, regardless of `redactHeaders` /
`redactFields` configuration, and cannot be disabled.

### Custom header and field redaction

```java
Configuration.builder()
        .logging(ClientLoggingConfiguration.builder()
                .redactHeaders("x-api-key", "x-internal-token")
                .redactFields("password", "ssn", "cardNumber")
                .maxBodySize(4096)                               // truncate logged bodies to 4 KB; 0 = suppress bodies
                .build())
        // ...
        .build();
```

`redactFields` matches JSON string field values by name in both request and response
bodies — the value is replaced with `"[redacted]"` in the log output but the actual
HTTP body is never modified.

---

## 16. Observability — ClientEventListener

Implement `ClientEventListener` to receive callbacks after every request outcome —
useful for recording latency histograms, request counts, and error rates without
coupling the client to a specific metrics library.

```java
public class MyMetrics implements ClientEventListener {
    @Override
    public void onRequestCompleted(RequestCompletedEvent event) {
        metrics.record(
                event.method(),
                event.uri().getPath(),
                event.statusCode().orElse(0),
                event.latency()
        );

        event.exception().ifPresent(ex ->
                errors.increment(ex.getClass().getSimpleName())
        );
    }

    @Override
    public void onRequestFailed(RequestFailedEvent event) {
        errors.increment(event.cause().getClass().getSimpleName());
    }
}

Client client = Client.builder()
        .configuration(config)
        .eventListener(new MyMetrics())
        .build();
```

`RequestCompletedEvent` fields:

| Field          | Type                  | Description                                                              |
|----------------|-----------------------|--------------------------------------------------------------------------|
| `method()`     | `String`              | HTTP method (`"GET"`, `"POST"`, etc.)                                    |
| `uri()`        | `URI`                 | The full request URI                                                     |
| `statusCode()` | `OptionalInt`         | HTTP status code; empty for transport failures                           |
| `latency()`    | `Duration`            | Wall-clock time from send to response (or failure)                       |
| `exception()`  | `Optional<Throwable>` | The exception for transport or HTTP error responses; empty for successes |
| `tags()`       | `Map<String, String>` | Caller-supplied metric labels from `tag(String, String)`; empty if none  |

`RequestFailedEvent` fields:

| Field            | Type                  | Description                                                                  |
|------------------|-----------------------|------------------------------------------------------------------------------|
| `method()`       | `String`              | HTTP method (`"GET"`, `"POST"`, etc.)                                        |
| `uri()`          | `URI`                 | The full request URI                                                         |
| `statusCode()`   | `Optional<Integer>`   | HTTP status code; empty for transport failures                               |
| `latency()`      | `Duration`            | Wall-clock time from send to failure                                         |
| `cause()`        | `Throwable`           | The exception                                                                |
| `retryAttempt()` | `Optional<Integer>`   | 1-based attempt number when in a retry context; empty when no policy applies |
| `tags()`         | `Map<String, String>` | Caller-supplied metric labels from `tag(String, String)`; empty if none      |

### Low-cardinality metric labels via `tag(String, String)`

Every verb spec (`GetSpec`, `PostSpec`, `PutSpec`, `PatchSpec`, `DeleteSpec`, `HeadSpec`,
`DownloadSpec`, `SseSpec`) exposes `tag(String key, String value)`.  It's additive — call
it multiple times to attach several labels — and a duplicate key overwrites the previous
value.  This is purely a convenience for metrics publishing: rather than reverse-engineering
an operation name from `event.uri()` (which often contains high-cardinality path
identifiers), tag the call with a stable, low-cardinality label and read it back from
`event.tags()`:

```java
client.get()
        .path("/users/{id}", "id", userId)
        .tag("operation", "GetUser")
        .send(User.class);

// In the listener:
public void onRequestCompleted(RequestCompletedEvent event) {
    event.tags().forEach(metrics::tag);     // e.g. tag("operation", "GetUser")
    metrics.record(event.method(), event.statusCode().orElse(0), event.latency());
}
```

### `onRequestFailed` fires once per attempt when retries are configured

When a `RetryPolicy` is configured and the request is eligible for retry, `onRequestFailed`
fires **for every failed attempt** — not just the terminal one.  The `retryAttempt()` field
identifies which attempt failed:

| `retryAttempt()` value | Meaning                                                                                                                                       |
|------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------|
| empty                  | No retry context — no policy, or the request was ineligible (non-replayable multipart body, or non-idempotent without `allowNonIdempotent()`) |
| `1`                    | First attempt failed; the policy may or may not schedule another                                                                              |
| `2` or higher          | A retry attempt failed                                                                                                                        |

A successful outcome after retries produces a single `onRequestCompleted` callback with
no indication of how many attempts preceded it.  Use `retryAttempt()` on the failure
events leading up to it to reconstruct the full picture.

```java
void onRequestFailed(RequestFailedEvent event) {
    // Count every HTTP exchange for raw error-rate and dependency health monitoring
    errorsByType.increment(event.cause().getClass().getSimpleName());

    // Only page on the first attempt — retries are expected, intermediate
    // failures are informational
    if (event.retryAttempt().isEmpty() || event.retryAttempt().get() == 1) {
        maybePage(event);
    }
}
```

---

## 17. Retry policy

Attach a `RetryPolicy` to `ClientBuilder` to enable automatic retries on transient
failures.  Without one the default is `RetryPolicy.none()` — no retries.

```java
RetryPolicy policy = RetryPolicy.builder()
        .maxAttempts(3)                                        // 1 initial attempt + 2 retries
        .on(RetryOn.GATEWAY_ERRORS)                            // 502, 503, 504
        .on(RetryOn.TOO_MANY_REQUESTS)                         // 429
        .delay(RetryDelay.exponential(Duration.ofSeconds(1)))  // ~1 s, ~2 s, … capped at 30 s
        .honorRetryAfterHeader(Duration.ofSeconds(60))         // honor Retry-After ≤ 60 s
        .build();

Client client = Client.builder()
        .configuration(config)
        .retryPolicy(policy)
        .build();
```

### `RetryPolicyBuilder` methods

| Method                            | Default       | Description                                                                                                      |
|-----------------------------------|---------------|------------------------------------------------------------------------------------------------------------------|
| `maxAttempts(int)`                | `3`           | Maximum total executions (initial attempt + retries).                                                            |
| `on(RetryOn...)`                  | —             | Additive.  Registers conditions that trigger a retry.                                                            |
| `on(Collection<RetryOn>)`         | —             | Convenience overload for use with the `RetryOn` constants below.                                                 |
| `delay(RetryDelay)`               | `linear(1 s)` | Back-off strategy between retries.                                                                               |
| `honorRetryAfterHeader()`         | —             | Use `Retry-After` header value if ≤ 5 minutes; otherwise fall back to `delay`.                                   |
| `honorRetryAfterHeader(Duration)` | —             | Same, with an explicit cap.                                                                                      |
| `allowNonIdempotent()`            | —             | Also retry `POST`, `PUT`, and `PATCH` requests.  Off by default — see [Idempotency](#idempotency-and-multipart). |
| `build()`                         | —             | Returns the `RetryPolicy`.                                                                                       |

### Retryable conditions — `RetryOn`

| Value                 | Triggers on                                                  |
|-----------------------|--------------------------------------------------------------|
| `REQUEST_TIMEOUT`     | HTTP `408`                                                   |
| `TOO_MANY_REQUESTS`   | HTTP `429`                                                   |
| `BAD_GATEWAY`         | HTTP `502`                                                   |
| `SERVICE_UNAVAILABLE` | HTTP `503`                                                   |
| `GATEWAY_TIMEOUT`     | HTTP `504`                                                   |
| `CONNECT_FAILURE`     | TCP connection refused / host unreachable                    |
| `CONNECT_TIMEOUT`     | `connectTimeout` exceeded                                    |
| `READ_TIMEOUT`        | `readTimeout` exceeded                                       |
| `TRANSPORT_FAILURE`   | SSL/TLS errors and other low-level I/O failures              |

#### Convenience constants on `RetryOn`

```java
RetryOn.GATEWAY_ERRORS    // BAD_GATEWAY, SERVICE_UNAVAILABLE, GATEWAY_TIMEOUT
RetryOn.TRANSPORT_ERRORS  // CONNECT_FAILURE, CONNECT_TIMEOUT, READ_TIMEOUT
```

Pass either constant directly to `on(Collection<RetryOn>)`:

```java
RetryPolicy.builder()
        .on(RetryOn.GATEWAY_ERRORS)
        .on(RetryOn.TRANSPORT_ERRORS)
        // ...
        .build();
```

### Back-off strategies — `RetryDelay`

```java
RetryDelay.fixed(Duration.ofSeconds(2))                                // always 2 s
RetryDelay.linear(Duration.ofSeconds(1))                               // 1 s, 2 s, 3 s, … capped at 30 s
RetryDelay.linear(Duration.ofSeconds(1), Duration.ofSeconds(10))       // linear with custom cap
RetryDelay.exponential(Duration.ofSeconds(1))                          // ~1 s, ~2 s, ~4 s, … capped at 30 s
RetryDelay.exponential(Duration.ofMillis(500), Duration.ofSeconds(60)) // exponential with custom cap
```

`RetryDelay` is a `@FunctionalInterface` — supply a lambda for custom delay logic:

```java
RetryDelay myDelay = attempt -> Duration.ofSeconds(attempt * 5L);
```

### `Retry-After` header

When `honorRetryAfterHeader()` is configured and the server includes a
`Retry-After: <seconds>` header on a `429` or `503` response, the client uses the
server-requested wait time instead of the configured `delay` — provided it does not
exceed the configured cap.  Values over the cap fall back to the configured delay.

Only the integer-seconds form is supported; HTTP-date values are ignored and fall back
to the configured delay.

```java
// Trust the server's Retry-After up to 2 minutes; longer values use exponential back-off
RetryPolicy.builder()
        .on(RetryOn.TOO_MANY_REQUESTS)
        .on(RetryOn.SERVICE_UNAVAILABLE)
        .delay(RetryDelay.exponential(Duration.ofSeconds(1)))
        .honorRetryAfterHeader(Duration.ofMinutes(2))
        .build();
```

### Idempotency and multipart

By default, only idempotent methods (`GET`, `HEAD`, `DELETE`) are retried.  Call
`allowNonIdempotent()` to also retry `POST`, `PUT`, and `PATCH` — only do this when
you are certain the server operation is safe to execute more than once.

**Multipart form-data requests are retried only when every part is replayable** — see
`FormData.isReplayable()`. File-backed parts (`FormPart.file(name, file, ...)`) reopen a
fresh stream from the file on every attempt, so a `FormData` built only from file-backed
and/or scalar (`json`/`text`/`entity`) parts is eligible for retry. A single stream-backed
part (`FormPart.file(name, stream, ...)`) makes the entire body non-replayable, since the
stream can only be read once; the built-in policy never retries such a request,
regardless of any other policy setting.

### Sync vs. async behavior

| Path          | Retry mechanism                                                              |
|---------------|------------------------------------------------------------------------------|
| `send()`      | `Thread.sleep(delay)` on the calling thread between attempts.                |
| `sendAsync()` | Delay scheduled via `ScheduledExecutorService`; calling thread never blocks. |

A thread interrupt during a sync retry sleep restores the interrupt flag and throws
`AbortedException`.

### Custom `RetryPolicy`

If the builder does not cover your requirements, implement the interface directly:

```java
public class MyRetryPolicy implements RetryPolicy {
    @Override
    public Optional<Duration> retryDelay(int attempt, RuntimeException failure) {
        if (attempt >= 3) return Optional.empty();              // at most 3 attempts
        if (failure instanceof ServiceUnavailableException) {
            return Optional.of(Duration.ofSeconds(attempt * 5L));
        }
        return Optional.empty();
    }

    @Override
    public boolean allowNonIdempotent() { return false; }
}
```

`attempt` is 1-based: after the first failure it is `1`, after the second it is `2`,
etc.  Return `Optional.empty()` to stop retrying and propagate the exception to the
caller.

---

## 18. TLS / custom SSLContext

For HTTPS with the default JDK trust store, no configuration is needed — the JDK
`HttpClient` uses TLS automatically for `https://` URIs.

For custom trust stores or mutual TLS:

```java
SSLContext ctx = SSLContext.getInstance("TLS");
ctx.init(keyManagers, trustManagers, null);

Configuration.builder()
        .uri(URI.create("https://internal-service.example.com"))
        .sslContext(ctx)
        // ...
        .build();
```

---

## 19. Exception hierarchy

All exceptions are subclasses of `HttpResponseException`.

### HTTP error responses

| Exception                       | Status                  |
|---------------------------------|-------------------------|
| `BadRequestException`           | 400                     |
| `UnauthorizedException`         | 401                     |
| `ForbiddenException`            | 403                     |
| `NotFoundException`             | 404                     |
| `MethodNotAllowedException`     | 405                     |
| `NotAcceptableException`        | 406                     |
| `RequestTimeoutException`       | 408                     |
| `ConflictException`             | 409                     |
| `GoneException`                 | 410                     |
| `PayloadTooLargeException`      | 413                     |
| `UnsupportedMediaTypeException` | 415                     |
| `UnprocessableEntityException`  | 422                     |
| `TooManyRequestsException`      | 429                     |
| `InternalServerErrorException`  | 500                     |
| `NotImplementedException`       | 501                     |
| `BadGatewayException`           | 502                     |
| `ServiceUnavailableException`   | 503                     |
| `GatewayTimeoutException`       | 504                     |
| `HttpResponseException`         | any other `4xx` / `5xx` |

All HTTP error exceptions extend `HttpResponseException` which provides:
- `statusCode()` — the HTTP status code
- `body()` — `Optional<String>` response body (empty if the error response had no body)
- `headers()` — the response headers

### Transport failures

| Exception                 | Cause                                     |
|---------------------------|-------------------------------------------|
| `ConnectException`        | TCP connection refused                    |
| `ConnectTimeoutException` | TCP connection timed out                  |
| `ReadTimeoutException`    | No response received within `readTimeout` |
| `TransportException`      | Any other low-level I/O failure           |

### Other

| Exception                             | Cause                                                                          |
|---------------------------------------|--------------------------------------------------------------------------------|
| `UnsupportedContentEncodingException` | Server responded with a `Content-Encoding` that has no registered decompressor |
| `ResponseDeserializationException`    | The response body could not be deserialized to the requested type              |
| `UriSyntaxException`                  | A path parameter name did not match any placeholder in the path template       |

---

## 20. Unit testing — client-test-support

`software.frisby.web:client-test-support` provides handwritten fakes for `Client` and
every `*Spec` builder it returns — `GetSpec`, `PostSpec`, `PutSpec`, `PatchSpec`,
`DeleteSpec`, `HeadSpec`, `DownloadSpec`, and `SseSpec` — for unit testing code built on
`client` with **no real HTTP call, no test HTTP server, and no mocking framework
dependency**. Add it as a test-scope dependency (see
[2. Maven dependency](#2-maven-dependency)).

### Why not just mock `Client`?

`Client`'s verb methods return builder interfaces (`GetSpec`, `PostSpec`, etc.) with a
long fluent chain — mocking each one with Mockito/EasyMock requires stubbing every
method your code under test happens to call, in the right order, returning the mock
itself each time. `client-test-support` gives you a real (if fake) implementation of
each interface instead: every builder-chain call is recorded, and the terminal method
(`send(...)`, `stream()`, etc.) resolves to whatever canned `HttpResponse` or exception
you configured up front. No stubbing boilerplate, and no mocking library on your
classpath at all.

### Quick start

```java
import software.frisby.web.client.test.FakeClient;
import software.frisby.web.client.test.FakeGetSpec;
import software.frisby.web.client.test.FakeHttpResponse;

@Test
void getUser_returnsDeserializedUser() {
    User user = new User("42", "Ada");
    FakeGetSpec spec = FakeGetSpec.builder()
            .response(FakeHttpResponse.<User>builder()
                    .statusCode(200)
                    .body(user)
                    .build())
            .build();

    Client client = FakeClient.builder()
            .get(() -> spec)
            .build();

    User result = new DefaultUserClient(client).getUser("42");

    assertEquals(user, result);
    assertEquals("/users/{id}", spec.recordedPath().orElseThrow());
    assertEquals(User.class, spec.recordedResponseType().orElseThrow());
}
```

### `FakeClient`

A fake `Client` backed entirely by caller-supplied `Supplier<...Spec>`s — one per verb
your code under test actually invokes. A supplier is called once per matching verb
call (`client.get()`, `client.post()`, etc.), so you can return the same spec instance
every time (to assert against after the fact) or build a fresh one per call.

```java
Client client = FakeClient.builder()
        .get(() -> getSpec)
        .post(() -> postSpec)
        .put(() -> putSpec)
        .patch(() -> patchSpec)
        .delete(() -> deleteSpec)
        .head(() -> headSpec)
        .sse(() -> sseSpec)
        .download(() -> downloadSpec)
        .configuration(clientConfiguration)  // optional — see below
        .build();
```

Calling a verb method with no supplier configured throws
`UnsupportedOperationException` — a clear signal that the code under test made a call
your test did not expect. `configuration()` likewise throws
`UnsupportedOperationException` unless `Builder.configuration(ClientConfiguration)` was
called; most tests that only exercise verb calls never need to configure this.

### `Fake*Spec` — configuring the canned result

Each `Fake*Spec` (`FakeGetSpec`, `FakePostSpec`, `FakePutSpec`, `FakePatchSpec`,
`FakeDeleteSpec`, `FakeHeadSpec`, `FakeDownloadSpec`, `FakeSseSpec`) is built the same
way: configure **either** a canned response **or** a canned exception — never both —
then hand the spec to the matching `FakeClient.Builder` supplier.

```java
// Success case
FakePostSpec spec = FakePostSpec.builder()
        .response(FakeHttpResponse.<Order>builder()
                .statusCode(201)
                .body(order)
                .build())
        .build();

// Failure case — code under test should translate this however it normally would
FakePostSpec spec = FakePostSpec.builder()
        .exception(new ConflictException("Order already exists."))
        .build();
```

Leaving both unconfigured is valid — every terminal method then throws
`UnsupportedOperationException`, which is itself sometimes exactly the test you want
(e.g. asserting that your code never calls `send()` when validation fails first).
Configuring both throws `TooManyFieldsException` at `build()` time.

### `FakeHttpResponse<T>` — building a canned `HttpResponse`

`java.net.http.HttpResponse` has no public implementation or builder usable outside the
JDK's own `HttpClient`. `FakeHttpResponse.builder()` fills that gap:

```java
HttpResponse<User> response = FakeHttpResponse.<User>builder()
        .statusCode(200)             // default 200
        .header("X-Request-Id", "abc123")
        .body(user)                  // default null
        .build();

// A redirect the client did not follow — body is absent, matching real client behavior
HttpResponse<User> redirect = FakeHttpResponse.<User>builder()
        .statusCode(302)
        .header("Location", "/users/42")
        .build();
```

`uri(URI)`, `version(HttpClient.Version)`, `request(HttpRequest)`,
`previousResponse(HttpResponse<T>)`, and `sslSession(SSLSession)` are also available for
tests that need to simulate a redirect chain or otherwise assert against those fields —
most tests never need them.

### `FakeExceptions` — canned exceptions from a status code

Most tests know up front exactly which exception they want and can just construct it
directly (`new NotFoundException("missing")`). For data-driven tests iterating a table
of status codes, `FakeExceptions.forStatusCode(int)` /
`FakeExceptions.forStatusCode(int, String body)` look up the same status-code-to-type
mapping `client` itself uses internally, falling back to `ClientException` /
`ServerException` for unrecognized `4xx` / `5xx` codes:

```java
FakeGetSpec spec = FakeGetSpec.builder()
        .exception(FakeExceptions.forStatusCode(404))
        .build();
```

### Asserting what your code sent — `recorded*` accessors

Every `Fake*Spec` records each builder-chain call and exposes it back via a
`recorded*` accessor, so you can assert your code under test built the request you
expected:

| Accessor                       | Reflects                                        |
|----------------------------------|----------------------------------------------------------|
| `recordedPath()`                 | The path template from the last `path(...)` call |
| `recordedPathParameters()`       | Path placeholder substitutions                   |
| `recordedParameters()`           | Query parameters, keyed by name                  |
| `recordedHeaders()`              | Request headers, keyed by name                   |
| `recordedCookies()`              | Request cookies                                  |
| `recordedSecurity()`             | The `SecurityProvider` passed to `security(...)` |
| `recordedTags()`                 | Tags, keyed by tag key                           |
| `recordedReadTimeout()`          | Per-call `readTimeout(...)` (all verbs but download/SSE) |
| `recordedIdleTimeout()`          | Per-call `idleTimeout(...)` (download/SSE only)  |

`FakePostSpec`/`FakePutSpec`/`FakePatchSpec` additionally expose `recordedBody()`,
`recordedFormUrlEncodedBody()`, `recordedCompressionRequested()`, and
`recordedContentCompressor()` — `FakePostSpec`/`FakePutSpec` (but not `FakePatchSpec`,
which has no `body(FormData)` overload) also expose `recordedFormDataBody()`.
`FakeGetSpec`/`FakePostSpec`/`FakePutSpec`/`FakePatchSpec` expose
`recordedResponseType()`/`recordedGenericResponseType()`, reflecting whichever of
`send(Class)`/`send(GenericType)` (or their async counterparts) was invoked.

### Downloads and SSE

`FakeDownloadSpec` and `FakeSseSpec` resolve `stream()`/`streamAsync()` to a canned
`HttpResponse<InputStream>` — supply any `InputStream` as the body, including one
backed by an in-memory byte array. Use a valid stream to simulate a downloaded file
or well-formed SSE bytes for a test's own parser, or a broken/incomplete stream for a
negative test case:

```java
FakeSseSpec spec = FakeSseSpec.builder()
        .response(FakeHttpResponse.<InputStream>builder()
                .statusCode(200)
                .body(new ByteArrayInputStream(
                        "data: hello\n\n".getBytes(StandardCharsets.UTF_8)))
                .build())
        .build();
```

### Async terminal methods

`sendAsync(...)`/`streamAsync()` resolve immediately against the same canned response
or exception — a canned exception completes the returned `CompletableFuture`
exceptionally rather than throwing synchronously, matching the real client's behavior.

---

## 21. Complete examples

### Retry on transient failures

```java
RetryPolicy retryPolicy = RetryPolicy.builder()
        .maxAttempts(4)
        .on(RetryOn.GATEWAY_ERRORS)
        .on(RetryOn.TOO_MANY_REQUESTS)
        .delay(RetryDelay.exponential(Duration.ofSeconds(1)))
        .honorRetryAfterHeader(Duration.ofSeconds(60))
        .build();

Client client = Client.builder()
        .configuration(c -> c
                .uri(URI.create("https://api.example.com"))
                .connectTimeout(Duration.ofSeconds(5))
                .readTimeout(Duration.ofSeconds(30))
                .serializer(JacksonSerializer.builder().build()))
        .retryPolicy(retryPolicy)
        .build();

// A 503 or 429 response (or a gateway error) is retried automatically, up to 4 total
// attempts, with no code at the call site needed to opt in.
List<Order> orders = client.get()
        .path("/orders")
        .send(new GenericType<List<Order>>() {})
        .body();
```

### Production-grade client — auth, compression, logging, observability

```java
JacksonSerializer serializer = JacksonSerializer.builder().build();

Client client = Client.builder()
        .configuration(c -> c
                .uri(URI.create("https://api.example.com"))
                .connectTimeout(Duration.ofSeconds(5))
                .readTimeout(Duration.ofSeconds(30))
                .serializer(serializer)
                .decompress()                                 // gzip response decompression
                .logging(l -> l
                        .maxBodySize(4096)
                        .redactHeaders("X-Api-Key")
                        .redactFields("password", "secret")))
        .security(BearerTokenSecurityProvider.builder()
                .token(() -> tokenStore.currentToken())
                .build())
        .retryPolicy(RetryPolicy.builder()
                .on(RetryOn.GATEWAY_ERRORS)
                .delay(RetryDelay.exponential(Duration.ofSeconds(1)))
                .build())
        .eventListener(new ClientEventListener() {
            @Override
            public void onRequestCompleted(RequestCompletedEvent event) {
                latency.record(event.latency());
            }

            @Override
            public void onRequestFailed(RequestFailedEvent event) {
                errorsByType.increment(event.cause().getClass().getSimpleName());
            }
        })
        .build();
```

### Multipart file upload with JSON metadata

```java
Document document = client.post()
        .path("/documents")
        .body(FormData.of(
                FormPart.json("metadata", new DocumentMetadata(title, tags)),
                FormPart.file("file", new File("report.pdf"), MediaType.of("application/pdf"))
        ))
        .send(Document.class)
        .body();
```

Both parts here are retryable: `FormPart.json(...)` is a scalar, in-memory part (always
replayable), and `FormPart.file(name, File, ...)` reopens a fresh stream from disk on
every attempt — so this request is eligible for automatic retry if a `RetryPolicy` is
configured. See [9. Request bodies](#9-request-bodies) for the full `FormPart` factory
reference, and [17. Retry policy](#17-retry-policy) for the idempotency/multipart retry
rules.

### Testing code that calls the client above

```java
FakePostSpec spec = FakePostSpec.builder()
        .response(FakeHttpResponse.<Document>builder()
                .statusCode(201)
                .body(new Document("d-1", title))
                .build())
        .build();

Client fakeClient = FakeClient.builder()
        .post(() -> spec)
        .build();

Document result = new DefaultDocumentClient(fakeClient).upload(title, tags, reportFile);

assertEquals("d-1", result.id());
assertEquals("/documents", spec.recordedPath().orElseThrow());
assertTrue(spec.recordedFormDataBody().isPresent());
```

See [20. Unit testing — client-test-support](#20-unit-testing--client-test-support) for
the full `client-test-support` reference.
