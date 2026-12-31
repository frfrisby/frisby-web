package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.TooManyFieldsException;
import software.frisby.web.client.DeleteSpec;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies {@link FakeDeleteSpec} resolves {@link DeleteSpec#send()}/{@link
 * DeleteSpec#sendAsync()} to the configured canned response or exception, and exercises
 * its builder-chain overrides. Shared recording behavior is already verified in depth
 * by {@link FakeGetSpecTest} and {@link SpecRecorderTest}.
 */
class FakeDeleteSpecTest {
    @Test
    void builderChain_recordsEveryOverride() {
        FakeDeleteSpec spec = FakeDeleteSpec.builder().build();
        SecurityProvider provider = request -> {
        };

        DeleteSpec chained = spec.path("/initial")
                .path("/users/{id}", "id", "42")
                .path("/users", PathParameter.of("ignored", "1"))
                .parameter("page", "1")
                .parameter("tag", "a", "b")
                .header("X-Trace", "abc")
                .header("Accept", "a", "b")
                .cookie(new HttpCookie("session", "abc123"))
                .security(provider)
                .tag("team", "payments")
                .readTimeout(Duration.ofSeconds(5));

        assertSame(spec, chained);
        assertEquals("/users", spec.recordedPath().orElseThrow());
        assertEquals(Duration.ofSeconds(5), spec.recordedReadTimeout().orElseThrow());
        assertSame(provider, spec.recordedSecurity().orElseThrow());
    }

    @Nested
    class TerminalMethods {
        @Test
        void responseConfigured_sendReturnsResponse() {
            HttpResponse<Void> response = FakeHttpResponse.<Void>builder().build();
            FakeDeleteSpec spec = FakeDeleteSpec.builder().response(response).build();

            assertSame(response, spec.send());
        }

        @Test
        void responseConfigured_sendAsyncCompletesWithResponse() {
            HttpResponse<Void> response = FakeHttpResponse.<Void>builder().build();
            FakeDeleteSpec spec = FakeDeleteSpec.builder().response(response).build();

            CompletableFuture<HttpResponse<Void>> future = spec.sendAsync();

            assertSame(response, future.join());
        }

        @Test
        void exceptionConfigured_sendThrowsException() {
            RuntimeException exception = new IllegalStateException("boom");
            FakeDeleteSpec spec = FakeDeleteSpec.builder().exception(exception).build();

            assertSame(exception, assertThrows(RuntimeException.class, spec::send));
        }

        @Test
        void unconfigured_sendThrowsUnsupportedOperationException() {
            FakeDeleteSpec spec = FakeDeleteSpec.builder().build();

            assertThrows(UnsupportedOperationException.class, spec::send);
        }
    }

    @Nested
    class Builder {
        @Test
        void bothResponseAndException_throwsTooManyFieldsException() {
            HttpResponse<Void> response = FakeHttpResponse.<Void>builder().build();
            FakeDeleteSpec.Builder builder = FakeDeleteSpec.builder()
                    .response(response)
                    .exception(new IllegalStateException("boom"));

            assertThrows(TooManyFieldsException.class, builder::build);
        }

        @Test
        void nullResponse_throwsNullValueException() {
            FakeDeleteSpec.Builder builder = FakeDeleteSpec.builder();

            assertThrows(NullValueException.class, () -> builder.response(null));
        }

        @Test
        void nullException_throwsNullValueException() {
            FakeDeleteSpec.Builder builder = FakeDeleteSpec.builder();

            assertThrows(NullValueException.class, () -> builder.exception(null));
        }

        @Test
        void readTimeoutNeverCalled_returnsEmpty() {
            FakeDeleteSpec spec = FakeDeleteSpec.builder().build();

            assertFalse(spec.recordedReadTimeout().isPresent());
        }
    }
}
