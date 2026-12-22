package software.frisby.web.client.sse;

import software.frisby.web.client.Client;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.RetryDelay;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * A fluent builder for configuring and opening a typed-callback {@link SseListener}.
 * <p>
 * Obtained from {@link SseListener#builder()}. Navigation methods (path,
 * parameter, header, cookie, security) are re-declared here rather than delegating to
 * a single {@code SseSpec} instance. This is because the builder captures navigation as
 * an immutable template that is replayed against a fresh {@code client.sse()} call on
 * every connection attempt — including reconnects, where the {@code Last-Event-ID}
 * header must reflect the most recently processed event.
 * <p>
 * {@link #client(Client)} is required — {@link #build()} throws if it was never called.
 * It may be called at any point in the fluent chain, not necessarily first.
 * <p>
 * A connection reconnects unconditionally and indefinitely on any connect or
 * reconnect failure — there is no configurable retry limit and no way to disable
 * reconnection. The only way a connection ever stops is an explicit
 * {@link SseListener#close()} call, whether invoked directly by application code or
 * from within a registered {@link SseListenerObserver#onError} once the caller decides a
 * failure is unrecoverable. See {@link #observer} for details.
 * <p>
 * {@link #build()} is the terminal method — it assembles an {@link SseListener} but
 * opens no connection itself. Call {@link SseListener#connectAsync()} to open one.
 *
 * @see SseListener
 * @see SseMessage
 */
public interface SseListenerBuilder {
    /**
     * Sets the client used to issue the initial connection request and every reconnect
     * attempt.
     * <p>
     * Required — {@link #build()} throws if this method is never called.
     *
     * @param client The client to use.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code client} is null.
     */
    SseListenerBuilder client(Client client);

    /**
     * Sets the URI path for this connection's requests.
     * <p>
     * The path is resolved against the base URI configured on the client. Leading and
     * trailing slashes are normalized automatically.
     *
     * @param path The URI path relative to the client's base URI.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code path} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code path} is blank.
     */
    SseListenerBuilder path(String path);

    /**
     * Sets the URI path for this connection's requests, substituting a single named
     * placeholder.
     * <p>
     * The placeholder must appear in the path surrounded by braces (e.g. {@code {id}}).
     *
     * @param path           The URI path template containing the placeholder.
     * @param parameterId    The name of the placeholder to replace, without braces.
     * @param parameterValue The value to substitute for the placeholder.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code path}, {@code parameterId}, or
     *                                                             {@code parameterValue} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code path}, {@code parameterId}, or
     *                                                             {@code parameterValue} is blank.
     */
    SseListenerBuilder path(String path, String parameterId, String parameterValue);

    /**
     * Sets the URI path for this connection's requests, substituting one or more named
     * placeholders.
     *
     * @param path       The URI path template containing the placeholders.
     * @param parameters The parameters whose names and values will be substituted.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code path} or {@code parameters} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code path} is blank.
     */
    SseListenerBuilder path(String path, PathParameter... parameters);

    /**
     * Adds a query parameter to the connection's request URI.
     *
     * @param name  The query parameter name.
     * @param value The query parameter value.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code name} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code name} or {@code value} is blank.
     */
    SseListenerBuilder parameter(String name, String value);

    /**
     * Adds a multivalued query parameter to the connection's request URI. One
     * {@code name=value} pair is appended for each provided value.
     *
     * @param name   The query parameter name.
     * @param values The query parameter values; one entry is added per value.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException       if {@code name} is null or {@code values} is null.
     * @throws software.frisby.core.validation.MissingElementsException if {@code values} is empty.
     * @throws software.frisby.core.validation.BlankValueException      if {@code name} is blank.
     */
    SseListenerBuilder parameter(String name, String... values);

    /**
     * Adds a request header, applied to every connection and reconnection attempt.
     * <p>
     * Use {@link #lastEventId(String)} rather than this method to set an initial
     * {@code Last-Event-ID} — the connection layer manages that header on reconnects
     * once a connection is established.
     *
     * @param name  The header name.
     * @param value The header value.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code name} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code name} or {@code value} is blank.
     * @throws IllegalArgumentException                            if {@code name} is a client-managed header.
     */
    SseListenerBuilder header(String name, String value);

    /**
     * Adds a multivalued request header, applied to every connection and reconnection
     * attempt. One header entry is added per value.
     *
     * @param name   The header name.
     * @param values The header values; one entry is added per value.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException       if {@code name} is null or {@code values} is null.
     * @throws software.frisby.core.validation.MissingElementsException if {@code values} is empty.
     * @throws software.frisby.core.validation.BlankValueException      if {@code name} is blank.
     * @throws IllegalArgumentException                                 if {@code name} is a client-managed header.
     */
    SseListenerBuilder header(String name, String... values);

    /**
     * Adds a cookie to the connection's requests.
     *
     * @param cookie The cookie to include.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code cookie} is null.
     */
    SseListenerBuilder cookie(HttpCookie cookie);

    /**
     * Sets the security provider that will add authentication credentials to the
     * connection's requests, including every reconnect attempt.
     * <p>
     * Providers that refresh credentials (e.g. OAuth2 client-credentials) are
     * re-invoked on every reconnect, exactly as they would be for any other request
     * made through this provider.
     *
     * @param provider The security provider to apply.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code provider} is null.
     */
    SseListenerBuilder security(SecurityProvider provider);

    /**
     * Attaches a caller-supplied metric tag to this connection's requests, including
     * every reconnect attempt — a thin passthrough to
     * {@link software.frisby.web.client.SseSpec#tag(String, String)}, applied via the
     * same replayed navigation template as {@link #path}/{@link #header}/etc.
     * <p>
     * Surfaced via {@link software.frisby.web.client.event.RequestCompletedEvent#tags()} /
     * {@link software.frisby.web.client.event.RequestFailedEvent#tags()} on the terminal
     * event fired for each connection attempt. Intended for low-cardinality operation
     * labels (e.g. {@code tag("operation", "StreamOrders")}) that are far cheaper to key
     * metrics on than the full request URI. Calling this multiple times accumulates tags;
     * calling it again with a key already set overwrites the previous value for that key.
     *
     * @param key   The tag key; must not be blank.
     * @param value The tag value; must not be blank.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code key} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code key} or {@code value} is blank.
     */
    SseListenerBuilder tag(String key, String value);

    /**
     * Sets the maximum time this connection will tolerate receiving <strong>no bytes at
     * all</strong>. Not just no complete, dispatchable event, but not even a single
     * {@code : comment} heartbeat line — before treating the connection as silently dead
     * and forcibly reconnecting, even though the underlying transport never itself
     * reported an {@link java.io.IOException} or end-of-stream.
     * <p>
     * A thin passthrough to {@link software.frisby.web.client.SseSpec#idleTimeout(Duration)}
     * — this method's effective value is simply applied, via the same replayed navigation
     * template as {@link #path}/{@link #header}/etc., on the initial connection and every
     * reconnect attempt. The bound is enforced entirely by {@code client}'s own shared
     * idle-stream watchdog (bounding any post-first-byte stall) together with the JDK's
     * own request timeout (bounding time-to-first-byte) — both fed by this one value, the
     * same two-phase mechanism documented on {@code SseSpec#idleTimeout}. This exists for
     * a failure mode no {@link java.io.IOException} can ever surface on its own: a
     * dropped NAT/conntrack entry, a torn-down container network namespace, a
     * sleep/resume cycle, or a middlebox silently discarding packets with no RST ever
     * sent leaves the reader thread's blocking socket read waiting forever for bytes that
     * are never coming, with nothing to catch and nothing to trigger the reconnect loop.
     * A connection in that state looks, from this library's own perspective, identical to
     * a perfectly healthy idle one.
     * <p>
     * Once the bound is exceeded, the connection is forcibly closed — unblocking the
     * reader thread's pending read, which is handled exactly like any other setback: the
     * reconnect loop's backoff counter advances, {@link SseListenerObserver#onReconnect}
     * fires with {@link SseReconnectCause#STALE_CONNECTION}, and a fresh connection
     * attempt follows after the configured {@link #reconnectDelay}. Unlike a genuine
     * transport failure, this is never paired with {@link SseListenerObserver#onError} —
     * see {@link SseReconnectCause#STALE_CONNECTION} for why.
     * <p>
     * <strong>Set this comfortably longer than the server's own heartbeat interval</strong>
     * — e.g. at least 3x — so ordinary heartbeat jitter or a single missed tick never
     * triggers a false-positive disconnect of an otherwise healthy connection. A
     * connection to a server with no heartbeat configured at all should use a timeout
     * long enough to tolerate its real, legitimate gaps between events.
     * <p>
     * <strong>Enabled by default</strong> — unlike every other option on this builder,
     * there is deliberately no "safe to just not think about this" default of doing
     * nothing. A client that silently stops receiving bytes and never recovers is, for
     * most real applications, a total application outage indistinguishable from a crash.
     * This is a correctness guard, not an optional tuning knob, and every connection gets
     * one whether this method is ever called or not. When never called, defaults to
     * <strong>3x the {@code Client}'s configured
     * {@link software.frisby.web.client.ClientConfiguration#readTimeout() readTimeout()}</strong>
     * — scaled up by the same safety margin recommended above, so a caller who does
     * nothing still gets a working, reasonably conservative guard rather than silence. This
     * default is a heuristic, not a guarantee of correctness for every endpoint. A server
     * with a heartbeat interval longer than roughly a third of {@code readTimeout()} (or
     * one with no heartbeat at all and legitimately long gaps between events) should set an
     * explicit value here rather than relying on the default.
     * <p>
     * There is no way to opt a connection out of this override back to the
     * {@code Client}'s own configured
     * {@link software.frisby.web.client.ClientConfiguration#idleTimeout() idleTimeout} once
     * this method has been called with a positive value — simply never call this method
     * at all to get that behavior, exactly like every other option on this builder.
     *
     * @param timeout The maximum tolerated gap, with no bytes received at all, before a
     *                connection is treated as stale; must be positive.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException            if {@code timeout} is null.
     * @throws software.frisby.core.validation.DurationOutsideRangeException if {@code timeout} is not positive.
     */
    SseListenerBuilder idleTimeout(Duration timeout);

    /**
     * Sets the initial {@code Last-Event-ID} to send on the first connection attempt.
     * <p>
     * Used to resume a stream after a process restart, when no in-memory record of the
     * last received event id is available. Once connected, the connection tracks the
     * most recently processed event's {@code id} itself and applies it automatically to
     * subsequent reconnect attempts.
     *
     * @param id The last successfully processed event id from a previous connection.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code id} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code id} is blank.
     */
    SseListenerBuilder lastEventId(String id);

    /**
     * Sets the policy applied when a handler's dispatch buffer is full and the reader
     * thread has a new event ready to enqueue.
     * <p>
     * Optional; defaults to {@link BufferFullPolicy#BLOCK}.
     * <p>
     * <strong>Pitfall when choosing {@link BufferFullPolicy#DISCONNECT}:</strong> pairing
     * it with too small an {@link SseHandler#capacity(int)}/{@link SseBatchHandler#capacity(int)}
     * for a handler's real throughput, or with a non-escalating {@link #reconnectDelay},
     * can produce an unbounded reconnect loop rather than genuine backpressure relief —
     * see {@link BufferFullPolicy#DISCONNECT} for the full explanation.
     *
     * @param policy The backpressure policy to apply.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code policy} is null.
     */
    SseListenerBuilder onBufferFull(BufferFullPolicy policy);

    /**
     * Registers an observer for this connection's failures, backpressure, and
     * dispatch-rate telemetry.
     * <p>
     * A single registration point covering every observability concern this module
     * reports — see {@link SseListenerObserver} for the full set of methods (all
     * {@code default} no-ops; implement only the ones you care about) and the exact
     * conditions under which each fires.
     * <p>
     * Optional; if not set, this connection's failures are still logged at {@code Error}
     * (see {@link SseListenerObserver#onError}'s documentation) and drop-episode summaries
     * are still logged at {@code WARNING} (see {@link SseListenerObserver#onDropped}'s
     * documentation) — only the programmatic callbacks themselves are skipped.
     *
     * @param observer The observer to register.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code observer} is null.
     */
    SseListenerBuilder observer(SseListenerObserver observer);

    /**
     * Sets a custom {@link ExecutorService} backing the reader task and every registered
     * handler's dispatch pipeline.
     * <p>
     * Each registered event type gets its own dedicated dispatch pipeline — capacity,
     * ordering, and concurrency are configured per handler (see {@link SseHandler} /
     * {@link SseBatchHandler}), independent of every other event type's handler. This
     * executor is simply the thread pool those per-handler pipelines draw worker
     * threads from, and — unlike a plain {@link java.util.concurrent.Executor} — is also
     * where the single dedicated reader task itself runs, submitted via
     * {@link ExecutorService#submit(Runnable)} so {@link SseListener#close()} can cancel
     * it individually and precisely via the returned {@code Future}, independent of
     * whatever else (dispatch pipelines mid-graceful-drain, or another {@code SseListener}
     * sharing this same executor) is also running on it. This executor does not itself
     * control ordering, capacity, or concurrency.
     * <p>
     * {@code client-sse} never calls {@code shutdown()}/{@code shutdownNow()} on a
     * caller-supplied executor — only {@code submit()}/{@code execute()}. A caller on
     * Java 21+ wanting the reader task and every dispatch pipeline to run on virtual
     * threads can supply {@code Executors.newVirtualThreadPerTaskExecutor()} directly;
     * no other change is required.
     * <p>
     * Optional; defaults to a dedicated {@code NamedExecutorService} per connection,
     * shut down when the connection is {@link SseListener#close() closed}.
     *
     * @param executor The executor to use; must not be {@code null}.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code executor} is null.
     */
    SseListenerBuilder executor(ExecutorService executor);

    /**
     * Registers a handler for events whose {@code event} field matches {@code event}.
     * <p>
     * {@code handler}'s own {@link SseHandler#capacity(int) capacity} and
     * {@link SseHandler#concurrency(int) concurrency} apply only to this handler's own
     * dispatch pipeline — independent of every other registered handler's settings.
     * <strong>{@code concurrency > 1} forfeits in-order delivery for this event
     * type</strong> — events are fanned out round-robin/least-busy across
     * {@code concurrency} independent worker arms, so a later event may be delivered
     * before an earlier one, and {@code handler}'s callback must be thread-safe.
     *
     * @param <T>     The body type — a deserialized payload type for typed handlers, or
     *                {@link String} for raw handlers.
     * @param event   The event type to handle; matched against an event's explicit
     *                {@code event} field. Events with no {@code event} field at all are
     *                never matched here — they are always routed to
     *                {@link #onUnhandledEvent} instead.
     * @param handler The handler configuration — target type (if any) and callback,
     *                built via {@link SseHandler#of(Class, Consumer)},
     *                {@link SseHandler#of(software.frisby.web.serial.GenericType, Consumer)},
     *                or {@link SseHandler#of(Consumer)}.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException         if {@code event} or {@code handler} is null.
     * @throws software.frisby.core.validation.BlankValueException        if {@code event} is blank.
     * @throws software.frisby.core.validation.DuplicateElementsException if {@code event} is already registered.
     */
    <T> SseListenerBuilder onEvent(String event, SseHandler<T> handler);

    /**
     * Registers a batch handler for events whose {@code event} field matches
     * {@code event}. Events are grouped and delivered together once {@code handler}'s
     * own {@link SseBatchHandler#batchSize(int) batchSize} is reached or
     * {@link SseBatchHandler#batchTimeout(Duration) batchTimeout} elapses, whichever
     * comes first — a ceiling, not a target size to wait for; under low event volume,
     * batches will routinely be delivered well below {@code batchSize}, including a
     * "batch" of a single event.
     * <p>
     * An event within the batch whose data fails to deserialize into {@code handler}'s
     * type is omitted from the delivered batch individually — logged and routed to
     * {@link SseListenerObserver#onError} with that event's own raw context — rather than discarding the
     * batch entirely. This means a delivered batch can be smaller than the number of
     * events actually collected into it, independent of the {@code batchSize}/
     * {@code batchTimeout} ceiling above.
     * <p>
     * {@code handler}'s own {@link SseBatchHandler#capacity(int) capacity} and
     * {@link SseBatchHandler#concurrency(int) concurrency} apply only to this handler's
     * own dispatch pipeline — independent of every other registered handler's settings.
     * <strong>{@code concurrency > 1} forfeits in-order delivery for this event
     * type</strong> — batches are fanned out round-robin/least-busy across
     * {@code concurrency} independent worker arms, so a later batch may be delivered
     * before an earlier one, and {@code handler}'s callback must be thread-safe.
     * <p>
     * Overloads {@link #onEvent(String, SseHandler)} — disambiguated from the
     * single-event registration by {@code handler}'s type ({@link SseBatchHandler}
     * rather than {@link SseHandler}), mirroring {@link #onUnhandledEvent}'s existing
     * {@code Consumer}/{@code SseHandler} overload pair.
     *
     * @param <T>     The body type — a deserialized payload type for typed handlers, or
     *                {@link String} for raw handlers.
     * @param event   The event type to handle; matched against an event's explicit
     *                {@code event} field. Events with no {@code event} field at all are
     *                never matched here — they are always routed to
     *                {@link #onUnhandledEvent} instead.
     * @param handler The handler configuration — target type (if any), callback, batch
     *                size, and batch timeout — built via
     *                {@link SseBatchHandler#of(Class, Consumer)},
     *                {@link SseBatchHandler#of(software.frisby.web.serial.GenericType, Consumer)},
     *                or {@link SseBatchHandler#of(Consumer)}.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException         if {@code event} or {@code handler} is null.
     * @throws software.frisby.core.validation.BlankValueException        if {@code event} is blank.
     * @throws software.frisby.core.validation.DuplicateElementsException if {@code event} is already registered.
     */
    <T> SseListenerBuilder onEvent(String event, SseBatchHandler<T> handler);

    /**
     * Registers a catch-all handler invoked for any event whose {@code event} field
     * (or {@code "message"} default) has no handler registered via {@link #onEvent}.
     * <p>
     * Convenience shorthand for {@code onUnhandledEvent(SseHandler.of(handler))} — still
     * a real async dispatch pipeline, using {@link SseHandler}'s default capacity
     * ({@code 1024}) and concurrency ({@code 1}), not a degraded path.
     *
     * @param handler The callback invoked with the unhandled {@code String} message.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code handler} is null.
     */
    SseListenerBuilder onUnhandledEvent(Consumer<SseMessage<String>> handler);

    /**
     * Registers a catch-all handler, with its own capacity/concurrency tuning, invoked
     * for any event whose {@code event} field (or {@code "message"} default) has no
     * handler registered via {@link #onEvent}.
     *
     * @param handler The handler configuration for unhandled {@code String} messages.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code handler} is null.
     */
    SseListenerBuilder onUnhandledEvent(SseHandler<String> handler);

    /**
     * Registers a catch-all batch handler, with its own capacity/concurrency/batch
     * tuning, invoked for any event whose {@code event} field (or {@code "message"}
     * default) has no handler registered via {@link #onEvent}.
     * <p>
     * Mirrors {@link #onEvent(String, SseBatchHandler)}'s batching semantics exactly —
     * batches are delivered once {@code handler}'s own {@link SseBatchHandler#batchSize(int)
     * batchSize} is reached or {@link SseBatchHandler#batchTimeout(Duration) batchTimeout}
     * elapses, whichever comes first, and an individual item's deserialization failure is
     * omitted from the delivered batch rather than discarding the whole batch. Since this
     * is the catch-all path, {@code handler} carries {@code String} bodies.
     * <p>
     * Overloads {@link #onUnhandledEvent(SseHandler)} / {@link #onUnhandledEvent(Consumer)}
     * — only one catch-all registration is active at a time; the most recent call among
     * all three {@code onUnhandledEvent} overloads wins.
     *
     * @param handler The handler configuration for unhandled {@code String} messages.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code handler} is null.
     */
    SseListenerBuilder onUnhandledEvent(SseBatchHandler<String> handler);


    /**
     * Sets the strategy used to compute the delay before each reconnect attempt.
     * <p>
     * When the server supplies a {@code retry} field on a received event, that value
     * takes precedence over this strategy for the very next reconnect attempt only.
     * Subsequent, repeated failures fall back to {@code strategy} — reusing
     * {@link RetryDelay}, the same delay abstraction used by {@code Client}'s
     * {@code RetryPolicy}, gives callers the built-in {@link RetryDelay#fixed(Duration)},
     * {@link RetryDelay#linear(Duration)}, and {@link RetryDelay#exponential(Duration)}
     * strategies (or a custom lambda) for free.
     * <p>
     * Optional; defaults to the server's {@code retry} value when present, otherwise
     * {@link RetryDelay#exponential(Duration) RetryDelay.exponential(Duration.ofSeconds(3))}.
     * <p>
     * <strong>Avoid a non-escalating strategy (e.g. {@link RetryDelay#fixed(Duration)})
     * when {@link #onBufferFull} is set to {@link BufferFullPolicy#DISCONNECT}:</strong>
     * every buffer-full disconnect immediately triggers this strategy's next reconnect
     * attempt, so a handler that is persistently slower than the incoming event rate
     * never gets any breathing room to drain — it reconnects at a constant rate,
     * indefinitely, rather than backing off. An escalating strategy (the default above
     * already qualifies) gives a genuinely overwhelmed handler increasingly longer gaps
     * to catch up instead.
     *
     * @param strategy The reconnect delay strategy.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException if {@code strategy} is null.
     */
    SseListenerBuilder reconnectDelay(RetryDelay strategy);

    /**
     * Sets how long {@link SseListener#close()} waits for every handler's dispatch
     * pipeline to finish draining before giving up and returning anyway.
     * <p>
     * Exists specifically to bound {@code close()}'s wait against a scenario the
     * pipeline's own completion signal cannot distinguish on its own: if a caller
     * supplies their own {@link ExecutorService} via {@link #executor} and shuts it
     * down independently, without ever calling {@code close()} first, no worker thread
     * remains to ever resolve that pipeline's completion — an unbounded wait would
     * therefore hang {@code close()} forever. A timeout in that situation is logged at
     * {@code WARNING} rather than thrown, since {@code close()} declares no checked
     * exception.
     * <p>
     * Optional; defaults to 30 seconds.
     *
     * @param timeout The maximum time to wait for dispatch pipelines to drain.
     * @return This builder instance.
     * @throws software.frisby.core.validation.NullValueException            if {@code timeout} is null.
     * @throws software.frisby.core.validation.DurationOutsideRangeException if {@code timeout} is not positive.
     */
    SseListenerBuilder closeTimeout(Duration timeout);

    /**
     * Validates the configured navigation, handlers, and options, and assembles an
     * {@link SseListener}. Performs no I/O and starts no threads — call
     * {@link SseListener#connectAsync()} to actually open a connection.
     * <p>
     * At least one handler must be registered — zero or more named {@link #onEvent}
     * registrations, plus, optionally, one catch-all {@link #onUnhandledEvent}
     * registration — before calling this method; a listener with nowhere at all to
     * route received events is never a valid configuration.
     *
     * @return An {@link SseListener} configured from this builder.
     * @throws IllegalStateException if no {@link #onEvent} or {@link #onUnhandledEvent}
     *                               handler of any kind was ever registered.
     */
    SseListener build();
}
