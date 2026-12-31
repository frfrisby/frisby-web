package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.TooManyFieldsException;

import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies {@link TerminalResult} resolves to whichever of a canned response or a
 * canned exception was configured, enforces that the two are mutually exclusive, and
 * throws {@link UnsupportedOperationException} when neither was configured.
 */
class TerminalResultTest {
    @Nested
    class Resolve {
        @Test
        void responseConfigured_returnsResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            TerminalResult result = TerminalResult.of(response, null);

            HttpResponse<String> resolved = result.resolve();

            assertSame(response, resolved);
        }

        @Test
        void exceptionConfigured_throwsException() {
            RuntimeException exception = new IllegalStateException("boom");
            TerminalResult result = TerminalResult.of(null, exception);

            RuntimeException thrown = assertThrows(RuntimeException.class, result::resolve);

            assertSame(exception, thrown);
        }

        @Test
        void neitherConfigured_throwsUnsupportedOperationException() {
            TerminalResult result = TerminalResult.of(null, null);

            assertThrows(UnsupportedOperationException.class, result::resolve);
        }
    }

    @Nested
    class ResolveAsync {
        @Test
        void responseConfigured_completesWithResponse() throws ExecutionException, InterruptedException {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            TerminalResult result = TerminalResult.of(response, null);

            CompletableFuture<HttpResponse<String>> future = result.resolveAsync();

            assertSame(response, future.get());
        }

        @Test
        void exceptionConfigured_completesExceptionally() {
            RuntimeException exception = new IllegalStateException("boom");
            TerminalResult result = TerminalResult.of(null, exception);

            CompletableFuture<HttpResponse<String>> future = result.resolveAsync();

            CompletionException thrown = assertThrows(CompletionException.class, future::join);
            assertSame(exception, thrown.getCause());
        }

        @Test
        void neitherConfigured_throwsUnsupportedOperationException() {
            TerminalResult result = TerminalResult.of(null, null);

            assertThrows(UnsupportedOperationException.class, result::resolveAsync);
        }
    }

    @Nested
    class Construction {
        @Test
        void bothConfigured_throwsTooManyFieldsException() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            RuntimeException exception = new IllegalStateException("boom");

            assertThrows(TooManyFieldsException.class, () -> TerminalResult.of(response, exception));
        }
    }
}
