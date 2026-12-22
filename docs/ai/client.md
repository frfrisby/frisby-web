# HTTP Client — `software.frisby.web`

This document describes the complete public API for the `client` module.
Attach this document when writing code that uses `frisby-web` to call remote HTTP services.

---

## Maven coordinates

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client</artifactId>
</dependency>
```

---

## Quick start

```java
// 1. Build a serializer (see serialization.md)
JacksonSerializer serializer = JacksonSerializer.builder().build();

// 2. Build a client
Client client = Client.builder()
        .configuration(
                ClientConfiguration.builder()
                        .uri(URI.create("https://api.example.com"))
                        .connectTimeout(Duration.ofSeconds(5))
                        .readTimeout(Duration.ofSeconds(30))
                        .serializer(serializer)
                        .build()
        )
        .build();

// 3. Make requests
User user = client.get()
        .path("/users/{id}", "id", userId)
        .send(User.class)
        .body();
```

---

## `Client`

The entry point.  One instance per target service, reused for the application lifetime.

```java
static ClientBuilder builder()   // factory — returns ClientBuilder
GetSpec    get()
PostSpec   post()
PutSpec    put()
PatchSpec  patch()
DeleteSpec delete()
HeadSpec   head()
ClientConfiguration configuration()
```

---

## `ClientBuilder`

| Method                                                     | Required | Notes                                                         |
|------------------------------------------------------------|----------|---------------------------------------------------------------|
| `configuration(ClientConfiguration)`                       | ✅       | Base URI, timeouts, serializer                                |
| `configuration(UnaryOperator<ClientConfigurationBuilder>)` | —        | Lambda convenience overload                                   |
| `security(SecurityProvider)`                               | —        | Default auth for all requests; per-request override available |
| `eventListener(ClientEventListener)`                       | —        | Metrics / tracing hook; defaults to no-op                     |
| `build()`                                                  | —        | Throws `IllegalStateException` if no configuration provided   |

---

## `ClientConfiguration` / `ClientConfigurationBuilder`

Obtain via `ClientConfiguration.builder()`.

### Required options

| Method                       | Description                                                                                                                                                                                               |
|------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `uri(URI)`                   | Base URI.  All request paths are resolved against this.                                                                                                                                                   |
| `connectTimeout(Duration)`   | Max time to establish a TCP connection.                                                                                                                                                                   |
| `readTimeout(Duration)`      | Max time to wait for a response after sending.  Connection-wide default; `GetSpec`/`PostSpec`/`PutSpec`/`PatchSpec`/`DeleteSpec`/`HeadSpec` each also expose a per-call `readTimeout(Duration)` override. |
| `serializer(JsonSerializer)` | JSON serializer for request/response bodies.                                                                                                                                                              |

### Optional options

| Method                                | Default                 | Description                                                                                                                           |
|---------------------------------------|-------------------------|---------------------------------------------------------------------------------------------------------------------------------------|
| `sslContext(SSLContext)`              | JDK default             | Custom TLS — private CA, mTLS.                                                                                                        |
| `redirectPolicy(HttpClient.Redirect)` | `NORMAL`                | `NORMAL` follows HTTP→HTTP and HTTPS→HTTPS redirects.  `NEVER` returns 3xx directly; `response.body()` will be `null` for 3xx.        |
| `httpVersion(HttpClient.Version)`     | `HTTP_1_1`              | Set to `HTTP_2` for HTTP/2.                                                                                                           |
| `idleTimeout(Duration)`               | `readTimeout()`'s value | See [Timeouts — `connectTimeout` vs. `readTimeout` vs. `idleTimeout`](#timeouts--connecttimeout-vs-readtimeout-vs-idletimeout) below. |
| `decompress()`                        | —                       | Registers built-in gzip decompressor; adds `Accept-Encoding: gzip`.                                                                   |
| `decompress(ContentDecompressor)`     | —                       | Custom decompressor (e.g. brotli).  Calls are additive.                                                                               |
| `executor(ExecutorService)`           | Shared default          | Custom thread pool or virtual threads (Java 21+).                                                                                     |
| `logging(ClientLoggingConfiguration)` | See below               | Header/field redaction and body size cap for log entries.                                                                             |

`build()` throws `DuplicateElementsException` if two registered decompressors share the
same `encoding()` token.

---

## Timeouts — `connectTimeout` vs. `readTimeout` vs. `idleTimeout`

Three distinct timeout concepts, each bounding a different phase of a request:

| Concept          | Bounds                                                                    | Applies to                                                                                                                                                                                                                    |
|------------------|---------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `connectTimeout` | Time to establish the TCP connection.                                     | Every request.                                                                                                                                                                                                                |
| `readTimeout`    | Time from request sent to the full response received.                     | `send(...)`/`sendAsync(...)` calls only — fully-buffered JSON bodies.  Each non-streaming spec (`GetSpec`/`PostSpec`/`PutSpec`/`PatchSpec`/`DeleteSpec`/`HeadSpec`) also exposes a per-call `readTimeout(Duration)` override. |
| `idleTimeout`    | Time-to-first-byte **and** the gap since the most recently received byte. | Stream-producing calls only — `DownloadSpec`/`SseSpec` (`download()`/`sse()`).                                                                                                                                                |

`idleTimeout` is the sole timeout concept for a streamed response — there is no
separate first-byte-only knob anywhere in this library. It feeds two mechanisms with
one value:

1. The JDK's own `HttpRequest.Builder#timeout(idleTimeout)` — bounds time-to-first-byte,
   exactly like `readTimeout` bounds a non-streaming call end-to-end.
