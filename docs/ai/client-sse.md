# Server-Sent Events (SSE) Client — `software.frisby.web`

This document describes the complete public API for Server-Sent Events (SSE) support on
the client side, spanning two modules:

- **`client`** — `SseSpec` / `Client.sse()`. Raw stream access, zero dependency beyond
  the core client module. Use this if you want to write your own SSE reader.
- **`client-sse`** — `SseListener` / `SseListenerBuilder`. Typed, per-event-type callback
  dispatch with automatic reconnection, `Last-Event-ID` replay, backpressure handling,
  and observability (failures, drops, reconnects, per-event telemetry, pipeline
  occupancy), built on `software.frisby.core:concurrency`.

Attach this document (and `docs/ai/concurrency.md`, if working on `client-sse`
internals) when writing code that consumes an SSE stream with `frisby-web`.

---

## Maven coordinates

Raw stream access only — no additional dependency beyond `client`:

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client</artifactId>
</dependency>
```

Typed callback dispatch — also add:

```xml
<dependency>
    <groupId>software.frisby.web</groupId>
    <artifactId>client-sse</artifactId>
</dependency>
```

---

## Quick start — typed callback dispatch (`client-sse`)

```java
Client client = Client.builder()
        .configuration(c -> c
                .uri(URI.create("https://api.example.com"))
                .connectTimeout(Duration.ofSeconds(5))
                .readTimeout(Duration.ofSeconds(30))
                .serializer(JacksonSerializer.builder().build()))
        .build();

SseListener listener = SseListener.builder().client(client)
        .path("/notifications/stream")
        .parameter("clientId", myClientId)
        .onEvent("file-ready", SseHandler.of(FileReadyPayload.class, message ->
                processFile(message.body())))
        .onUnhandledEvent(message -> log.warn("Unknown event type: {}", message.event()))
        .observer(new SseListenerObserver() {
            @Override
            public void onError(SseErrorEvent error) {
                log.error("SSE stream error", error.cause());
            }
        })
        .build();

listener.connectAsync();   // non-blocking; returns immediately

// ... later, on shutdown ...
listener.close();          // blocks until in-flight dispatch work completes
```

## Quick start — bring your own reader (`client` only, no `client-sse` dependency)

```java
HttpResponse<InputStream> response = client.sse()
        .path("/notifications/stream")
        .parameter("clientId", myClientId)
        .stream();

try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body()))) {
    String line;
    while (null != (line = reader.readLine())) {
        // parse the text/event-stream wire format yourself
    }
}
```

---

## `SseSpec` (module: `client`)

Obtained from `Client.sse()`. Structurally identical to `GetSpec`, swapping the typed
`send()` terminals for raw stream terminals.

```java
SseSpec path(String path)
SseSpec path(String path, String parameterId, String parameterValue)
SseSpec path(String path, PathParameter... parameters)
SseSpec parameter(String name, String value)
SseSpec parameter(String name, String... values)
SseSpec header(String name, String value)
SseSpec header(String name, String... values)
SseSpec cookie(HttpCookie cookie)
SseSpec security(SecurityProvider provider)
SseSpec tag(String key, String value)
SseSpec idleTimeout(Duration timeout)

HttpResponse<InputStream>                    stream()
CompletableFuture<HttpResponse<InputStream>> streamAsync()
```

- `stream()` / `streamAsync()` automatically set `Accept: text/event-stream` unless the
  caller already set an `Accept` header.
- The caller is responsible for parsing the SSE wire format and for closing the
  returned stream.
- The same client-managed-header restrictions as every other verb spec apply:
  `Accept`, `Accept-Encoding`, `Content-Type`, `Content-Length`, `Content-Encoding`,
  `Transfer-Encoding` throw `IllegalArgumentException` if set manually.
- Resuming a stream after a drop is just another request — set `Headers.LAST_EVENT_ID`:
  ```java
  client.sse()
          .path("/notifications/stream")
          .header(Headers.LAST_EVENT_ID, lastReceivedId)
          .stream();
  ```
- `idleTimeout` (see `ClientConfiguration#idleTimeout()` in `docs/ai/client.md`) is the
  sole timeout concept applied to this stream — there is no separate first-byte-only
  timeout. It bounds both the time-to-first-byte wait (via the JDK's own request
  `timeout()`) and any subsequent post-first-byte stall (via `client`'s shared
  idle-stream watchdog) with one value, so a long-held, actively-flowing SSE connection
  is never prematurely closed, exactly like `DownloadSpec.stream()`.
