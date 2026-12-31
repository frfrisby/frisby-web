package software.frisby.web.client.test;

import software.frisby.core.validation.Values;
import software.frisby.web.client.ContentCompressor;
import software.frisby.web.client.FormData;
import software.frisby.web.client.FormUrlEncoded;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.PostSpec;
import software.frisby.web.client.security.SecurityProvider;
import software.frisby.web.serial.GenericType;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * A fake {@link PostSpec} that records every builder-chain call and resolves its
 * terminal methods ({@link #send()}, {@link #send(Class)}, {@link #send(GenericType)},
 * {@link #sendAsync()}, {@link #sendAsync(Class)}, {@link #sendAsync(GenericType)}) to
 * a pre-configured canned {@link HttpResponse} or exception, with no real HTTP call.
 * <p>
 * Construct with {@link #builder()}, configure either a canned response (via
 * {@link Builder#response(HttpResponse)}) or an exception (via
 * {@link Builder#exception(RuntimeException)}) — never both — and hand the result
 * to a {@link FakeClient.Builder#post(java.util.function.Supplier)} supplier. After
 * exercising the code under test, assert against the {@code recorded*} accessors to
 * verify it called this spec correctly.
 *
 * @see FakeClient
 * @see FakeHttpResponse
 */
public final class FakePostSpec extends AbstractFakeSpec implements PostSpec {
    private static final String RESPONSE_TYPE_ARGUMENT_NAME = "responseType";

    private final TerminalResult result;
    private Class<?> recordedResponseType;
    private GenericType<?> recordedGenericResponseType;
    private boolean recordedCompressionRequested;
    private ContentCompressor recordedContentCompressor;
    private Object recordedBody;
    private FormData recordedFormDataBody;
    private FormUrlEncoded recordedFormUrlEncodedBody;

    private FakePostSpec(Builder builder) {
        this.result = TerminalResult.of(builder.response, builder.exception);
        this.recordedResponseType = null;
        this.recordedGenericResponseType = null;
        this.recordedCompressionRequested = false;
        this.recordedContentCompressor = null;
        this.recordedBody = null;
        this.recordedFormDataBody = null;
        this.recordedFormUrlEncodedBody = null;
    }

    /**
     * Returns a new builder for constructing a {@link FakePostSpec}.
     *
     * @return A new {@link Builder}.
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public PostSpec path(String path) {
        recorder.recordPath(path);
        return this;
    }

    @Override
    public PostSpec path(String path, String parameterId, String parameterValue) {
        recorder.recordPath(path, parameterId, parameterValue);
        return this;
    }

    @Override
    public PostSpec path(String path, PathParameter... parameters) {
        recorder.recordPath(path, parameters);
        return this;
    }

    @Override
    public PostSpec parameter(String name, String value) {
        recorder.recordParameter(name, value);
        return this;
    }

    @Override
    public PostSpec parameter(String name, String... values) {
        recorder.recordParameter(name, values);
        return this;
    }

    @Override
    public PostSpec header(String name, String value) {
        recorder.recordHeader(name, value);
        return this;
    }

    @Override
    public PostSpec header(String name, String... values) {
        recorder.recordHeader(name, values);
        return this;
    }

    @Override
    public PostSpec cookie(HttpCookie cookie) {
        recorder.recordCookie(cookie);
        return this;
    }

    @Override
    public PostSpec security(SecurityProvider provider) {
        recorder.recordSecurity(provider);
        return this;
    }

    @Override
    public PostSpec tag(String key, String value) {
        recorder.recordTag(key, value);
        return this;
    }

    @Override
    public PostSpec readTimeout(Duration timeout) {
        recorder.recordTimeout(timeout);
        return this;
    }

    @Override
    public PostSpec compress() {
        recordedCompressionRequested = true;
        return this;
    }

    @Override
    public PostSpec compress(ContentCompressor compressor) {
        recordedCompressionRequested = true;
        recordedContentCompressor = Values.notNull("compressor", compressor);
        return this;
    }

    @Override
    public PostSpec body(Object body) {
        recordedBody = Values.notNull("body", body);
        return this;
    }

    @Override
    public PostSpec body(FormData formData) {
        recordedFormDataBody = Values.notNull("formData", formData);
        return this;
    }

    @Override
    public PostSpec body(FormUrlEncoded formUrlEncoded) {
        recordedFormUrlEncodedBody = Values.notNull("formUrlEncoded", formUrlEncoded);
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
    public HttpResponse<Void> send() {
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
     * Returns whether {@link #compress()} or {@link #compress(ContentCompressor)} was called.
     *
     * @return {@code true} if either {@code compress(...)} overload was called.
     */
    public boolean recordedCompressionRequested() {
        return recordedCompressionRequested;
    }

    /**
     * Returns the custom compressor recorded by {@link #compress(ContentCompressor)}.
     *
     * @return The recorded compressor, or empty if {@link #compress(ContentCompressor)} was
     * never called (including when the no-arg {@link #compress()} was used instead).
     */
    public Optional<ContentCompressor> recordedContentCompressor() {
        return Optional.ofNullable(recordedContentCompressor);
    }

    /**
     * Returns the JSON request body recorded by {@link #body(Object)}.
     *
     * @return The recorded body, or empty if {@link #body(Object)} was never called.
     */
    public Optional<Object> recordedBody() {
        return Optional.ofNullable(recordedBody);
    }

    /**
     * Returns the multipart request body recorded by {@link #body(FormData)}.
     *
     * @return The recorded multipart body, or empty if {@link #body(FormData)} was never called.
     */
    public Optional<FormData> recordedFormDataBody() {
        return Optional.ofNullable(recordedFormDataBody);
    }

    /**
     * Returns the URL-encoded form body recorded by {@link #body(FormUrlEncoded)}.
     *
     * @return The recorded form body, or empty if {@link #body(FormUrlEncoded)} was never called.
     */
    public Optional<FormUrlEncoded> recordedFormUrlEncodedBody() {
        return Optional.ofNullable(recordedFormUrlEncodedBody);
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
     * A fluent builder for configuring and constructing a {@link FakePostSpec}.
     *
     * @see FakePostSpec#builder()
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
         * Configures the canned response the terminal {@code send}/{@code sendAsync}
         * methods will return.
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
         * Configures the exception the terminal {@code send} methods will throw (and
         * {@code sendAsync} methods will complete exceptionally with).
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
         * Builds the {@link FakePostSpec} instance.
         *
         * @return A new {@link FakePostSpec}.
         * @throws software.frisby.core.validation.TooManyFieldsException if both
         *                                                                {@link #response(HttpResponse)} and
         *                                                                {@link #exception(RuntimeException)} were
         *                                                                configured.
         */
        public FakePostSpec build() {
            return new FakePostSpec(this);
        }
    }
}
