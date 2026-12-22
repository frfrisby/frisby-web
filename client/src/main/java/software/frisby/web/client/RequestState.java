package software.frisby.web.client;

import software.frisby.core.validation.Durations;
import software.frisby.core.validation.Sequences;
import software.frisby.core.validation.Strings;
import software.frisby.core.validation.Values;
import software.frisby.web.client.exception.HttpResponseException;
import software.frisby.web.client.exception.UriSyntaxException;
import software.frisby.web.client.security.RequestContext;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Holds the mutable navigation state shared by all HTTP verb request implementations
 * and provides the common request-building logic.
 * <p>
 * Each verb class ({@link GetRequest}, {@link DeleteRequest}, etc.) holds one
 * {@code RequestState} instance and delegates all navigation calls to it, keeping
 * the verb classes focused on their execution-specific behavior.
 */
final class RequestState {
    private static final String COOKIE_HEADER = "Cookie";
    private static final String PATH_ARGUMENT_NAME = "path";
    private static final String PARAMETERS_ARGUMENT_NAME = "parameters";
    private static final String NAME_ARGUMENT_NAME = "name";
    private static final String VALUE_ARGUMENT_NAME = "value";
    private static final String VALUES_ARGUMENT_NAME = "values";
    private static final String COOKIE_ARGUMENT_NAME = "cookie";
    private static final String PROVIDER_ARGUMENT_NAME = "provider";
    private static final String TIMEOUT_ARGUMENT_NAME = "timeout";
    private static final String KEY_ARGUMENT_NAME = "key";

    private static final Set<String> RESTRICTED_HEADERS = Set.of(
            "accept-encoding",
            "content-type",
            "content-length",
            "content-encoding",
            "transfer-encoding"
    );

    private final SecurityProvider defaultSecurity;
    private final List<Map.Entry<String, String>> queryParameters;
    private final List<Map.Entry<String, String>> headers;
    private final List<HttpCookie> cookies;
    private final Map<String, String> tags;
    private String path;
    private SecurityProvider security;
    private Duration readTimeout;

    RequestState(SecurityProvider defaultSecurity) {
        this.defaultSecurity = defaultSecurity;
        this.path = null;
        this.queryParameters = new ArrayList<>();
        this.headers = new ArrayList<>();
        this.cookies = new ArrayList<>();
        this.tags = new LinkedHashMap<>();
        this.security = null;
        this.readTimeout = null;
    }

    /**
     * Returns a {@link HttpResponse.BodyHandler} for {@code Void} responses.
     * <p>
     * On error ({@code 4xx} / {@code 5xx}), reads the body as a string and throws the
     * appropriate {@link HttpResponseException}.
     * On success, discards the response body.
     *
     * @param method The HTTP method, used to populate the exception context.
     * @param uri    The request URI, used to populate the exception context.
     * @return A body handler that produces {@code Void}.
     */
    static HttpResponse.BodyHandler<Void> voidBodyHandler(String method, URI uri) {
        return responseInfo -> {
            if (ExceptionFactory.isError(responseInfo.statusCode())) {
                return HttpResponse.BodySubscribers.mapping(
                        HttpResponse.BodySubscribers.ofString(StandardCharsets.UTF_8),
                        (Function<String, Void>) body -> {
                            String errorBody = body.isBlank() ? null : body;

                            throw ExceptionFactory.create(
                                    errorBody,
                                    method,
                                    uri,
                                    responseInfo.statusCode(),
                                    responseInfo.headers()
                            );
                        }
                );
            }

            return HttpResponse.BodySubscribers.discarding();
        };
    }

    private static void checkNotRestricted(String name) {
        if (RESTRICTED_HEADERS.contains(name.toLowerCase())) {
            throw new IllegalArgumentException(
                    "The 'header' value of '" + name + "' is invalid." +
                            "  This header is managed by the client and cannot be set directly."
            );
        }
    }

    void path(String path) {
        this.path = Strings.notBlank(PATH_ARGUMENT_NAME, path);
    }

    /**
     * @throws UriSyntaxException if {@code parameterId} does not correspond
     *                            to a {@code {name}} placeholder in {@code path}.
     */
    void path(String path, String parameterId, String parameterValue) {
        path(path, PathParameter.of(parameterId, parameterValue));
    }

