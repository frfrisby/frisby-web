package software.frisby.web.client.test;

import software.frisby.core.validation.FieldGroup;
import software.frisby.core.validation.FieldGroups;

import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

/**
 * Resolves a fake {@code *Spec}'s terminal method call ({@code send()}, {@code
 * sendAsync()}, {@code stream()}, {@code streamAsync()}) to whichever of a canned
 * {@link HttpResponse} or a canned exception the test configured. The two are
 * mutually exclusive, but a test is free to configure neither. In that case, the
 * terminal method throws {@link UnsupportedOperationException}, consistent with
 * {@link FakeClient}'s own behavior for an unconfigured verb.
 * <p>
 * Not generic at the class level: the canned {@link HttpResponse} is stored erased
 * and recovered with an unchecked cast in {@link #resolve()}/{@link #resolveAsync()},
 * since the body type a fake spec's terminal method returns is only known at the
 * call site (e.g. {@link software.frisby.web.client.GetSpec#send(Class)}'s
 * {@code <T>}), not when the fake itself is built.
 */
final class TerminalResult {
    private static final FieldGroup RESULT_FIELDS = FieldGroup.of("response", "exception");

    private final HttpResponse<?> response;
    private final RuntimeException exception;

    private TerminalResult(HttpResponse<?> response, RuntimeException exception) {
        FieldGroups.atMostOne(RESULT_FIELDS, response, exception);

        this.response = response;
        this.exception = exception;
    }

    static TerminalResult of(HttpResponse<?> response, RuntimeException exception) {
        return new TerminalResult(response, exception);
    }

    @SuppressWarnings("unchecked")
    <T> HttpResponse<T> resolve() {
        if (null != exception) {
            throw exception;
        }

        if (null != response) {
            return (HttpResponse<T>) response;
        }

        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unchecked")
    <T> CompletableFuture<HttpResponse<T>> resolveAsync() {
        if (null != exception) {
            return CompletableFuture.failedFuture(exception);
        }

        if (null != response) {
            return CompletableFuture.completedFuture((HttpResponse<T>) response);
        }

        throw new UnsupportedOperationException();
    }
}
