package software.frisby.web.client;

import software.frisby.core.validation.Values;
import software.frisby.web.client.security.SecurityProvider;
import software.frisby.web.serial.GenericType;

import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static software.frisby.web.client.RequestConstants.RESPONSE_TYPE_ARGUMENT_NAME;

/**
 * Package-private implementation of {@link GetSpec}.
 * <p>
 * Navigation state is held by a {@link RequestState} instance; this class is
 * responsible only for assembling and dispatching GET-specific requests via
 * the shared {@link HttpEngine}.
 */
final class GetRequest implements GetSpec {
    private static final String GET = "GET";

    private final HttpEngine engine;
    private final RequestState state;

    GetRequest(HttpEngine engine, SecurityProvider defaultSecurity) {
        this.engine = engine;
        this.state = new RequestState(defaultSecurity);
    }

    @Override
    public GetSpec path(String path) {
        state.path(path);
        return this;
    }

    @Override
    public GetSpec path(String path, String parameterId, String parameterValue) {
        state.path(path, parameterId, parameterValue);
        return this;
    }

    @Override
    public GetSpec path(String path, PathParameter... parameters) {
        state.path(path, parameters);
        return this;
    }

    @Override
    public GetSpec parameter(String name, String value) {
        state.parameter(name, value);
        return this;
    }

    @Override
    public GetSpec parameter(String name, String... values) {
        state.parameter(name, values);
        return this;
    }

    @Override
    public GetSpec header(String name, String value) {
        state.header(name, value);
        return this;
    }

    @Override
    public GetSpec header(String name, String... values) {
        state.header(name, values);
        return this;
    }

    @Override
    public GetSpec cookie(HttpCookie cookie) {
        state.cookie(cookie);
        return this;
    }

    @Override
    public GetSpec security(SecurityProvider provider) {
        state.security(provider);
        return this;
    }

    @Override
    public GetSpec tag(String key, String value) {
        state.tag(key, value);
        return this;
    }

    @Override
    public GetSpec readTimeout(Duration timeout) {
        state.readTimeout(timeout);
        return this;
    }

    @Override
    public <T> HttpResponse<T> send(Class<T> responseType) {
        Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);

        URI uri = state.resolveUri(engine.configuration().uri());

        return engine.send(
                GET,
                uri,
                () -> OutboundRequest.of(
                        state.buildRequest(
                                uri,
                                GET,
                                HttpRequest.BodyPublishers.noBody(),
                                true,
                                DefaultClientConfiguration.acceptEncoding(engine.configuration().decompressors()),
                                state.resolveReadTimeout(engine.configuration().readTimeout())
                        ),
                        state.tags()
                ),
                JsonBodyHandler.of(
                        engine.configuration().serializer(),
                        responseType,
                        GET,
                        uri,
                        engine.configuration().decompressors()
                )
        );
    }

    @Override
    public <T> HttpResponse<T> send(GenericType<T> responseType) {
        Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);

        URI uri = state.resolveUri(engine.configuration().uri());

        return engine.send(
                GET,
                uri,
                () -> OutboundRequest.of(
                        state.buildRequest(
                                uri,
                                GET,
                                HttpRequest.BodyPublishers.noBody(),
                                true,
                                DefaultClientConfiguration.acceptEncoding(engine.configuration().decompressors()),
                                state.resolveReadTimeout(engine.configuration().readTimeout())
                        ),
                        state.tags()
                ),
                JsonBodyHandler.of(
                        engine.configuration().serializer(),
                        responseType,
                        GET,
                        uri,
                        engine.configuration().decompressors()
                )
        );
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType) {
        Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);

        URI uri = state.resolveUri(engine.configuration().uri());

        return engine.sendAsync(
                GET,
                uri,
                () -> OutboundRequest.of(
                        state.buildRequest(
                                uri,
                                GET,
                                HttpRequest.BodyPublishers.noBody(),
                                true,
                                DefaultClientConfiguration.acceptEncoding(engine.configuration().decompressors()),
                                state.resolveReadTimeout(engine.configuration().readTimeout())
                        ),
                        state.tags()
                ),
                JsonBodyHandler.of(
                        engine.configuration().serializer(),
                        responseType,
                        GET,
                        uri,
                        engine.configuration().decompressors()
                )
        );
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType) {
        Values.notNull(RESPONSE_TYPE_ARGUMENT_NAME, responseType);

        URI uri = state.resolveUri(engine.configuration().uri());

        return engine.sendAsync(
                GET,
                uri,
                () -> OutboundRequest.of(
                        state.buildRequest(
                                uri,
                                GET,
                                HttpRequest.BodyPublishers.noBody(),
                                true,
                                DefaultClientConfiguration.acceptEncoding(engine.configuration().decompressors()),
                                state.resolveReadTimeout(engine.configuration().readTimeout())
                        ),
                        state.tags()
                ),
                JsonBodyHandler.of(
                        engine.configuration().serializer(),
                        responseType,
                        GET,
                        uri,
                        engine.configuration().decompressors()
                )
        );
    }
}