- `idleTimeout(Duration)` overrides, for this call only, the connection-wide
  `ClientConfiguration#idleTimeout()` default (itself defaulting to `readTimeout()`'s
  configured value when never set). Use it when a particular SSE endpoint may
  legitimately take longer than the client's default to write anything at all, or sends
  events only sporadically enough that the gap between them could otherwise exceed the
  default — e.g. a third-party service not built on this library's `server-sse` module,
  or one of our own services whose resource method has no heartbeat configured —
  without loosening the default for every other call made through the same `Client`.
  Must be positive; throws `NullValueException`/`DurationOutsideRangeException`
  otherwise.

---

## `SseListener` (module: `client-sse`)

A live, typed-callback connection to an SSE stream.

```java
static SseListenerBuilder builder()

void    connectAsync()   // non-blocking; starts the reader task, dispatch pipelines,
                          // and reconnect loop; returns immediately
boolean isOpen()          // true from connectAsync() until close(); unaffected by
                          // reconnect attempts, no matter how many consecutive failures
void    close()           // the ONLY way a connection ever stops; blocks until
                          // in-flight dispatch work completes; idempotent

SsePipelineSnapshot pipelineStats()   // on-demand occupancy snapshot; throws
                                      // IllegalStateException before connectAsync()
```

- Once closed, an `SseListener` cannot be reopened — build a fresh instance via
  `SseListener.builder()`.
