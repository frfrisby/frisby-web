package software.frisby.web.client.test;

import software.frisby.core.validation.Values;
import software.frisby.web.client.HeadSpec;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * A fake {@link HeadSpec} that records every builder-chain call and resolves
 * {@link #send()}/{@link #sendAsync()} to a pre-configured canned
 * {@link HttpResponse} or exception, with no real HTTP call.
 * <p>
 * Construct with {@link #builder()}, configure either a canned response (via
 * {@link Builder#response(HttpResponse)}) or an exception (via
 * {@link Builder#exception(RuntimeException)}) — never both — and hand the result
 * to a {@link FakeClient.Builder#head(java.util.function.Supplier)} supplier. After
 * exercising the code under test, assert against the {@code recorded*} accessors to
 * verify it called this spec correctly.
 *
 * @see FakeClient
 * @see FakeHttpResponse
 */
public final class FakeHeadSpec extends AbstractFakeSpec implements HeadSpec {
    private final TerminalResult result;

    private FakeHeadSpec(Builder builder) {
        this.result = TerminalResult.of(builder.response, builder.exception);
    }

    /**
     * Returns a new builder for constructing a {@link FakeHeadSpec}.
     *
     * @return A new {@link Builder}.
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public HeadSpec path(String path) {
        recorder.recordPath(path);
        return this;
    }

    @Override
    public HeadSpec path(String path, String parameterId, String parameterValue) {
        recorder.recordPath(path, parameterId, parameterValue);
        return this;
    }

    @Override
    public HeadSpec path(String path, PathParameter... parameters) {
        recorder.recordPath(path, parameters);
        return this;
    }

    @Override
    public HeadSpec parameter(String name, String value) {
        recorder.recordParameter(name, value);
        return this;
    }

    @Override
    public HeadSpec parameter(String name, String... values) {
        recorder.recordParameter(name, values);
        return this;
    }

    @Override
    public HeadSpec header(String name, String value) {
        recorder.recordHeader(name, value);
        return this;
    }

    @Override
    public HeadSpec header(String name, String... values) {
        recorder.recordHeader(name, values);
        return this;
    }

    @Override
    public HeadSpec cookie(HttpCookie cookie) {
        recorder.recordCookie(cookie);
        return this;
    }

    @Override
    public HeadSpec security(SecurityProvider provider) {
        recorder.recordSecurity(provider);
        return this;
    }

    @Override
    public HeadSpec tag(String key, String value) {
        recorder.recordTag(key, value);
        return this;
    }

    @Override
    public HeadSpec readTimeout(Duration timeout) {
        recorder.recordTimeout(timeout);
        return this;
    }

    @Override
    public HttpResponse<Void> send() {
        return result.resolve();
    }

    @Override
    public CompletableFuture<HttpResponse<Void>> sendAsync() {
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
     * A fluent builder for configuring and constructing a {@link FakeHeadSpec}.
     *
     * @see FakeHeadSpec#builder()
     */
    public static final class Builder {
        private static final String RESPONSE_ARGUMENT_NAME = "response";
        private static final String EXCEPTION_ARGUMENT_NAME = "exception";

        private HttpResponse<Void> response;
        private RuntimeException exception;

        private Builder() {
            this.response = null;
            this.exception = null;
        }

        /**
         * Configures the canned response {@link #send()}/{@link #sendAsync()} will
         * return.
         * <p>
         * Mutually exclusive with {@link #exception(RuntimeException)}; leaving both
         * unconfigured is valid and causes the terminal methods to throw
         * {@link UnsupportedOperationException}.
         *
         * @param response The canned response.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code response} is null.
         */
        public Builder response(HttpResponse<Void> response) {
            this.response = Values.notNull(RESPONSE_ARGUMENT_NAME, response);
            return this;
        }

        /**
         * Configures the exception {@link #send()} will throw (and {@link #sendAsync()}
         * will complete exceptionally with).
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
         * Builds the {@link FakeHeadSpec} instance.
         *
         * @return A new {@link FakeHeadSpec}.
         * @throws software.frisby.core.validation.TooManyFieldsException if both
         *                                                                {@link #response(HttpResponse)} and
         *                                                                {@link #exception(RuntimeException)} were
         *                                                                configured.
         */
        public FakeHeadSpec build() {
            return new FakeHeadSpec(this);
        }
    }
}