    /**
     * @throws UriSyntaxException if any element of {@code parameters} does not
     *                            correspond to a {@code {name}} placeholder in {@code path}.
     */
    void path(String path, PathParameter... parameters) {
        Values.notNull(PARAMETERS_ARGUMENT_NAME, parameters);

        if (parameters.length > 0) {
            this.path = UriBuilder.substitutePath(
                    Strings.notBlank(PATH_ARGUMENT_NAME, path),
                    List.of(parameters)
            );
        } else {
            this.path = Strings.notBlank(PATH_ARGUMENT_NAME, path);
        }
    }

    void parameter(String name, String value) {
        this.queryParameters.add(Map.entry(Strings.notBlank(NAME_ARGUMENT_NAME, name), Strings.notBlank(VALUE_ARGUMENT_NAME, value)));
    }

    void parameter(String name, String... values) {
        Strings.notBlank(NAME_ARGUMENT_NAME, name);
        Sequences.notEmpty(VALUES_ARGUMENT_NAME, values);

        for (String value : values) {
            this.queryParameters.add(Map.entry(name, Strings.notBlank(VALUE_ARGUMENT_NAME, value)));
        }
    }

    void header(String name, String value) {
        checkNotRestricted(Strings.notBlank(NAME_ARGUMENT_NAME, name));
        this.headers.add(Map.entry(name, Strings.notBlank(VALUE_ARGUMENT_NAME, value)));
    }

    void header(String name, String... values) {
        checkNotRestricted(Strings.notBlank(NAME_ARGUMENT_NAME, name));
        Sequences.notEmpty(VALUES_ARGUMENT_NAME, values);

        for (String value : values) {
            this.headers.add(Map.entry(name, Strings.notBlank(VALUE_ARGUMENT_NAME, value)));
        }
    }

    void cookie(HttpCookie cookie) {
        this.cookies.add(Values.notNull(COOKIE_ARGUMENT_NAME, cookie));
    }

    void security(SecurityProvider provider) {
        this.security = Values.notNull(PROVIDER_ARGUMENT_NAME, provider);
    }

    void readTimeout(Duration timeout) {
        this.readTimeout = Durations.positive(TIMEOUT_ARGUMENT_NAME, timeout);
    }

    /**
     * Resolves the effective read timeout for this request: the per-call override set
     * via {@link #readTimeout(Duration)}, or {@code defaultReadTimeout} when no override
     * was set.
     *
     * @param defaultReadTimeout The connection-wide default from
     *                           {@link ClientConfiguration#readTimeout()}.
     * @return The effective read timeout to apply to this request.
     */
    Duration resolveReadTimeout(Duration defaultReadTimeout) {
        return null != readTimeout ? readTimeout : defaultReadTimeout;
    }

    /**
     * Adds a caller-supplied tag, surfaced on the terminal
     * {@link software.frisby.web.client.event.RequestCompletedEvent} /
     * {@link software.frisby.web.client.event.RequestFailedEvent} fired for this
     * request. Calling this with a key that was already set overwrites the previous
     * value for that key, matching {@link Map#put} semantics.
     *
     * @param key   The tag key; must not be blank.
     * @param value The tag value; must not be blank.
     */
    void tag(String key, String value) {
        this.tags.put(Strings.notBlank(KEY_ARGUMENT_NAME, key), Strings.notBlank(VALUE_ARGUMENT_NAME, value));
    }

    /**
     * Returns an unmodifiable view of the tags accumulated so far, in insertion order.
     *
     * @return The accumulated {@code key → value} tags.
     */
    Map<String, String> tags() {
        return Collections.unmodifiableMap(tags);
    }

    /**
     * Returns whether the caller has already set a header with the given name
     * (case-insensitive).
     * <p>
     * Used by request types that need a default header value only when the caller has
     * not already supplied one (e.g. {@link SseRequest}'s {@code Accept: text/event-stream}
     * default), following the same pattern as the {@code addAcceptJson} check in
     * {@link #prepareBuilder}.
     *
     * @param name The header name to check.
     * @return {@code true} if a header with this name was already added via
     * {@link #header(String, String)} or {@link #header(String, String...)}.
     */
    boolean hasHeader(String name) {
        return headers.stream().anyMatch(e -> e.getKey().equalsIgnoreCase(name));
    }

    /**
     * Resolves the final request URI from the base URI, the accumulated path,
     * and query parameters.
     *
     * @param baseUri The base URI from {@link ClientConfiguration#uri()}.
     * @return The fully resolved request URI.
     */
    URI resolveUri(URI baseUri) {
        return UriBuilder.resolve(baseUri, path, queryParameters);
    }

