# Client Test Support — `software.frisby.web`

This document describes the complete public API for the `client-test-support` module.
Attach this document when writing unit tests for code that calls remote HTTP services
through `frisby-web`'s `Client`.

`client-test-support` provides handwritten fakes for `Client` and every `*Spec`
builder it returns — `GetSpec`, `PostSpec`, `PutSpec`, `PatchSpec`, `DeleteSpec`,
`HeadSpec`, `DownloadSpec`, `SseSpec` — so code built on `client` can be unit tested
with no real HTTP call, no test HTTP server, and no mocking framework dependency.

---

## Maven coordinates

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client-test-support</artifactId>
    <scope>test</scope>
</dependency>
```

---

## Quick start

```java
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

assertEquals("/users/{id}", spec.recordedPath().orElseThrow());
assertEquals(User.class, spec.recordedResponseType().orElseThrow());
```

---

## `FakeClient`

Implements `Client`, backed entirely by caller-supplied `Supplier<...Spec>`s — one per
verb the code under test actually invokes.

```java
static Builder builder()
GetSpec    get()
PostSpec   post()
PutSpec    put()
PatchSpec  patch()
DeleteSpec delete()
HeadSpec   head()
SseSpec    sse()
DownloadSpec download()
ClientConfiguration configuration()
```

A verb method invokes its configured `Supplier` once per call and returns the result —
return the same spec instance every time to assert against it after the fact, or build
a fresh one per call. Calling a verb method with **no supplier configured** throws
`UnsupportedOperationException`. `configuration()` throws `UnsupportedOperationException`
unless a `ClientConfiguration` was supplied via `Builder.configuration(...)`.

### `FakeClient.Builder`

| Method                                    | Required | Notes                                                             |
|----------------------------------------------|----------|---------------------------------------------------------------------------|
| `get(Supplier<GetSpec>)`                    | —        | Supplier invoked by `get()`; typically returns a `FakeGetSpec`.    |
| `post(Supplier<PostSpec>)`                  | —        | Supplier invoked by `post()`; typically returns a `FakePostSpec`.  |
| `put(Supplier<PutSpec>)`                    | —        | Supplier invoked by `put()`; typically returns a `FakePutSpec`.    |
| `patch(Supplier<PatchSpec>)`                | —        | Supplier invoked by `patch()`; typically returns a `FakePatchSpec`.|
| `delete(Supplier<DeleteSpec>)`               | —        | Supplier invoked by `delete()`; typically returns a `FakeDeleteSpec`. |
| `head(Supplier<HeadSpec>)`                  | —        | Supplier invoked by `head()`; typically returns a `FakeHeadSpec`.  |
| `sse(Supplier<SseSpec>)`                    | —        | Supplier invoked by `sse()`; typically returns a `FakeSseSpec`.    |
| `download(Supplier<DownloadSpec>)`           | —        | Supplier invoked by `download()`; typically returns a `FakeDownloadSpec`. |
| `configuration(ClientConfiguration)`         | —        | Value returned by `configuration()`; optional, most tests don't need it. |
| `build()`                                   | —        | Returns the `FakeClient`.                                          |

All `Builder` setters throw `NullValueException` if passed `null`.

---

## `Fake*Spec` — shared shape

Every `Fake*Spec` (`FakeGetSpec`, `FakePostSpec`, `FakePutSpec`, `FakePatchSpec`,
`FakeDeleteSpec`, `FakeHeadSpec`, `FakeDownloadSpec`, `FakeSseSpec`) is a `public final`
class implementing its matching `client` interface, built via its own `builder()`, and
sharing this same shape:

1. **Builder-chain methods** — `path(...)`, `parameter(...)`, `header(...)`,
   `cookie(...)`, `security(...)`, `tag(...)`, and the per-verb timeout method
   (`readTimeout(Duration)` for every verb except download/SSE, `idleTimeout(Duration)`
   for `FakeDownloadSpec`/`FakeSseSpec`) each record their argument(s) and return `this`,
   exactly like the real `client` specs.
2. **Terminal method(s)** — `send(...)`/`sendAsync(...)` (or `stream()`/`streamAsync()`
   for download/SSE) resolve to whichever of a canned `HttpResponse` or a canned
   exception was configured on the spec's own `Builder`.
3. **`recorded*` accessors** — read back every builder-chain call for assertions.

### Configuring the terminal result

Each `Fake*Spec.Builder` exposes:

| Method                             | Notes                                                                 |
|-------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| `response(HttpResponse<?>)`         | Canned response returned by the terminal method(s).                    |
| `exception(RuntimeException)`       | Canned exception thrown by the terminal method(s) (sync) / used to complete the returned future exceptionally (async). |
| `build()`                           | Throws `TooManyFieldsException` if **both** `response(...)` and `exception(...)` were configured. |

`response(...)` and `exception(...)` are mutually exclusive but both optional — leaving
both unconfigured is valid, and the terminal method(s) then throw
`UnsupportedOperationException` when invoked.

`FakeDownloadSpec.Builder`/`FakeSseSpec.Builder`'s `response(...)` is typed
`HttpResponse<InputStream>` specifically (not the generic `HttpResponse<?>` the other
specs use), since those specs' terminal methods always return a fixed
`HttpResponse<InputStream>` — this catches a mismatched body type at compile time.

### Shared `recorded*` accessors (`AbstractFakeSpec`)

Every `Fake*Spec` inherits these accessors, reflecting the builder-chain calls common
to all seven verbs:

| Accessor                                          | Reflects                                                     |
|------------------------------------------------------|------------------------------------------------------------------------------|
| `Optional<String> recordedPath()`                    | The path template from the last `path(...)` call; empty if never called. |
| `List<PathParameter> recordedPathParameters()`       | Path placeholder substitutions from the last `path(...)` call.  |
| `Map<String, List<String>> recordedParameters()`     | Query parameters recorded across every `parameter(...)` call, keyed by name. |
| `Map<String, List<String>> recordedHeaders()`        | Request headers recorded across every `header(...)` call, keyed by name. |
| `List<HttpCookie> recordedCookies()`                 | Cookies recorded across every `cookie(...)` call.                |
| `Optional<SecurityProvider> recordedSecurity()`      | The `SecurityProvider` passed to `security(...)`.                |
| `Map<String, String> recordedTags()`                 | Tags recorded across every `tag(...)` call, keyed by tag key.    |

`PathParameter` has no `equals()`/`hashCode()` override — compare its `.id()`/`.value()`
fields individually rather than asserting list/object equality directly.

### Per-verb timeout accessor

| Spec(s)                                                                 | Accessor                             |
|-------------------------------------------------------------------------------------------------|--------------------------------------------|
| `FakeGetSpec`, `FakePostSpec`, `FakePutSpec`, `FakePatchSpec`, `FakeDeleteSpec`, `FakeHeadSpec` | `Optional<Duration> recordedReadTimeout()` |
| `FakeDownloadSpec`, `FakeSseSpec`                                         | `Optional<Duration> recordedIdleTimeout()` |

---

## `FakeGetSpec` / `FakeHeadSpec` / `FakeDeleteSpec`

No request body. Terminal methods:

```java
// FakeGetSpec only
<T> HttpResponse<T> send(Class<T> responseType)
<T> HttpResponse<T> send(GenericType<T> responseType)
<T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType)
<T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType)

