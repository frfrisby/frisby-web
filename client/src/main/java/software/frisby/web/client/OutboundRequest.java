package software.frisby.web.client;

import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Bundles a {@link HttpRequest} with an optional body snapshot for logging, along
 * with whether the body can be safely rebuilt and resent on a retry attempt.
 * <p>
 * The body snapshot is the raw UTF-8 bytes of the request body, captured before
 * the body publisher is created so they are available for log output:
 * <ul>
 *   <li>JSON entity bodies — the serialized JSON bytes (pre-compression for gzip requests);
 *       shared with the {@link HttpRequest.BodyPublisher} for non-compressed bodies,
 *       so no extra allocation is required</li>
 *   <li>Form-urlencoded bodies — the URL-encoded bytes; also shared with the publisher</li>
 *   <li>Multipart form-data bodies — {@link #MULTIPART_SNAPSHOT} (streamed; cannot be reproduced)</li>
 *   <li>Bodiless requests (GET, HEAD, DELETE, etc.) — {@code null}</li>
 * </ul>
 * <p>
 * {@code replayableBody} is {@code true} for every body type above except a
 * multipart body containing one or more {@link FormStreamPart} parts — see
 * {@link FormData#isReplayable()}.
 * <p>
 * {@link RequestLogger} converts the bytes to a {@link String} only at log time and
 * only when the relevant log level is active — avoiding a redundant String allocation
 * on every request in production.
 * <p>
 * {@code tags} carries the caller-supplied {@code tag(String, String)} values through
 * to the terminal {@link software.frisby.web.client.event.RequestCompletedEvent} /
 * {@link software.frisby.web.client.event.RequestFailedEvent} — this is the one object
 * already threaded through every retry attempt and the async thread hand-off in
 * {@link HttpEngine}, so it is the natural carrier rather than introducing a second,
 * parallel plumbing path just for tags.
 */
@SuppressWarnings("java:S6218") // array equality is intentionally unused — this is an internal logging carrier, not a value type
record OutboundRequest(HttpRequest request, byte[] bodySnapshot, boolean replayableBody, Map<String, String> tags) {
    /**
     * Placeholder used as the body snapshot for {@code multipart/form-data} requests.
     */
    static final byte[] MULTIPART_SNAPSHOT =
            "[multipart/form-data — body not logged]".getBytes(StandardCharsets.UTF_8);

    /**
     * Factory for bodiless requests (GET, DELETE, HEAD).
     */
    static OutboundRequest of(HttpRequest request, Map<String, String> tags) {
        return new OutboundRequest(request, null, true, tags);
    }

    /**
     * Factory for requests that carry a loggable, replayable body snapshot.
     */
    static OutboundRequest of(HttpRequest request, byte[] bodySnapshot, Map<String, String> tags) {
        return new OutboundRequest(request, bodySnapshot, true, tags);
    }

    /**
     * Factory for requests whose replayability must be determined explicitly — used
     * for multipart form-data bodies, where replayability depends on the parts
     * present (see {@link FormData#isReplayable()}).
     */
    static OutboundRequest of(HttpRequest request, byte[] bodySnapshot, boolean replayableBody, Map<String, String> tags) {
        return new OutboundRequest(request, bodySnapshot, replayableBody, tags);
    }
}