- Reconnects **unconditionally and indefinitely** on any connect/reconnect failure —
  there is no configurable retry limit and no way to disable reconnection. See
  [Reconnection and `Last-Event-ID` replay](#reconnection-and-last-event-id-replay).
- `pipelineStats()` is covered in
  [`pipelineStats()` — `SsePipelineSnapshot` / `SsePipelineStats`](#pipelinestats--ssepipelinesnapshot--ssepipelinestats-module-client-sse)
  below.

---

## `SseListenerBuilder` (module: `client-sse`)

Obtained via `SseListener.builder()`. `.client(Client)` is required (may be called at
any point in the fluent chain — navigation calls made before it are validated the
moment it is called). `.build()` throws `IllegalStateException` if no `onEvent`/
`onUnhandledEvent` handler of any kind was ever registered.

### Navigation

Re-declared rather than delegating to a single `SseSpec` instance — the builder
captures navigation as an immutable template, replayed against a fresh `client.sse()`
call on every connection attempt (including reconnects, where `Last-Event-ID` must
reflect the most recently processed event).

```java
SseListenerBuilder client(Client client)                                         // required
SseListenerBuilder path(String path)
SseListenerBuilder path(String path, String parameterId, String parameterValue)
SseListenerBuilder path(String path, PathParameter... parameters)
SseListenerBuilder parameter(String name, String value)
SseListenerBuilder parameter(String name, String... values)
SseListenerBuilder header(String name, String value)
SseListenerBuilder header(String name, String... values)
SseListenerBuilder cookie(HttpCookie cookie)
SseListenerBuilder security(SecurityProvider provider)                           // re-invoked on every reconnect
SseListenerBuilder tag(String key, String value)                                 // thin passthrough to SseSpec#tag
SseListenerBuilder idleTimeout(Duration timeout)                                 // enabled by default; see below
SseListenerBuilder lastEventId(String id)                                        // initial value only; see below
```

Use `lastEventId(String)` — not `header(Headers.LAST_EVENT_ID, ...)` — to resume a
stream after a process restart, when no in-memory record of the last received id is
available. Once connected, the connection tracks the most recently processed event's
`id` itself and applies it automatically to every subsequent reconnect attempt.

`tag(String key, String value)` is a thin passthrough to `SseSpec#tag(String, String)`
— applied, via the same replayed navigation template as `path`/`header`/etc., on the
initial connection and every reconnect attempt. Since there is exactly one
`OutboundRequest` per connection attempt, this is sufficient to carry the label through
to `RequestCompletedEvent#tags()` / `RequestFailedEvent#tags()`; no further plumbing is
needed in `client-sse` itself.

`idleTimeout(Duration)` is a thin passthrough to `SseSpec#idleTimeout(Duration)` — its
effective value is applied, via the same replayed navigation template as
`path`/`header`/etc., on the initial connection and every reconnect attempt. It is the
sole timeout concept for the connection, bounding both phases with one value (see
`docs/ai/client.md`'s "Timeouts" section for the full two-phase mechanism):

1. Time-to-first-byte, via the JDK's own request `timeout()`.
2. Any post-first-byte stall — **no bytes at all**, not even a single `: comment`
   heartbeat line — via `client`'s shared idle-stream watchdog.

This covers a failure mode no `IOException` can ever surface on its own: a dropped
NAT/conntrack entry, a torn-down container network namespace, a sleep/resume cycle, or
a middlebox silently discarding packets with no `RST` ever sent leaves the reader
thread's blocking socket read waiting forever for bytes that are never coming — a
connection that looks, from this library's own perspective, identical to a perfectly
healthy idle one.

Once the bound is exceeded, the connection is forcibly closed — unblocking the reader
thread's pending read, handled exactly like any other setback (the reconnect loop's
backoff counter advances, a fresh attempt follows), with
`SseListenerObserver#onReconnect` firing `cause == SseReconnectCause.STALE_CONNECTION`
— never paired with `onError`, since this is a deliberate disconnect, not a transport
failure.

**Enabled by default** — unlike every other option on this builder, there is
deliberately no "do nothing and get safe behavior" default here: a client that silently
stops receiving bytes and never recovers is, for most real applications, a total
application outage indistinguishable from a crash. When never called, defaults to
**3× the `Client`'s configured `readTimeout()`** — scaled up by the same safety margin
this method's own javadoc recommends ("set this comfortably longer than the server's own
heartbeat interval — e.g. at least 3×"), so a caller who does nothing still gets a
working, reasonably conservative guard rather than none at all. A server with a
heartbeat interval longer than roughly a third of `readTimeout()` (or no heartbeat at
all, with legitimately long gaps between events) should set an explicit value rather
than relying on the default.

Pass a different positive value to override the default entirely. There is no way to
opt a connection back out of its own listener-specific override once this method has
been called with a positive value — `client`'s own shared watchdog always protects
every stream it produces, at some `idleTimeout` value, by design, so there is no
"disabled" state to opt back into. Simply never call this method at all to defer
entirely to the `Client`'s own configured
`ClientConfigurationBuilder#idleTimeout(Duration)` (its own explicit value, or that
value's own default), exactly like every other option on this builder.

### Dispatch registration

| Method                                                   | Notes                                                                                                                                                                |
|----------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `onEvent(String event, SseHandler<T> handler)`           | Registers a single-event handler for `event`.                                                                                                                        |
| `onEvent(String event, SseBatchHandler<T> handler)`      | Registers a batch handler for `event`. Overload disambiguated by `handler`'s type.                                                                                   |
| `onUnhandledEvent(Consumer<SseMessage<String>> handler)` | Catch-all shorthand for `onUnhandledEvent(SseHandler.of(handler))` — a real dispatch pipeline with default tuning, not a degraded path.                              |
| `onUnhandledEvent(SseHandler<String> handler)`           | Catch-all with custom tuning. Handles unhandled events as `String` bodies.                                                                                           |
| `onUnhandledEvent(SseBatchHandler<String> handler)`      | Catch-all, batched. Handles unhandled events as `String` bodies. Only one of the three `onUnhandledEvent` overloads is active at a time — the most recent call wins. |

`event` is matched against an event's **explicit** `event` field only — an event with
no `event` field at all is never matched here, even against a handler registered for
the literal string `"message"`; it is always routed to `onUnhandledEvent` instead. See
[`SseMessage.event()`](#ssemessaget-module-client-sse).

`onEvent` registrations throw `DuplicateElementsException` if `event` is already
registered — via either overload.

### Backpressure

```java
SseListenerBuilder onBufferFull(BufferFullPolicy policy)   // default: BLOCK
```

See [`BufferFullPolicy`](#bufferfullpolicy-module-client-sse). Per-drop notification is
registered via [`observer(SseListenerObserver)`](#sselistenerobserver-module-client-sse)
below — there is no standalone `onDropped` builder method.

### Observability

```java
SseListenerBuilder observer(SseListenerObserver observer)
```

A single registration point covering every observability concern this module reports —
failures, drops, reconnects, and per-event telemetry. See
[`SseListenerObserver`](#sselistenerobserver-module-client-sse) below for the full set
of methods. Optional; if never called, failures/drops are still logged internally, but
no programmatic callback fires.

### Executor and reader task

```java
SseListenerBuilder executor(ExecutorService executor)   // default: a dedicated
                                                          // NamedExecutorService,
                                                          // shut down on close()
```

This one `ExecutorService` backs **both** the single dedicated reader task (which reads
the stream and manages reconnect) and every registered handler's own dispatch pipeline
— each event type gets its own independent pipeline; this executor is simply the
thread pool they all draw worker threads from, and does not itself control ordering,
capacity, or concurrency (those are configured per handler — see
[`SseHandler`](#ssehandler-and-ssebatchhandler-module-client-sse)).

The reader task is submitted via `ExecutorService.submit(Runnable)`, not created as a
dedicated `Thread` — `close()` cancels it individually and precisely via the returned
`Future`, independent of whatever else (dispatch pipelines mid-graceful-drain, or
another `SseListener` sharing the same executor) is also running on it.
`client-sse` **never** calls `shutdown()`/`shutdownNow()` on a caller-supplied executor
— only `submit()`/`execute()`.

**Virtual threads (Java 21+):** supply `Executors.newVirtualThreadPerTaskExecutor()`
directly — no other change required, for both the reader task and every dispatch
pipeline:

```java
SseListener.builder().client(client)
        .executor(Executors.newVirtualThreadPerTaskExecutor())
        // ...
        .build();
```

### Reconnection and shutdown

```java
SseListenerBuilder reconnectDelay(RetryDelay strategy)   // default: server retry field when
                                                          // present, else exponential(3s)
SseListenerBuilder closeTimeout(Duration timeout)        // default: 30 seconds
```

See [Reconnection and `Last-Event-ID` replay](#reconnection-and-last-event-id-replay)
and [`closeTimeout`](#closetimeout).

### Terminal

```java
SseListener build()   // validates + assembles; no I/O, no threads started
```

---

## `SseHandler` and `SseBatchHandler` (module: `client-sse`)

Self-fluent, per-handler dispatch configuration objects — one per registered
`onEvent`/`onUnhandledEvent` handler, obtained via a static `of(...)` factory (no
separate builder type; the callback is required up front, mirroring
`software.frisby.core.concurrency.fluent`'s `Buffer.of(X.class).capacity(...)` idiom).
**Not intended to be reused** across multiple registrations — create a fresh instance
per `onEvent` call.

### `SseHandler` — single-event delivery

```java
static <T> SseHandler<T> of(Class<T> type, Consumer<SseMessage<T>> handler)
static <T> SseHandler<T> of(GenericType<T> type, Consumer<SseMessage<T>> handler)
static SseHandler<String> of(Consumer<SseMessage<String>> handler)   // String-body — no deserialization

SseHandler capacity(int capacity)       // default 1024
SseHandler concurrency(int concurrency) // default 1
```

### `SseBatchHandler` — burst-grouped delivery

```java
static <T> SseBatchHandler<T> of(Class<T> type, Consumer<List<SseMessage<T>>> handler)
static <T> SseBatchHandler<T> of(GenericType<T> type, Consumer<List<SseMessage<T>>> handler)
static SseBatchHandler<String> of(Consumer<List<SseMessage<String>>> handler)   // String-body

SseBatchHandler capacity(int capacity)              // default 1024
SseBatchHandler concurrency(int concurrency)        // default 1
SseBatchHandler batchSize(int batchSize)            // default 100 — a ceiling, not a
                                                    // target; low volume still delivers
                                                    // smaller batches, down to size 1
SseBatchHandler batchTimeout(Duration batchTimeout) // default 250ms
```

A batch is delivered as soon as either `batchSize` is reached or `batchTimeout`
elapses, whichever comes first. An individual item's deserialization failure is
omitted from the delivered batch — logged and routed to `onError` with that event's own
raw context — rather than discarding the whole batch.

### `capacity` / `concurrency` — apply per handler, independently

Each registered handler's `capacity`/`concurrency` govern **only its own** dedicated
dispatch pipeline — completely independent of every other event type's handler.
`concurrency == 1` (the default) is a plain, serial, in-order pipeline.
**`concurrency > 1` forfeits in-order delivery for that event type** — events (or
batches) are fanned out round-robin/least-busy across `concurrency` independent worker
arms, so a later item may be delivered before an earlier one, and the callback must be
thread-safe:

```java
SseListener.builder().client(client)
        .path("/notifications/stream")
        .onEvent("file-ready", SseHandler.of(FileReadyPayload.class, message -> processFile(message.body()))
                .capacity(4096)
                .concurrency(8))
        .onEvent("heartbeat", SseHandler.of(HeartbeatPayload.class, message -> recordHeartbeat(message.body())))
        .build();
```

`capacity × concurrency` is also the effective total capacity reported by
[`pipelineStats()`](#pipelinestats--ssepipelinesnapshot--ssepipelinestats-module-client-sse)
for this handler's pipeline.

---

## `SseMessage<T>` (module: `client-sse`)

The unified value delivered to **every** registered handler — typed or raw alike.

```java
Optional<String> id()          // sent back as Last-Event-ID on reconnect once processed
Optional<String> event()       // see below
T                body()        // deserialized payload (typed), or the raw data string (raw)
Instant          receivedAt()  // stamped at parse time by the reader thread, not at
                                // dispatch time — unaffected by buffering/batching delay
```

`event()` reflects **exactly** what was received on the wire — empty means the server
sent no `event:` line at all, a condition distinct from an explicit `event: message`
field. An event with no `event` field is never matched against a handler registered
via `onEvent(String, ...)` — including one registered for the literal string
`"message"` — and is always routed to `onUnhandledEvent` instead.

---

## `SseListenerObserver` (module: `client-sse`)

A single, optional registration point covering every observability concern
`client-sse` reports — failures, drops, reconnects, and per-event telemetry. Registered
via [`SseListenerBuilder#observer`](#observability). Every method is a `default` no-op
— implement only the ones you care about; they are not mutually exclusive with each
other (e.g. `onEventReceived` always fires before `onEventProcessed` for a dispatched
event, and `onReconnect` fires alongside `onError` for the same transport failure).

Every method is invoked from whichever internal thread produced the event. Typically
that is the reader thread for `onError`/`onReconnect`/`onDropped`/`onEventReceived`,
or a handler's own dispatch-pipeline worker thread for `onEventProcessed`. Exceptions
thrown by an observer are isolated: they are logged at `WARNING` and cannot take down
a reader or worker thread.

```java
default void onError(SseErrorEvent event)
default void onDropped(SseMessage<String> event)
default void onReconnect(SseReconnectEvent event)
default void onEventReceived(SseEventReceived event)
default void onEventProcessed(SseEventProcessed event)
```

| Method             | Fires                                                                                                                                                                                                                                                  |
|--------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `onError`          | Every failed connect/reconnect attempt, deserialization failure, or handler callback exception. See [Error handling](#error-handling--sselistenerobserveronerror).                                                                                     |
| `onDropped`        | Once per event discarded under `BufferFullPolicy.DROP`. Never fires for `BLOCK`/`DISCONNECT`. See [`BufferFullPolicy`](#bufferfullpolicy-module-client-sse).                                                                                           |
| `onReconnect`      | Immediately before every reconnect attempt that follows a setback (a genuine failure or a policy-driven `DISCONNECT`) — never for a clean end-of-stream reconnect. See [`SseReconnectEvent`](#ssereconnectevent--ssereconnectcause-module-client-sse). |
| `onEventReceived`  | The moment a raw event is accepted into a dispatch pipeline, before deserialization. See [`SseEventReceived`](#sseeventreceived--sseeventprocessed-module-client-sse).                                                                                 |
| `onEventProcessed` | The moment a handler's callback returns or throws for a given event. See [`SseEventProcessed`](#sseeventreceived--sseeventprocessed-module-client-sse).                                                                                                |

```java
SseListener.builder().client(client)
        // ...
        .observer(new SseListenerObserver() {
            @Override
            public void onEventProcessed(SseEventProcessed event) {
                latencyTimer.record(event.totalLatency());
            }

            @Override
            public void onReconnect(SseReconnectEvent event) {
                metrics.increment("sse.reconnect." + event.cause());
            }
        })
        .build();
```

---

## `SseErrorEvent` (module: `client-sse`)

The value delivered to `SseListenerObserver#onError`, pairing the failure with
whatever raw event context was available.

```java
public record SseErrorEvent(Optional<SseMessage<String>> message, Throwable cause)
```

| Scenario                                      | `message()`                                                              |
|-----------------------------------------------|--------------------------------------------------------------------------|
| Deserialization failure for a specific event  | Present — the untouched wire-format `data` string, never a typed payload |
| A registered handler's own callback throws    | Present — same raw string                                                |
| Connect/reconnect failure                     | Empty — not attributable to any single event                             |
| A batch handler's whole-batch callback throws | Empty — not attributable to any single item in the batch                 |

---

## `SseReconnectEvent` / `SseReconnectCause` (module: `client-sse`)

The value delivered to `SseListenerObserver#onReconnect` every time a connection is
about to reconnect following a setback. Fired once per reconnect attempt that follows a
setback, immediately before the computed `delay()` is waited out — never fired for a
clean end-of-stream reconnect, since that does not advance the backoff strategy's
attempt count.

```java
public record SseReconnectEvent(SseReconnectCause cause, Optional<String> eventType, int attempt, Duration delay)

public enum SseReconnectCause { FAILURE, BUFFER_FULL, STALE_CONNECTION }
```

| Field       | Meaning                                                                                                                                                                                                                                                                                                                                                                                                   |
|-------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `cause`     | `FAILURE` — a genuine transport failure or the initial connect attempt failing; always paired with the same failure also reported via `onError`. `BUFFER_FULL` — a policy-driven `BufferFullPolicy.DISCONNECT`; never paired with `onError`. `STALE_CONNECTION` — a watchdog-forced disconnect under `idleTimeout` (no bytes received at all within the configured timeout); never paired with `onError`. |
| `eventType` | The handler event type whose dispatch buffer triggered the reconnect — present only when `cause == BUFFER_FULL` **and** the buffer belonged to a named handler; empty for `FAILURE`/`STALE_CONNECTION`, and empty when the buffer belonged to the catch-all unhandled-event pipeline.                                                                                                                     |
| `attempt`   | The 1-based consecutive-setback count — the same counter driving the configured `reconnectDelay` strategy's escalation.                                                                                                                                                                                                                                                                                   |
| `delay`     | The computed delay before this reconnect attempt.                                                                                                                                                                                                                                                                                                                                                         |

---

## `SseEventReceived` / `SseEventProcessed` (module: `client-sse`)

Real-time, per-event telemetry delivered to `SseListenerObserver#onEventReceived` /
`#onEventProcessed` — as distinct from `pipelineStats()`'s on-demand occupancy
snapshot. `onEventReceived` always fires before `onEventProcessed` for an event that is
actually dispatched.

```java
public record SseEventReceived(Optional<String> event,
                               Optional<String> registeredAs,
                               Optional<String> id,
                               Instant receivedAt)

public record SseEventProcessed(Optional<String> event,
                                Optional<String> registeredAs,
                                Optional<String> id,
                                Instant receivedAt,
                                Duration totalLatency,
                                Duration processingDuration,
                                boolean succeeded)
```

- **`onEventReceived`** fires the moment a raw event is accepted into a dispatch
  pipeline, before deserialization — mirrors `SseMessage` minus `body()`. Fired only
  when the event is actually accepted; an event rejected under `DROP` or one that
  triggers `DISCONNECT` never reaches this callback (already reported via `onDropped`/
  `onReconnect` respectively).
- **`registeredAs()`** distinguishes a named handler's pipeline from the catch-all
  unhandled-event pipeline — present when a named `onEvent` handler matched; empty when
  routed to the catch-all pipeline, regardless of whether `event()` itself was present:

  | Case                  | `event()`          | `registeredAs()`   |
  |-----------------------|--------------------|--------------------|
  | Handled               | `Some("foo")`      | `Some("foo")`      |
  | Unhandled but named   | `Some("foo")`      | `Optional.empty()` |
  | Unhandled and unnamed | `Optional.empty()` | `Optional.empty()` |

- **`onEventProcessed`** fires the moment a handler's callback returns or throws.
  `succeeded()` is `false` whenever the callback threw, rather than suppressing the
  event entirely, so telemetry built purely on this callback never has a blind spot for
  failed invocations. A failed callback is still fully reported via `onError` as well.
  - `totalLatency()` — elapsed time from `receivedAt()` to the callback returning or
    throwing; includes queueing, deserialization, and the callback's own execution time.
  - `processingDuration()` — the callback's own wall-clock execution time only.
  - For a batch handler, one `SseEventProcessed` fires per item in the delivered batch
    — each with its own accurate `totalLatency()`, but all sharing the same
    `processingDuration()` and `succeeded()`, since the callback ran once for the whole
    batch.

---

## `pipelineStats()` — `SsePipelineSnapshot` / `SsePipelineStats` (module: `client-sse`)

`SseListener#pipelineStats()` returns a point-in-time occupancy snapshot of every
dispatch pipeline — one entry per named `onEvent` handler, plus one for the catch-all
unhandled-event pipeline. Policy-agnostic — useful under `BLOCK`, `DROP`, or
`DISCONNECT` alike. Intended for polling on a caller-chosen cadence (e.g. to feed a
"pipeline X has been over 80% full for 30s" alert); for real-time, per-event telemetry
instead of a snapshot, see
[`SseEventReceived` / `SseEventProcessed`](#sseeventreceived--sseeventprocessed-module-client-sse)
above. Throws `IllegalStateException` if called before `connectAsync()`.

```java
public record SsePipelineSnapshot(Map<String, SsePipelineStats> handlers, SsePipelineStats unhandled)

public record SsePipelineStats(int capacity, int concurrency, int inFlight)
```

- **`handlers`** — keyed by the same event type string passed to `onEvent(String, ...)`.
- **`unhandled`** — always present, even when no `onUnhandledEvent` handler was
  explicitly registered (a no-op fallback pipeline is always built). A dedicated field
  rather than a sentinel map entry — there is no `String` event-type key of its own.
- **`capacity`** — the total capacity across every concurrent worker arm
  (`handler.capacity() × handler.concurrency()`), not the per-arm `capacity()` value
  configured on `SseHandler`/`SseBatchHandler`.
- **`concurrency`** — included so a caller can see how `capacity` was derived.
- **`inFlight`** — items currently queued or being processed anywhere in the pipeline,
  summed across every worker arm. Can never exceed `capacity`.

```java
SsePipelineSnapshot snapshot = listener.pipelineStats();
SsePipelineStats fileReadyStats = snapshot.handlers().get("file-ready");

if (fileReadyStats.inFlight() >= fileReadyStats.capacity()) {
    log.warn("file-ready pipeline is at capacity");
}
```

---

## `BufferFullPolicy` (module: `client-sse`)

Determines how a handler's dispatch buffer behaves when it fills faster than the
handler can drain it. Set via `SseListenerBuilder.onBufferFull(BufferFullPolicy)`,
default `BLOCK`.

| Value        | Behavior                                                                                                                                                                                                                                                            |
|--------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `BLOCK`      | The reader task stalls when the buffer is full. Backpressure may propagate to the server via TCP flow control once OS socket buffers also fill. Safe from memory explosion.                                                                                         |
| `DROP`       | Overflow events are silently discarded. The reader task stays healthy; the server is unaffected. Suitable for dashboards/metrics where occasional loss is acceptable.                                                                                               |
| `DISCONNECT` | The stream is closed and reconnected when the buffer fills. The last successfully processed event's `id` is sent as `Last-Event-ID` on reconnect, so the server can replay what was missed — clean "I'm not ready" backpressure paired with at-least-once delivery. |

### `DROP` observability

- Built-in logging is **edge-triggered**, not per-event — one `WARNING` when a run of
  drops begins, another when the buffer recovers (or the connection ends while a drop
  episode is still in progress), summarizing the count and duration. This avoids log
  floods under the sustained-high-volume conditions `DROP` is meant for.
- `SseListenerObserver#onDropped` fires once per dropped event, unsummarized, for
  callers who want per-item granularity (a metrics counter, custom sampling, etc.) —
  regardless of the built-in logging above.
- `onDropped` is only ever invoked under `DROP`; never under `BLOCK` or `DISCONNECT`
  (`DISCONNECT` never actually discards an event — it reconnects and relies on
  `Last-Event-ID` replay instead, reported via `onReconnect`).

### ⚠️ Pitfall: `DISCONNECT` can turn into a reconnect storm

`DISCONNECT` looks like clean backpressure in isolation — buffer fills, connection
resets, server replays from `Last-Event-ID`. But if the *handler itself* is
persistently slower than the incoming event rate, it never actually drains under this
policy: the buffer fills again almost immediately after each reconnect, so the
connection disconnects and reconnects again, indefinitely — an unbounded reconnect
loop hammering the server, not genuine relief. Two settings determine how bad it gets:

- **`SseHandler.capacity(int)` / `SseBatchHandler.capacity(int)`** — too small a
  capacity for the handler's real throughput turns brief, ordinary bursts into
  constant disconnects. Size it to the handler's actual sustained throughput, not just
  enough to survive a momentary spike.
- **`reconnectDelay(RetryDelay)`** — a non-escalating strategy such as
  `RetryDelay.fixed(...)` never gives a persistently overwhelmed handler any breathing
  room; every disconnect immediately triggers the next reconnect at the same fixed
  interval, forever. Prefer an escalating strategy — the builder's default,
  `exponential(3s)`, already escalates — so a genuine storm backs off over time
  instead of retrying at a constant rate.

If a handler is fundamentally too slow for the stream's volume, no `reconnectDelay`
tuning fixes that on its own — consider `BLOCK` (bounded, no data loss, but may
propagate backpressure to the server) or `DROP` (bounded, lossy, keeps the connection
healthy) instead, or increase `concurrency` on the handler to actually raise its
drain rate. `SseListenerObserver#onReconnect` (with `cause == BUFFER_FULL`) is the
programmatic way to detect this pattern starting to occur — see
[`SseReconnectEvent`](#ssereconnectevent--ssereconnectcause-module-client-sse) above.

---

## Reconnection and `Last-Event-ID` replay

```
Connection drops (clean EOF, an I/O failure, or a policy-driven DISCONNECT)
    ↓
Not a clean close/deliberate DISCONNECT? → log at Error, invoke onError
    ↓
Setback (failure or DISCONNECT)? → invoke onReconnect with the computed delay
    ↓
Wait: the server's most recently received retry field (one attempt only), else
      the configured reconnectDelay(RetryDelay) strategy
    ↓
Reconnect: re-invoke client.sse()...stream() (replaying the stored navigation
           template) with header(Headers.LAST_EVENT_ID, lastReceivedId)
    ↓
Server replays missed events (if it supports it) — normal event flow resumes
```

- Reconnection is **unconditional and indefinite** — no retry limit, no way to disable
  it. `onError` is the caller's **only** mechanism for ever stopping a connection: track
  state (e.g. a failure count, or a specific unrecoverable status) inside the observer
  and call `SseListener.close()` once a condition is met. Omitting an `observer`
  entirely for a connection prone to permanent failure results in silent, indefinite
  reconnects (still logged internally, but with no programmatic hook).
- Because every reconnect is an ordinary request through the standard `client` request
  path, a `SecurityProvider` with a dynamic token supplier (e.g. OAuth2
  client-credentials) is re-consulted on every attempt — token refresh on reconnect
  requires no special handling.
- A clean end-of-stream (the server finished writing normally) reconnects **silently**
  — no `Error` log, no `onError`/`onReconnect` call. Only an actual `IOException`/
  unexpected failure, or an unrecoverable HTTP status (404, 401/403, unresolvable
  host), or a policy-driven `DISCONNECT`, triggers `onReconnect`; only the former
  triggers logging and `onError` as well.

---

## Error handling — `SseListenerObserver#onError`

```java
default void onError(SseErrorEvent event)
```

- Fires for every failed connect/reconnect attempt (including permanently unrecoverable
  ones) and every deserialization failure or handler callback exception. Always logged
  at `Error` level regardless of whether an observer is registered.
- Does **not** stop the pipeline or close the connection by itself — see
  [Reconnection](#reconnection-and-last-event-id-replay) above.
- An exception thrown by the observer's `onError` method itself is caught and logged at
  `WARNING` — it never kills the reader task or a dispatch pipeline's worker thread.

---

## `closeTimeout`

```java
SseListenerBuilder closeTimeout(Duration timeout)   // default 30 seconds
```

Bounds how long `close()` waits for every handler's dispatch pipeline to finish
draining before giving up and returning anyway. Exists specifically to guard against a
scenario a pipeline's own completion signal cannot distinguish on its own: if a caller
supplies their own `ExecutorService` via `.executor(...)` and shuts it down
independently — without ever calling `close()` first — no worker thread remains to ever
resolve that pipeline's completion, and an unbounded wait would hang `close()` forever.
A timeout in that situation logs a `WARNING` rather than throwing, since `close()`
declares no checked exception.

---

## Complete example — production-grade `SseListener`

```java
AtomicReference<SseListener> listenerRef = new AtomicReference<>();

SseListener listener = SseListener.builder().client(client)
        .path("/notifications/stream")
        .parameter("clientId", myClientId)
        .lastEventId(lastKnownEventId)               // resume after a process restart
        .executor(Executors.newVirtualThreadPerTaskExecutor())
        .onBufferFull(BufferFullPolicy.DISCONNECT)
        .reconnectDelay(RetryDelay.exponential(Duration.ofSeconds(1), Duration.ofSeconds(60)))
        .closeTimeout(Duration.ofSeconds(10))
        .onEvent("file-ready", SseHandler.of(FileReadyPayload.class, message -> processFile(message.body()))
                .capacity(4096)
                .concurrency(8))
        .onEvent("price-update", SseBatchHandler.of(PriceUpdate.class, updates -> processBatch(updates))
                .batchSize(50)
                .batchTimeout(Duration.ofMillis(100)))
        .onUnhandledEvent(message -> log.warn("Unknown event type: {}", message.event()))
        .observer(new SseListenerObserver() {
            @Override
            public void onError(SseErrorEvent error) {
                metrics.increment("sse.errors");

                // listener itself isn't assigned yet at builder-construction time —
                // read it back through a reference set immediately after build()
                // completes below.
                if (isUnrecoverable(error.cause())) {
                    SseListener current = listenerRef.get();

                    if (null != current) {
                        current.close();
                    }
                }
            }

            @Override
            public void onDropped(SseMessage<String> event) {
                metrics.increment("sse.dropped");
            }

            @Override
            public void onReconnect(SseReconnectEvent event) {
                metrics.increment("sse.reconnect." + event.cause());
            }

            @Override
            public void onEventProcessed(SseEventProcessed event) {
                metrics.recordLatency("sse.event.latency", event.totalLatency());
            }
        })
        .build();

listenerRef.set(listener);
listener.connectAsync();

// ... application shutdown ...
listener.close();
```