// FakeHeadSpec / FakeDeleteSpec — fixed Void body
HttpResponse<Void> send()
CompletableFuture<HttpResponse<Void>> sendAsync()
```

`FakeGetSpec` additionally exposes `recordedResponseType()` / `recordedGenericResponseType()`
(both `Optional`, reflecting whichever overload — `Class` or `GenericType` — was invoked
by `send(...)`/`sendAsync(...)`).

---

## `FakePostSpec` / `FakePutSpec` / `FakePatchSpec`

Support request bodies and compression. Builder-chain additions beyond the shared set:

```java
PostSpec compress()
PostSpec compress(ContentCompressor compressor)
PostSpec body(Object body)
PostSpec body(FormData formData)        // FakePostSpec / FakePutSpec only — not FakePatchSpec
PostSpec body(FormUrlEncoded formUrlEncoded)
```

Terminal methods — identical shape to `FakeGetSpec` plus a no-arg `send()`/`sendAsync()`
pair returning `HttpResponse<Void>`/`CompletableFuture<HttpResponse<Void>>` (for calls
that discard the response body):

```java
<T> HttpResponse<T> send(Class<T> responseType)
<T> HttpResponse<T> send(GenericType<T> responseType)
HttpResponse<Void> send()
<T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType)
<T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType)
CompletableFuture<HttpResponse<Void>> sendAsync()
```

### Additional `recorded*` accessors

| Accessor                                              | Reflects                                                                |
|-----------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------|
| `boolean recordedCompressionRequested()`                  | Whether `compress()` or `compress(ContentCompressor)` was called.           |
| `Optional<ContentCompressor> recordedContentCompressor()` | The compressor passed to `compress(ContentCompressor)`; empty if the no-arg `compress()` was used instead, or neither was called. |
| `Optional<Object> recordedBody()`                         | The value passed to `body(Object)`.                                         |
| `Optional<FormData> recordedFormDataBody()`               | The value passed to `body(FormData)` — **`FakePostSpec`/`FakePutSpec` only**; `FakePatchSpec` has no `body(FormData)` overload and no such accessor. |
| `Optional<FormUrlEncoded> recordedFormUrlEncodedBody()`   | The value passed to `body(FormUrlEncoded)`.                                 |
| `Optional<Class<?>> recordedResponseType()`               | Reflects `send(Class)`/`sendAsync(Class)`.                                  |
| `Optional<GenericType<?>> recordedGenericResponseType()`  | Reflects `send(GenericType)`/`sendAsync(GenericType)`.                      |

`ContentCompressor` is a two-method interface (`encoding()` + `compress(byte[])`), not a
single-method functional interface — construct one for a test via the static factory
`ContentCompressor.of(String encoding, BodyCompressor compressor)`, where
`BodyCompressor` (`byte[] compress(byte[] body) throws IOException`) accepts a lambda.

---

## `FakeDownloadSpec` / `FakeSseSpec`

No request body, no response-type token — the response type is always fixed at
`HttpResponse<InputStream>`.

```java
HttpResponse<InputStream> stream()
CompletableFuture<HttpResponse<InputStream>> streamAsync()
```

Use `FakeHttpResponse.<InputStream>builder().body(inputStream).build()` to supply a
canned byte stream — including one backed by an in-memory
`new ByteArrayInputStream(bytes)` — to simulate a downloaded file or a raw SSE byte
stream. Supporting `SseSpec` this way is deliberate: it is up to the test author to
provide a stream containing valid SSE messages for a positive test, or an invalid/
incomplete one for a negative test — `client-test-support` does not currently provide
message-formatting helpers for `FakeSseSpec` beyond raw stream access.

---

## `FakeHttpResponse<T>`

`java.net.http.HttpResponse` has no public implementation or builder usable outside the
JDK's own `HttpClient` — `FakeHttpResponse` fills that gap for use as a canned terminal
result.

```java
static <T> Builder<T> builder()
```

Defaults: status code `200`, no headers, `null` body, `HttpClient.Version.HTTP_1_1`,
no request/previous-response/SSL session.

### `FakeHttpResponse.Builder<T>`

| Method                                | Validation                                                             |
|-----------------------------------------|---------------------------------------------------------------------------------|
| `statusCode(int)`                       | `NumericValueOutsideRangeException` if outside `[100, 599]`.               |
| `header(String name, String value)`     | `NullValueException`/`BlankValueException` if either argument is null/blank. |
| `header(String name, String... values)` | Same, plus `MissingElementsException` if `values` is empty.               |
| `body(T)`                               | No validation — `null` is accepted, matching a non-`2xx` response with no body. |
| `uri(URI)`                              | `NullValueException` if null.                                             |
| `version(HttpClient.Version)`           | `NullValueException` if null.                                             |
| `request(HttpRequest)`                  | `NullValueException` if null.                                             |
| `previousResponse(HttpResponse<T>)`     | `NullValueException` if null.                                             |
| `sslSession(SSLSession)`                | `NullValueException` if null.                                             |
| `build()`                               | Returns the `FakeHttpResponse<T>`.                                         |

```java
HttpResponse<User> response = FakeHttpResponse.<User>builder()
        .statusCode(200)
        .header("X-Request-Id", "abc123")
        .body(new User("42", "Ada"))
        .build();

