package software.frisby.web.client.test;

import software.frisby.core.validation.Numbers;
import software.frisby.core.validation.Strings;
import software.frisby.core.validation.StringSequences;
import software.frisby.core.validation.Values;

import javax.net.ssl.SSLSession;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A hand-constructed {@link HttpResponse} for use as a canned terminal result in a fake
 * {@code *Spec} (e.g. {@link FakeGetSpec}, {@link FakePostSpec}).
 * <p>
 * {@code java.net.http.HttpResponse} has no public implementation or builder usable
 * outside the JDK's own {@code HttpClient}, so this type fills that gap for tests.
 * Construct one with {@link #builder()} and hand it to a fake spec's own builder to
 * drive a translation layer's success-handling branches with an arbitrary status code,
 * headers, and body.
 *
 * <pre>{@code
 * HttpResponse<User> response = FakeHttpResponse.<User>builder()
 *         .statusCode(200)
 *         .body(new User("42", "Ada"))
 *         .build();
 *
 * // A redirect the client did not follow — body is absent, matching real client behavior.
 * HttpResponse<User> redirect = FakeHttpResponse.<User>builder()
 *         .statusCode(302)
 *         .header("Location", "/users/42")
 *         .build();
 * }</pre>
 *
 * @param <T> The response body type.
 * @see FakeGetSpec#builder()
 * @see FakePostSpec#builder()
 * @see FakePutSpec#builder()
 * @see FakePatchSpec#builder()
 * @see FakeDeleteSpec#builder()
 * @see FakeHeadSpec#builder()
 * @see FakeSseSpec#builder()
 * @see FakeDownloadSpec#builder()
 */
public final class FakeHttpResponse<T> implements HttpResponse<T> {
    private static final int DEFAULT_STATUS_CODE = 200;
    private static final int MIN_STATUS_CODE = 100;
    private static final int MAX_STATUS_CODE = 599;

    private static final String STATUS_CODE_ARGUMENT_NAME = "statusCode";
    private static final String HEADER_NAME_ARGUMENT_NAME = "name";
    private static final String HEADER_VALUE_ARGUMENT_NAME = "value";
    private static final String HEADER_VALUES_ARGUMENT_NAME = "values";
    private static final String URI_ARGUMENT_NAME = "uri";
    private static final String VERSION_ARGUMENT_NAME = "version";
    private static final String REQUEST_ARGUMENT_NAME = "request";
    private static final String PREVIOUS_RESPONSE_ARGUMENT_NAME = "previousResponse";
    private static final String SSL_SESSION_ARGUMENT_NAME = "sslSession";

    private final int statusCode;
    private final HttpHeaders headers;
    private final T body;
    private final URI uri;
    private final HttpClient.Version version;
    private final HttpRequest request;
    private final HttpResponse<T> previousResponse;
    private final SSLSession sslSession;

    private FakeHttpResponse(Builder<T> builder) {
        this.statusCode = builder.statusCode;
        this.headers = HttpHeaders.of(builder.headers, (name, value) -> true);
        this.body = builder.body;
        this.uri = builder.uri;
        this.version = builder.version;
        this.request = builder.request;
        this.previousResponse = builder.previousResponse;
        this.sslSession = builder.sslSession;
    }

    /**
     * Returns a new builder for constructing a {@link FakeHttpResponse}.
     * <p>
     * Defaults to status code {@code 200}, no headers, a {@code null} body, and
     * {@link HttpClient.Version#HTTP_1_1} — override only what a given test cares about.
     *
     * @param <T> The response body type.
     * @return A new {@link Builder}.
     */
    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Returns the HTTP response status code configured on this response.
     *
     * @return The status code.
     */
    @Override
    public int statusCode() {
        return statusCode;
    }

    /**
     * Returns the {@link HttpRequest} configured on this response, or {@code null} if
     * never set — most fake-spec consumers never need to configure or inspect this.
     *
     * @return The request, or {@code null} if not configured.
     */
    @Override
    public HttpRequest request() {
        return request;
    }

    /**
     * Returns the previous response configured on this response, for simulating a
     * redirect chain.
     *
     * @return The previous response, or empty if not configured.
     */
    @Override
    public Optional<HttpResponse<T>> previousResponse() {
        return Optional.ofNullable(previousResponse);
    }

    /**
     * Returns the response headers configured on this response.
     *
     * @return The headers; empty if none were configured.
     */
    @Override
    public HttpHeaders headers() {
        return headers;
    }

    /**
     * Returns the response body configured on this response.
     *
     * @return The body, or {@code null} if not configured.
     */
    @Override
    public T body() {
        return body;
    }

    /**
     * Returns the {@link SSLSession} configured on this response, or {@code null} if
     * never set — most fake-spec consumers never need to configure or inspect this.
     *
     * @return The SSL session, or empty if not configured.
     */
    @Override
    public Optional<SSLSession> sslSession() {
        return Optional.ofNullable(sslSession);
    }

    /**
     * Returns the request URI configured on this response, or {@code null} if never set.
     *
     * @return The URI, or {@code null} if not configured.
     */
    @Override
    public URI uri() {
        return uri;
    }

    /**
     * Returns the HTTP version configured on this response.
     *
     * @return The HTTP version; {@link HttpClient.Version#HTTP_1_1} if never configured.
     */
    @Override
    public HttpClient.Version version() {
        return version;
    }

    /**
     * A fluent builder for configuring and constructing a {@link FakeHttpResponse}.
     *
     * @param <T> The response body type.
     * @see FakeHttpResponse#builder()
     */
    public static final class Builder<T> {
        private final Map<String, List<String>> headers;
        private int statusCode;
        private T body;
        private URI uri;
        private HttpClient.Version version;
        private HttpRequest request;
        private HttpResponse<T> previousResponse;
        private SSLSession sslSession;

        private Builder() {
            this.headers = new LinkedHashMap<>();
            this.statusCode = DEFAULT_STATUS_CODE;
            this.body = null;
            this.uri = null;
            this.version = HttpClient.Version.HTTP_1_1;
            this.request = null;
            this.previousResponse = null;
            this.sslSession = null;
        }

        /**
         * Sets the HTTP response status code.
         *
         * @param statusCode The status code; must be between {@code 100} and {@code 599}
         *                   inclusive.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NumericValueOutsideRangeException if
         *                                                                           {@code statusCode}
         *                                                                           is outside
         *                                                                           {@code [100, 599]}.
         */
        public Builder<T> statusCode(int statusCode) {
            this.statusCode = Numbers.range(STATUS_CODE_ARGUMENT_NAME, statusCode, MIN_STATUS_CODE, MAX_STATUS_CODE);
            return this;
        }

        /**
         * Adds a response header.
         *
         * @param name  The header name.
         * @param value The header value.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException  if {@code name} or {@code value} is null.
         * @throws software.frisby.core.validation.BlankValueException if {@code name} or {@code value} is blank.
         */
        public Builder<T> header(String name, String value) {
            String validName = Strings.notBlank(HEADER_NAME_ARGUMENT_NAME, name);
            String validValue = Strings.notBlank(HEADER_VALUE_ARGUMENT_NAME, value);

            headers.computeIfAbsent(validName, key -> new ArrayList<>()).add(validValue);
            return this;
        }

        /**
         * Adds a multivalued response header. One header entry is added per value.
         *
         * @param name   The header name.
         * @param values The header values; one entry is added per value.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException       if {@code name} is null or
         *                                                                  {@code values} is null.
         * @throws software.frisby.core.validation.MissingElementsException if {@code values} is empty.
         * @throws software.frisby.core.validation.BlankValueException      if {@code name} is blank or any
         *                                                                  element of {@code values} is blank.
         */
        public Builder<T> header(String name, String... values) {
            String validName = Strings.notBlank(HEADER_NAME_ARGUMENT_NAME, name);
            String[] validValues = StringSequences.notBlank(HEADER_VALUES_ARGUMENT_NAME, values);

            for (String value : validValues) {
                headers.computeIfAbsent(validName, key -> new ArrayList<>()).add(value);
            }
            return this;
        }

        /**
         * Sets the response body.
         *
         * @param body The response body; {@code null} is accepted, matching the real
         *             client's behavior for non-{@code 2xx} responses that do not throw.
         * @return This builder instance.
         */
        public Builder<T> body(T body) {
            this.body = body;
            return this;
        }

        /**
         * Sets the request URI reflected back by this response.
         *
         * @param uri The request URI.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code uri} is null.
         */
        public Builder<T> uri(URI uri) {
            this.uri = Values.notNull(URI_ARGUMENT_NAME, uri);
            return this;
        }

        /**
         * Sets the HTTP version reflected back by this response.
         *
         * @param version The HTTP version.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code version} is null.
         */
        public Builder<T> version(HttpClient.Version version) {
            this.version = Values.notNull(VERSION_ARGUMENT_NAME, version);
            return this;
        }

        /**
         * Sets the {@link HttpRequest} reflected back by this response.
         *
         * @param request The request.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code request} is null.
         */
        public Builder<T> request(HttpRequest request) {
            this.request = Values.notNull(REQUEST_ARGUMENT_NAME, request);
            return this;
        }

        /**
         * Sets the previous response reflected back by this response, for simulating a
         * redirect chain.
         *
         * @param previousResponse The previous response.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code previousResponse} is null.
         */
        public Builder<T> previousResponse(HttpResponse<T> previousResponse) {
            this.previousResponse = Values.notNull(PREVIOUS_RESPONSE_ARGUMENT_NAME, previousResponse);
            return this;
        }

        /**
         * Sets the {@link SSLSession} reflected back by this response.
         *
         * @param sslSession The SSL session.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code sslSession} is null.
         */
        public Builder<T> sslSession(SSLSession sslSession) {
            this.sslSession = Values.notNull(SSL_SESSION_ARGUMENT_NAME, sslSession);
            return this;
        }

        /**
         * Builds the {@link FakeHttpResponse} instance.
         *
         * @return A new {@link FakeHttpResponse}.
         */
        public FakeHttpResponse<T> build() {
            return new FakeHttpResponse<>(this);
        }
    }
}