    /**
     * Assembles an {@link HttpRequest.Builder} from the accumulated state, ready for any
     * additional headers (e.g. {@code Content-Type}) to be applied before calling
     * {@link HttpRequest.Builder#build()}.
     * <p>
     * Body-bearing verb implementations ({@code PostRequest}, {@code PutRequest},
     * {@code PatchRequest}) use this method so they can add content headers before
     * finalizing the request.  Bodiless verb implementations call the convenience wrapper
     * {@link #buildRequest} instead.
     *
     * @param uri            The fully resolved request URI.
     * @param method         The HTTP method string (e.g. {@code "GET"}, {@code "POST"}).
     * @param bodyPublisher  The request body publisher; use
     *                       {@link HttpRequest.BodyPublishers#noBody()} for bodiless requests.
     * @param addAcceptJson  Whether to add {@code Accept: application/json}.
     * @param acceptEncoding The {@code Accept-Encoding} header value to add, or {@code null}
     *                       to omit the header.
     * @param readTimeout    The per-request read timeout from {@link ClientConfiguration#readTimeout()}.
     * @return A configured {@link HttpRequest.Builder}; call {@link HttpRequest.Builder#build()}
     * to produce the final request.
     */
    HttpRequest.Builder prepareBuilder(URI uri,
                                       String method,
                                       HttpRequest.BodyPublisher bodyPublisher,
                                       boolean addAcceptJson,
                                       String acceptEncoding,
                                       Duration readTimeout) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(uri)
                .method(method, bodyPublisher)
                .timeout(readTimeout)
                .header(Headers.USER_AGENT, "");

        boolean userSetAccept = headers.stream()
                .anyMatch(e -> e.getKey().equalsIgnoreCase(Headers.ACCEPT));

        if (addAcceptJson && !userSetAccept) {
            builder.header(Headers.ACCEPT, "application/json");
        }

        if (null != acceptEncoding) {
            builder.header(Headers.ACCEPT_ENCODING, acceptEncoding);
        }

        for (Map.Entry<String, String> entry : headers) {
            builder.header(entry.getKey(), entry.getValue());
        }

        List<HttpCookie> allCookies = new ArrayList<>(cookies);

        SecurityProvider effectiveSecurity = null != security ? security : defaultSecurity;
        if (null != effectiveSecurity) {
            effectiveSecurity.secure(new DefaultRequestContext(builder, allCookies));
        }

        if (!allCookies.isEmpty()) {
            String cookieValue = allCookies.stream()
                    .map(c -> c.getName() + "=" + c.getValue())
                    .collect(Collectors.joining("; "));

            builder.header(COOKIE_HEADER, cookieValue);
        }

        return builder;
    }

    /**
     * Assembles the {@link HttpRequest} from the accumulated state.
     * <p>
     * Convenience wrapper around {@link #prepareBuilder} for bodiless verb
     * implementations that do not need to add content headers.
     *
     * @param uri            The fully resolved request URI.
     * @param method         The HTTP method string (e.g. {@code "GET"}, {@code "POST"}).
     * @param bodyPublisher  The request body publisher; use
     *                       {@link HttpRequest.BodyPublishers#noBody()} for bodiless requests.
     * @param addAcceptJson  Whether to add {@code Accept: application/json}.
     * @param acceptEncoding The {@code Accept-Encoding} header value to add, or {@code null}
     *                       to omit the header.
     * @param readTimeout    The per-request read timeout from {@link ClientConfiguration#readTimeout()}.
     * @return The fully configured {@link HttpRequest}.
     */
    HttpRequest buildRequest(URI uri,
                             String method,
                             HttpRequest.BodyPublisher bodyPublisher,
                             boolean addAcceptJson,
                             String acceptEncoding,
                             Duration readTimeout) {
        return prepareBuilder(uri, method, bodyPublisher, addAcceptJson, acceptEncoding, readTimeout)
                .build();
    }

    private record DefaultRequestContext(HttpRequest.Builder builder,
                                         List<HttpCookie> cookies) implements RequestContext {
        @Override
        public void addHeader(String name, String value) {
            builder.header(name, value);
        }

        @Override
        public void addCookie(HttpCookie cookie) {
            cookies.add(cookie);
        }
    }
}