// A redirect the client did not follow — body is absent, matching real client behavior
HttpResponse<User> redirect = FakeHttpResponse.<User>builder()
        .statusCode(302)
        .header("Location", "/users/42")
        .build();
```

---

## `FakeExceptions`

A public utility class mapping an HTTP error status code to the most specific
`HttpResponseException` subclass `client` itself would produce — for data-driven tests
iterating a table of status codes. Most tests that know their exception type up front
should just construct it directly (e.g. `new NotFoundException("missing")`); this
helper exists only for the table-driven case.

```java
static HttpResponseException forStatusCode(int statusCode)
static HttpResponseException forStatusCode(int statusCode, String body)
```

`statusCode` must be `400`-`599` inclusive (`NumericValueOutsideRangeException`
otherwise). Mirrors `client`'s internal status-code-to-exception mapping exactly,
falling back to `ClientException` for unrecognized `4xx` codes and `ServerException`
for unrecognized `5xx` codes:

```java
FakeGetSpec spec = FakeGetSpec.builder()
        .exception(FakeExceptions.forStatusCode(404))
        .build();
```

See `docs/ai/client.md`'s exception hierarchy section for the full status-code-to-type
mapping.

---

## Complete example — testing a retry-aware wrapper

```java
@Test
void getOrder_retriesOnServiceUnavailable_thenSucceeds() {
    FakeGetSpec spec = FakeGetSpec.builder()
            .response(FakeHttpResponse.<Order>builder()
                    .statusCode(200)
                    .body(new Order("o-1", "shipped"))
                    .build())
            .build();

    Client client = FakeClient.builder()
            .get(() -> spec)
            .build();

    Order result = new DefaultOrderClient(client).getOrder("o-1");

    assertEquals("shipped", result.status());
    assertEquals("/orders/{id}", spec.recordedPath().orElseThrow());
    assertEquals("o-1", spec.recordedPathParameters().get(0).value());
}

@Test
void getOrder_notFound_throwsOrderNotFoundException() {
    FakeGetSpec spec = FakeGetSpec.builder()
            .exception(FakeExceptions.forStatusCode(404))
            .build();

    Client client = FakeClient.builder()
            .get(() -> spec)
            .build();

    assertThrows(OrderNotFoundException.class,
            () -> new DefaultOrderClient(client).getOrder("missing"));
}
```