2. A shared, internal idle-stream watchdog — a single daemon-thread
   `ScheduledExecutorService` common to every `Client` instance (not one thread per
   stream) — that tracks the gap since the most recently received byte on every
   currently-open stream it produced, and forcibly closes any stream whose gap exceeds
   its own `idleTimeout`. Closing unblocks a thread parked in `read()` with an
   `IOException`, instead of leaving it blocked forever. This guards against a stall the
   JDK's own `readTimeout`/`timeout()` mechanism cannot detect once headers have already
   arrived — a server that accepts the connection, sends a few bytes, then goes silent
   (box crash, an upstream load balancer blackholing the socket with no RST ever sent,
   etc.).

A stream that is properly closed or drained to EOF deregisters itself from the watchdog
immediately, at no ongoing cost. A stream the caller never closes or drains is
eventually closed once idle past `idleTimeout` — a free, partial self-healing
improvement over an abandoned stream leaking its underlying socket forever.

`ClientConfiguration.idleTimeout()` is the connection-wide default, applied to every
stream-producing call unless overridden. A per-call `idleTimeout(Duration)` override is
also available directly on `DownloadSpec`/`SseSpec`, for a single slow or bulky endpoint
that shouldn't force loosening the default for every other call made through the same
`Client`.

`ClientConfiguration.readTimeout()` is the equivalent connection-wide default for
non-streaming calls. A per-call `readTimeout(Duration)` override is available on each of
`GetSpec`/`PostSpec`/`PutSpec`/`PatchSpec`/`DeleteSpec`/`HeadSpec`, for the same
reason — e.g. a long-polling `GET` endpoint the server may hold open for up to 30
seconds waiting for data, without forcing that longer timeout onto every other call made
through the same `Client`.

### Large file uploads via multipart `FormData`

There is no separate upload-side watchdog or stall timeout analogous to `idleTimeout`.
Multipart bodies (`PostSpec`/`PutSpec`/`PatchSpec` with a `FormData` body) stream
directly from the file/stream part via the JDK `HttpClient`'s body publisher, and
`readTimeout` bounds that entire exchange — including the time spent writing the body,
not just the time spent waiting for a response afterward. For an endpoint expected to
receive large uploads, set a per-call `readTimeout(Duration)` generous enough to cover
the slowest upload it will see (it can be computed dynamically, e.g. from the known or
expected payload size) rather than raising the connection-wide default. Because the
override is scoped to a single call, this does not force a longer timeout onto any other
endpoint made through the same `Client` — the exact problem with a single global,
request-wide timeout applied uniformly to every call regardless of payload size.

---

## Logging configuration — `ClientLoggingConfiguration` / `ClientLoggingConfigurationBuilder`

Controls what appears in client-side log entries.

```java
ClientLoggingConfiguration logging = ClientLoggingConfiguration.builder()
        .maxBodySize(4096)                               // default: 8192 (8 KB); 0 = disable body logging
        .redactHeaders("X-Api-Key", "X-Amzn-Oidc-Data")  // always masked: Authorization, Cookie, Set-Cookie
        .redactFields("password", "token")               // JSON field values replaced with [redacted]
        .build();
```

