package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.TooManyFieldsException;
import software.frisby.web.client.SseSpec;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;

import java.io.InputStream;
import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies {@link FakeSseSpec} resolves {@link SseSpec#stream()}/{@link
 * SseSpec#streamAsync()} to the configured canned response or exception, and
 * exercises its builder-chain overrides. Shared recording behavior is already
 * verified in depth by {@link FakeGetSpecTest} and {@link SpecRecorderTest}.
 */
class FakeSseSpecTest {
    @Test
    void builderChain_recordsEveryOverride() {
        FakeSseSpec spec = FakeSseSpec.builder().build();
        SecurityProvider provider = request -> {
        };

        SseSpec chained = spec.path("/initial")
                .path("/events/{id}", "id", "42")
                .path("/events", PathParameter.of("ignored", "1"))
                .parameter("page", "1")
                .parameter("tag", "a", "b")
                .header("X-Trace", "abc")
                .header("Accept", "a", "b")
                .cookie(new HttpCookie("session", "abc123"))
                .security(provider)
                .tag("team", "payments")
                .idleTimeout(Duration.ofSeconds(30));

        assertSame(spec, chained);
        assertEquals("/events", spec.recordedPath().orElseThrow());
        assertEquals(Duration.ofSeconds(30), spec.recordedIdleTimeout().orElseThrow());
        assertSame(provider, spec.recordedSecurity().orElseThrow());
    }


    @Nested
    class TerminalMethods {
        @Test
        void responseConfigured_streamReturnsResponse() {
            HttpResponse<InputStream> response = FakeHttpResponse.<InputStream>builder()
                    .body(InputStream.nullInputStream())
                    .build();
            FakeSseSpec spec = FakeSseSpec.builder().response(response).build();

            assertSame(response, spec.stream());
        }

        @Test
        void responseConfigured_streamAsyncCompletesWithResponse() {
            HttpResponse<InputStream> response = FakeHttpResponse.<InputStream>builder()
                    .body(InputStream.nullInputStream())
                    .build();
            FakeSseSpec spec = FakeSseSpec.builder().response(response).build();

            CompletableFuture<HttpResponse<InputStream>> future = spec.streamAsync();

            assertSame(response, future.join());
        }

        @Test
        void exceptionConfigured_streamThrowsException() {
            RuntimeException exception = new IllegalStateException("boom");
            FakeSseSpec spec = FakeSseSpec.builder().exception(exception).build();

            assertSame(exception, assertThrows(RuntimeException.class, spec::stream));
        }

        @Test
        void unconfigured_streamThrowsUnsupportedOperationException() {
            FakeSseSpec spec = FakeSseSpec.builder().build();

            assertThrows(UnsupportedOperationException.class, spec::stream);
        }
    }

    @Nested
    class Builder {
        @Test
        void bothResponseAndException_throwsTooManyFieldsException() {
            HttpResponse<InputStream> response = FakeHttpResponse.<InputStream>builder().build();
            FakeSseSpec.Builder builder = FakeSseSpec.builder()
                    .response(response)
                    .exception(new IllegalStateException("boom"));

            assertThrows(TooManyFieldsException.class, builder::build);
        }

        @Test
        void nullResponse_throwsNullValueException() {
            FakeSseSpec.Builder builder = FakeSseSpec.builder();

            assertThrows(NullValueException.class, () -> builder.response(null));
        }

        @Test
        void nullException_throwsNullValueException() {
            FakeSseSpec.Builder builder = FakeSseSpec.builder();

            assertThrows(NullValueException.class, () -> builder.exception(null));
        }

        @Test
        void idleTimeoutNeverCalled_returnsEmpty() {
            FakeSseSpec spec = FakeSseSpec.builder().build();

            assertFalse(spec.recordedIdleTimeout().isPresent());
        }
    }
}
