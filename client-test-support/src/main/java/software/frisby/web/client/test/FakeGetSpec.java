package software.frisby.web.client.test;

import software.frisby.core.validation.Values;
import software.frisby.web.client.GetSpec;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;
import software.frisby.web.serial.GenericType;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * A fake {@link GetSpec} that records every builder-chain call and resolves its
 * terminal methods ({@link #send(Class)}, {@link #send(GenericType)},
 * {@link #sendAsync(Class)}, {@link #sendAsync(GenericType)}) to a pre-configured
 * canned {@link HttpResponse} or exception, with no real HTTP call.
 * <p>
 * Construct with {@link #builder()}, configure either a canned response (via
 * {@link Builder#response(HttpResponse)}) or an exception (via
 * {@link Builder#exception(RuntimeException)}) — never both — and hand the result
 * to a {@link FakeClient.Builder#get(java.util.function.Supplier)} supplier. After
 * exercising the code under test, assert against the {@code recorded*} accessors to
 * verify it called this spec correctly.
 *
 * <pre>{@code
 * FakeGetSpec spec = FakeGetSpec.builder()
 *         .response(FakeHttpResponse.<User>builder().statusCode(200).body(user).build())
 *         .build();
 *
 * User result = new DefaultUserClient(client).getUser(userId);
 *
 * assertEquals("/users/{id}", spec.recordedPath().orElseThrow());
 * assertEquals(User.class, spec.recordedResponseType().orElseThrow());
 * }</pre>
 *
 * @see FakeClient
 * @see FakeHttpResponse
 */
public final class FakeGetSpec extends AbstractFakeSpec implements GetSpec {
    private static final String RESPONSE_TYPE_ARGUMENT_NAME = "responseType";

    private final TerminalResult result;
    private Class<?> recordedResponseType;
    private GenericType<?> recordedGenericResponseType;

    private FakeGetSpec(Builder builder) {
        this.result = TerminalResult.of(builder.response, builder.exception);
        this.recordedResponseType = null;
        this.recordedGenericResponseType = null;
    }

    /**
     * Returns a new builder for constructing a {@link FakeGetSpec}.
     *
     * @return A new {@link Builder}.
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public GetSpec path(String path) {
        recorder.recordPath(path);
        return this;
    }

    @Override
    public GetSpec path(String path, String parameterId, String parameterValue) {
        recorder.recordPath(path, parameterId, parameterValue);
        return this;
    }

    @Override
    public GetSpec path(String path, PathParameter... parameters) {
        recorder.recordPath(path, parameters);
        return this;
    }

    @Override
    public GetSpec parameter(String name, String value) {
        recorder.recordParameter(name, value);
        return this;
    }

    @Override
    public GetSpec parameter(String name, String... values) {
        recorder.recordParameter(name, values);
        return this;
    }

    @Override
    public GetSpec header(String name, String value) {
        recorder.recordHeader(name, value);
        return this;
    }

    @Override
    public GetSpec header(String name, String... values) {
        recorder.recordHeader(name, values);
        return this;
    }

    @Override
    public GetSpec cookie(HttpCookie cookie) {
        recorder.recordCookie(cookie);
        return this;
    }

    @Override
    public GetSpec security(SecurityProvider provider) {
        recorder.recordSecurity(provider);
        return this;
    }

    @Override
    public GetSpec tag(String key, String value) {
        recorder.recordTag(key, value);
        return this;
    }

    @Override
    public GetSpec readTimeout(Duration timeout) {
        recorder.recordTimeout(timeout);
        return this;
    }

    @Override
    public <T> HttpResponse<T> send(Class<T> responseType) {
        recordedResponseType = Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);
        return result.resolve();
    }

    @Override
    public <T> HttpResponse<T> send(GenericType<T> responseType) {
        recordedGenericResponseType = Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);
        return result.resolve();
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType) {
        recordedResponseType = Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);
        return result.resolveAsync();
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType) {
        recordedGenericResponseType = Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);
        return result.resolveAsync();
    }

    /**
     * Returns the per-call read timeout recorded by {@code readTimeout(...)}.
     *
     * @return The recorded read timeout, or empty if never called.
     */
    public Optional<Duration> recordedReadTimeout() {
        return recorder.recordedTimeout();
    }

    /**
     * Returns the response type token recorded by {@link #send(Class)}/{@link #sendAsync(Class)},
     * if that overload (rather than the {@link GenericType} overload) was invoked.
     *
     * @return The recorded response type, or empty if never invoked.
     */
    public Optional<Class<?>> recordedResponseType() {
        return Optional.ofNullable(recordedResponseType);
    }

    /**
     * Returns the generic response type token recorded by {@link #send(GenericType)}/
     * {@link #sendAsync(GenericType)}, if that overload (rather than the {@link Class}
     * overload) was invoked.
     *
     * @return The recorded generic response type, or empty if never invoked.
     */
    public Optional<GenericType<?>> recordedGenericResponseType() {
        return Optional.ofNullable(recordedGenericResponseType);
    }

    /**
     * A fluent builder for configuring and constructing a {@link FakeGetSpec}.
     *
     * @see FakeGetSpec#builder()
     */
    public static final class Builder {
        private static final String RESPONSE_ARGUMENT_NAME = "response";
        private static final String EXCEPTION_ARGUMENT_NAME = "exception";

        private HttpResponse<?> response;
        private RuntimeException exception;

        private Builder() {
            this.response = null;
            this.exception = null;
        }

        /**
         * Configures the canned response {@link #send(Class)}/{@link #send(GenericType)}
         * (and their async counterparts) will return.
         * <p>
         * Mutually exclusive with {@link #exception(RuntimeException)}; leaving both
         * unconfigured is valid and causes the terminal methods to throw
         * {@link UnsupportedOperationException}.
         *
         * @param response The canned response.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code response} is null.
         */
        public Builder response(HttpResponse<?> response) {
            this.response = Values.notNull(RESPONSE_ARGUMENT_NAME, response);
            return this;
        }

        /**
         * Configures the exception {@link #send(Class)}/{@link #send(GenericType)} will
         * throw (and their async counterparts will complete exceptionally with).
         * <p>
         * Mutually exclusive with {@link #response(HttpResponse)}; leaving both
         * unconfigured is valid and causes the terminal methods to throw
         * {@link UnsupportedOperationException}.
         *
         * @param exception The exception to throw.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code exception} is null.
         */
        public Builder exception(RuntimeException exception) {
            this.exception = Values.notNull(EXCEPTION_ARGUMENT_NAME, exception);
            return this;
        }

        /**
         * Builds the {@link FakeGetSpec} instance.
         *
         * @return A new {@link FakeGetSpec}.
         * @throws software.frisby.core.validation.TooManyFieldsException if both
         *                                                                {@link #response(HttpResponse)} and
         *                                                                {@link #exception(RuntimeException)} were
         *                                                                configured.
         */
        public FakeGetSpec build() {
            return new FakeGetSpec(this);
        }
    }
}