- `redactHeaders` matching is case-insensitive.
- `redactFields` matching is case-sensitive; only `String`-typed JSON fields are affected.
- Calls to `redactHeaders` and `redactFields` are cumulative.

**Control-character sanitization (unconditional, not configurable):** before any log
entry is written — the full detail block, the compact one-liner, and the URI in `INFO`
logs — control characters are replaced with a visible `\xHH` escape sequence via
`software.frisby.core.util.ControlCharacters`. This covers ASCII C0/C1 control codes,
including ANSI/VT100 terminal escape sequences, so a request/response body or header
value containing one cannot manipulate a terminal later used to view the raw log file.
`\t` and `\n` are preserved unchanged (purely structural for multi-line output); every
other control character is escaped, including `\r`. This applies at every log level
regardless of `redactHeaders` / `redactFields` and cannot be disabled.

Pass to `ClientConfigurationBuilder.logging(logging)`.

---

## HTTP verb specs — common methods

All six specs (`GetSpec`, `PostSpec`, `PutSpec`, `PatchSpec`, `DeleteSpec`, `HeadSpec`)
share the following builder methods:

### `path(String path)`
Sets the URI path, resolved against the base URI.  Leading/trailing slashes normalized.

### `path(String path, String parameterId, String parameterValue)`
Single named placeholder substitution:
```java
client.get().path("/users/{id}", "id", userId)
```

### `path(String path, PathParameter... parameters)`
Multiple named placeholder substitutions:
```java
client.get().path(
        "/teams/{teamId}/members/{memberId}",
        PathParameter.of("teamId", teamId),
        PathParameter.of("memberId", memberId)
)
```

### `parameter(String name, String value)`
Appends a query parameter.

### `parameter(String name, String... values)`
Appends a multivalued query parameter — one `name=value` pair per value.

### `header(String name, String value)` / `header(String name, String... values)`
Adds a request header.  The following headers are client-managed and **must not** be set
manually: `Accept`, `Accept-Encoding`, `Content-Type`, `Content-Length`,
`Content-Encoding`, `Transfer-Encoding`.  Attempting to set any of these throws
`IllegalArgumentException`.

### `cookie(HttpCookie cookie)`
Adds a cookie to the request.

### `security(SecurityProvider provider)`
Overrides the default security provider for this individual request.

### `readTimeout(Duration timeout)`
Overrides, for this call only, the connection-wide `ClientConfiguration#readTimeout()`
default. See
[Timeouts — `connectTimeout` vs. `readTimeout` vs. `idleTimeout`](#timeouts--connecttimeout-vs-readtimeout-vs-idletimeout)
above for the full mechanism. Useful when a single endpoint is known to be slower than
the rest — e.g. a long-polling `GET` — without forcing that longer timeout onto every
other call made through the same `Client`.

### `tag(String key, String value)`
Attaches a low-cardinality metric label to this request. Additive — call multiple times
to attach multiple labels; a duplicate `key` overwrites the previously set value. Flows
through unchanged to `RequestCompletedEvent#tags()` / `RequestFailedEvent#tags()` as a
`Map<String, String>`. Available on every verb spec (`GetSpec`, `PostSpec`, `PutSpec`,
`PatchSpec`, `DeleteSpec`, `HeadSpec`, `DownloadSpec`, `SseSpec`). Intended purely for
metrics-publishing convenience — e.g. tagging a call with its operation name
(`"GetUser"`) so a `ClientEventListener` can report it without reverse-engineering it
from `event.uri()`, which often contains high-cardinality path identifiers.

---

## `GetSpec`

```java
// Typed JSON deserialization
<T> HttpResponse<T>                    send(Class<T> responseType)
<T> HttpResponse<T>                    send(GenericType<T> responseType)

// Async variants
<T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType)
<T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType)
```

Deserialization is performed only for `2xx` responses.  With `NEVER` redirect policy,
a `3xx` returns a response with a `null` body — always check `statusCode()` first.

`GetSpec` has no streaming terminal methods — `download()`/`downloadAsync()` live on
`DownloadSpec` (`Client.download()`) instead, so that a per-call `idleTimeout` override
can never be a silent no-op on a call that isn't actually stream-producing. See
`DownloadSpec` below.

---

## `PostSpec` / `PutSpec`

Both support JSON, multipart, and form-encoded bodies.

### Body methods

```java
PostSpec body(Object body)          // JSON — serialized via configured JsonSerializer
PostSpec body(FormData formData)    // multipart/form-data
PostSpec body(FormUrlEncoded form)  // application/x-www-form-urlencoded
```

### Compression (JSON bodies only)
```java
PostSpec compress()                             // gzip (built-in)
PostSpec compress(ContentCompressor compressor) // custom algorithm
```

Calling `compress()` with a `FormData` or `FormUrlEncoded` body throws
`IllegalStateException` at send time.

### Send methods
```java
<T> HttpResponse<T>                    send(Class<T> responseType)
<T> HttpResponse<T>                    send(GenericType<T> responseType)
HttpResponse<Void>                     send()
<T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType)
<T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType)
CompletableFuture<HttpResponse<Void>>  sendAsync()
```

---

## `PatchSpec`

Identical to `PostSpec` / `PutSpec` except:
- **No `FormData` body support** — `PATCH` carries a change description; file upload
  belongs on `POST` or `PUT`.
- Supports `body(Object)` and `body(FormUrlEncoded)` only.
- For formal patch formats (RFC 7396 merge-patch, RFC 6902 json-patch), set the
  `Content-Type` header explicitly before calling `body()`:
  ```java
  client.patch()
          .path("/users/{id}", "id", userId)
          .header(Headers.CONTENT_TYPE, "application/merge-patch+json")
          .body(partialUser)
          .send();
  ```

---

## `DeleteSpec`

No body.

```java
HttpResponse<Void>                    send()
CompletableFuture<HttpResponse<Void>> sendAsync()
```

---

## `HeadSpec`

No body; response body is always empty.  Use the response headers.

```java
HttpResponse<Void>                    send()
CompletableFuture<HttpResponse<Void>> sendAsync()
```

Common uses: existence checks, `Content-Length` pre-flight, cache validation via `ETag`
/ `Last-Modified`, lightweight liveness probes.

---

## `DownloadSpec`

Obtained from `Client.download()` (not `Client.get()`). Split off of `GetSpec`
specifically so the per-call `idleTimeout(Duration)` override below can never be a
silent no-op — `GetSpec` is shared by fully-buffered `send(...)`/`sendAsync(...)` calls,
for which no idle-stream concept applies, so an `idleTimeout` override placed there
instead would silently do nothing whenever the next call made happened to be a
`send(...)`.

```java
DownloadSpec path(String path)
DownloadSpec path(String path, String parameterId, String parameterValue)
DownloadSpec path(String path, PathParameter... parameters)
DownloadSpec parameter(String name, String value)
DownloadSpec parameter(String name, String... values)
DownloadSpec header(String name, String value)
DownloadSpec header(String name, String... values)
DownloadSpec cookie(HttpCookie cookie)
DownloadSpec security(SecurityProvider provider)
DownloadSpec tag(String key, String value)
DownloadSpec idleTimeout(Duration timeout)

HttpResponse<InputStream>                    stream()
CompletableFuture<HttpResponse<InputStream>> streamAsync()
```

- `stream()`/`streamAsync()` return the raw response body as a watchdog-tracked
  `InputStream` — the caller is responsible for closing it. A stall past the effective
  `idleTimeout` — before the first byte or at any point afterward — closes the stream
  automatically, unblocking a pending `read()` with an `IOException`, rather than
  blocking it forever.
- `idleTimeout(Duration)` overrides, for this call only, the connection-wide
  `ClientConfiguration#idleTimeout()` default. See
  [Timeouts — `connectTimeout` vs. `readTimeout` vs. `idleTimeout`](#timeouts--connecttimeout-vs-readtimeout-vs-idletimeout)
  above for the full mechanism. Useful when a single slow or bulky download endpoint
  shouldn't force loosening the default for every other call made through the same
  `Client`.

```java
HttpResponse<InputStream> file = client.download()
        .path("/documents/{id}", "id", docId)
        .stream();

// Non-blocking
client.download()
        .path("/documents/{id}", "id", docId)
        .streamAsync()
        .thenAccept(response -> process(response.body()));
```

---

## `FormData` — multipart/form-data

```java
FormData formData = FormData.of(
        FormPart.file("file", new File("report.pdf")),            // File-backed; retryable
        FormPart.file("file", new File("report.pdf"), mediaType),  // File-backed, explicit Content-Type
        FormPart.file("file", new File("tmp8f3a9c2b"), "report.pdf"),            // File-backed, renamed in-flight
        FormPart.file("file", new File("tmp8f3a9c2b"), "report.pdf", mediaType), // renamed, explicit Content-Type
        FormPart.file("file", inputStream, "report.pdf"),          // stream-backed; never retried
        FormPart.file("file", inputStream, "report.pdf", mediaType), // stream-backed, explicit Content-Type
        FormPart.json("metadata", metadataObject),                 // JSON entity part
        FormPart.text("category", "invoices")                      // plain-text scalar
);
```

- `FormData.of(FormPart...)` and `FormData.of(List<FormPart>)` — at least one part required.
- Parts are transmitted in the order they were provided.
- Supported by `PostSpec` and `PutSpec` only.

### File-backed vs. stream-backed file parts and retry eligibility

- `FormPart.file(name, File[, fileName][, MediaType])` — a fresh `InputStream` is opened
  from the file on every request attempt, so the part is replayable. The file must exist,
  be a regular file, and be readable at the time the part is created (fail-fast); it must
  remain present and readable for the lifetime of any retries. The `filename` in
  `Content-Disposition` defaults to `File#getName()`, or the explicit `fileName` argument
  when supplied — effectively renaming the file in-flight.
- `FormPart.file(name, InputStream, fileName[, MediaType])` — the stream can only be read
  once, so the part is never replayable.
- `FormData.isReplayable()` returns `true` only when every part is File-backed and/or a
  scalar part (`json`/`text`/`entity`) — a single stream-backed part makes the entire
  `FormData` non-replayable. A configured `RetryPolicy` only retries multipart requests
  when `isReplayable()` is `true` — see [Retry policy](#retry-policy--retrypolicy--retrypolicybuilder).

---

## `FormUrlEncoded` — application/x-www-form-urlencoded

```java
FormUrlEncoded form = FormUrlEncoded.builder()
        .field("grant_type", "client_credentials")
        .field("client_id", clientId)
        .field("client_secret", clientSecret)
        .build();
```

- Field names must not be blank; values may be blank (represents an empty field).
- Insertion order is preserved.
- Duplicate field names overwrite each other.
- `build()` throws if no fields have been added.
- Supported by `PostSpec`, `PutSpec`, and `PatchSpec`.

---

## `PathParameter`

Used when substituting multiple named placeholders in a single call:

```java
PathParameter.of("teamId", teamId)  // id: placeholder name (without braces)
                                    // value: substitution value
```

Both `id` and `value` must not be blank.

---

## `ContentCompressor` — custom request body compression

```java
ContentCompressor brotli = ContentCompressor.of("br", bytes -> myBrotliLib.compress(bytes));
```

- `encoding()` — returns the `Content-Encoding` token (e.g. `"br"`).
- `compress(byte[])` — compresses and returns the bytes.
- `ContentCompressor.of(String encoding, BodyCompressor compressor)` — factory method.
- Use the no-arg `compress()` on the spec for the built-in `gzip` algorithm.

---

## Events — `ClientEventListener`

Register via `ClientBuilder.eventListener(listener)`.  Exactly one callback fires per
request — they are mutually exclusive.

```java
void onRequestCompleted(RequestCompletedEvent event)  // 2xx response; no exception thrown
void onRequestFailed(RequestFailedEvent event)        // any exception thrown (4xx/5xx or transport)
```

**Important — retry context:** when a `RetryPolicy` is configured and the request is
eligible for retry, `onRequestFailed` fires **once per failed attempt**.  Use
`event.retryAttempt()` to distinguish intermediate failures from terminal ones.

### `RequestCompletedEvent` (record)
```
method()      String                — "GET", "POST", etc.
uri()         URI                   — full resolved URI including query parameters
statusCode()  int                   — HTTP response status code
latency()     Duration              — time from send to response headers fully received
successful()  boolean               — true for 2xx
tags()        Map<String, String>   — caller-supplied labels from tag(String, String); empty if none
```

### `RequestFailedEvent` (record)
```
method()        String             — "GET", "POST", etc.
uri()           URI                — full resolved URI
statusCode()    Optional<Integer>  — present for 4xx/5xx; empty for transport failures
latency()       Duration           — time from send to failure
cause()         Throwable          — the exception
retryAttempt()  Optional<Integer>  — 1-based attempt number when in a retry context;
                                     empty when no retry policy applies or request was
                                     ineligible (non-replayable multipart body — see
                                     FormData#isReplayable() — or non-idempotent method
                                     without allowNonIdempotent())
tags()          Map<String, String> — caller-supplied labels from tag(String, String); empty if none
```

Factory methods:
```java
RequestFailedEvent.transportFailure(method, uri, latency, cause)         // retryAttempt empty
RequestFailedEvent.httpFailure(method, uri, statusCode, latency, cause)  // retryAttempt empty
event.withRetryAttempt(int attempt)                                      // returns copy with attempt set
```

---

## `ResponseStatus`

An enum covering standard HTTP status codes with reason phrases.

```java
ResponseStatus status = ResponseStatus.fromCode(404);   // NOT_FOUND
status.code()           // 404
status.reason()         // "Not Found"
status.isSuccess()      // false (2xx)
status.isClientError()  // true  (4xx)
status.isServerError()  // false (5xx)
```

Unknown codes return `ResponseStatus.UNKNOWN`.

---

## Exception hierarchy

All HTTP error exceptions extend `HttpResponseException`.  The client throws on `4xx` / `5xx`
responses and on transport failures.

| Exception                             | Trigger                                                              |
|---------------------------------------|----------------------------------------------------------------------|
| `BadRequestException`                 | 400                                                                  |
| `UnauthorizedException`               | 401                                                                  |
| `ForbiddenException`                  | 403                                                                  |
| `NotFoundException`                   | 404                                                                  |
| `MethodNotAllowedException`           | 405                                                                  |
| `NotAcceptableException`              | 406                                                                  |
| `RequestTimeoutException`             | 408                                                                  |
| `ConflictException`                   | 409                                                                  |
| `GoneException`                       | 410                                                                  |
| `PayloadTooLargeException`            | 413                                                                  |
| `UnsupportedMediaTypeException`       | 415                                                                  |
| `UnprocessableEntityException`        | 422                                                                  |
| `TooManyRequestsException`            | 429                                                                  |
| `InternalServerErrorException`        | 500                                                                  |
| `NotImplementedException`             | 501                                                                  |
| `BadGatewayException`                 | 502                                                                  |
| `ServiceUnavailableException`         | 503                                                                  |
| `GatewayTimeoutException`             | 504                                                                  |
| `HttpResponseException`               | Any other `4xx` / `5xx`                                              |
| `ConnectException`                    | TCP connection refused or reset                                      |
| `ConnectTimeoutException`             | `connectTimeout` exceeded                                            |
| `ReadTimeoutException`                | `readTimeout` exceeded                                               |
| `TooManyRedirectsException`           | Redirect loop detected                                               |
| `AbortedException`                    | Request aborted by the JDK HTTP client                               |
| `TransportException`                  | Other transport-layer failure                                        |
| `UriSyntaxException`                  | Malformed URI or unresolved path parameter                           |
| `UnsupportedContentEncodingException` | Server returned a `Content-Encoding` with no registered decompressor |
| `ResponseDeserializationException`    | Deserialization of a response body failed                            |

---

## Retry policy — `RetryPolicy` / `RetryPolicyBuilder`

Attach to `ClientBuilder.retryPolicy(RetryPolicy)` to enable automatic retries.
When not configured the default is `RetryPolicy.none()` — no retries.

### Quick example

```java
RetryPolicy policy = RetryPolicy.builder()
        .maxAttempts(3)                                        // 1 initial + 2 retries
        .on(RetryOn.GATEWAY_ERRORS)                            // 502, 503, 504
        .on(RetryOn.TOO_MANY_REQUESTS)                         // 429
        .delay(RetryDelay.exponential(Duration.ofSeconds(1)))  // ~1 s, ~2 s, …  (capped at 30 s)
        .honorRetryAfterHeader(Duration.ofSeconds(60))         // honor Retry-After ≤ 60 s
        .build();

Client client = Client.builder()
        .configuration(config)
        .retryPolicy(policy)
        .build();
```

### `RetryPolicyBuilder` methods

| Method                                | Default       | Description                                                               |
|---------------------------------------|---------------|---------------------------------------------------------------------------|
| `maxAttempts(int)`                    | `3`           | Maximum total executions (initial attempt + retries).                     |
| `on(RetryOn...)`                      | —             | Additive; registers conditions that trigger a retry.                      |
| `on(Collection<RetryOn>)`             | —             | Convenience overload for `Set` constants.                                 |
| `delay(RetryDelay)`                   | `linear(1 s)` | Back-off strategy between retries.                                        |
| `honorRetryAfterHeader()`             | —             | Use `Retry-After` header value if ≤ 5 minutes; else fall back to `delay`. |
| `honorRetryAfterHeader(Duration cap)` | —             | Same, with an explicit cap.                                               |
| `allowNonIdempotent()`                | —             | Also retry `POST`, `PUT`, `PATCH`.                                        |
| `build()`                             | —             | Returns a `RetryPolicy`.                                                  |

### `RetryOn` enum values

| Value                 | Triggers on                           |
|-----------------------|---------------------------------------|
| `REQUEST_TIMEOUT`     | HTTP `408`                            |
| `TOO_MANY_REQUESTS`   | HTTP `429`                            |
| `BAD_GATEWAY`         | HTTP `502`                            |
| `SERVICE_UNAVAILABLE` | HTTP `503`                            |
| `GATEWAY_TIMEOUT`     | HTTP `504`                            |
| `CONNECT_FAILURE`     | TCP connection refused / unreachable  |
| `CONNECT_TIMEOUT`     | `connectTimeout` exceeded             |
| `READ_TIMEOUT`        | `readTimeout` exceeded                |
| `TRANSPORT_FAILURE`   | SSL/TLS errors and other I/O failures |

### Convenience constants on `RetryOn`

```java
RetryOn.GATEWAY_ERRORS    // BAD_GATEWAY, SERVICE_UNAVAILABLE, GATEWAY_TIMEOUT
RetryOn.TRANSPORT_ERRORS  // CONNECT_FAILURE, CONNECT_TIMEOUT, READ_TIMEOUT
```

### `RetryDelay` strategies

```java
RetryDelay.fixed(Duration.ofSeconds(2))                                 // always 2 s
RetryDelay.linear(Duration.ofSeconds(1))                                // 1 s, 2 s, 3 s, … capped at 30 s
RetryDelay.linear(Duration.ofSeconds(1), Duration.ofSeconds(10))        // linear with custom cap
RetryDelay.exponential(Duration.ofSeconds(1))                           // ~1 s, ~2 s, ~4 s, … capped at 30 s
RetryDelay.exponential(Duration.ofMillis(500), Duration.ofSeconds(60))  // custom cap
```

`RetryDelay` is a `@FunctionalInterface` — supply a lambda for custom logic.

### Pre-flight checks (never retried)

- **Non-replayable multipart bodies** — a `FormData` containing one or more
  stream-backed (`FormPart.file(name, InputStream, ...)`) parts cannot be replayed;
  retry is silently skipped regardless of policy. File-backed parts
  (`FormPart.file(name, File, ...)`) and scalar parts (`json`/`text`/`entity`) **are**
  replayable — see `FormData#isReplayable()`.
- **Non-idempotent methods** (`POST`, `PUT`, `PATCH`) — blocked unless `allowNonIdempotent()` is set.

### Sync vs. async retry behavior

| Path          | Retry mechanism                                          |
|---------------|----------------------------------------------------------|
| `send()`      | `Thread.sleep(delay)` on the calling thread.             |
| `sendAsync()` | `ScheduledExecutorService.schedule(...)` — never blocks. |

Thread interruption during a sync retry sleep restores the interrupt flag and throws `AbortedException`.

### Custom implementation

```java
public class MyRetryPolicy implements RetryPolicy {
    @Override
    public Optional<Duration> retryDelay(int attempt, RuntimeException failure) {
        if (attempt >= 3) return Optional.empty();
        if (failure instanceof ServiceUnavailableException) {
            return Optional.of(Duration.ofSeconds(attempt * 5L));
        }
        return Optional.empty();
    }
}
```

---

## Complete example — production-grade client

```java
JacksonSerializer serializer = JacksonSerializer.builder().build();

Client client = Client.builder()
        .configuration(
                ClientConfiguration.builder()
                        .uri(URI.create("https://api.example.com"))
                        .connectTimeout(Duration.ofSeconds(5))
                        .readTimeout(Duration.ofSeconds(30))
                        .serializer(serializer)
                        .decompress()                                 // gzip response decompression
                        .logging(l -> l
                                .maxBodySize(4096)
                                .redactHeaders("X-Api-Key")
                                .redactFields("password", "secret"))
                        .build()
        )
        .eventListener(new ClientEventListener() {
            @Override
            public void onRequestCompleted(RequestCompletedEvent event) {
                // record latency metric
            }
            @Override
            public void onRequestFailed(RequestFailedEvent event) {
                // increment error counter
            }
        })
        .build();
```

