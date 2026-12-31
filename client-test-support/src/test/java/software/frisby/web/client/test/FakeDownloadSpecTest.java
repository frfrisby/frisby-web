package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.TooManyFieldsException;
import software.frisby.web.client.DownloadSpec;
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
 * Verifies {@link FakeDownloadSpec} resolves {@link DownloadSpec#stream()}/{@link
 * DownloadSpec#streamAsync()} to the configured canned response or exception, and
 * exercises its builder-chain overrides. Shared recording behavior is already
 * verified in depth by {@link FakeGetSpecTest} and {@link SpecRecorderTest}.
 */
class FakeDownloadSpecTest {
    @Test
    void builderChain_recordsEveryOverride() {
        FakeDownloadSpec spec = FakeDownloadSpec.builder().build();
        SecurityProvider provider = request -> {
        };

        DownloadSpec chained = spec.path("/initial")
                .path("/files/{id}", "id", "42")
                .path("/files", PathParameter.of("ignored", "1"))
                .parameter("page", "1")
                .parameter("tag", "a", "b")
                .header("X-Trace", "abc")
                .header("Accept", "a", "b")
                .cookie(new HttpCookie("session", "abc123"))
                .security(provider)
                .tag("team", "payments")
                .idleTimeout(Duration.ofSeconds(30));

        assertSame(spec, chained);
        assertEquals("/files", spec.recordedPath().orElseThrow());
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
            FakeDownloadSpec spec = FakeDownloadSpec.builder().response(response).build();

            assertSame(response, spec.stream());
        }

        @Test
        void responseConfigured_streamAsyncCompletesWithResponse() {
            HttpResponse<InputStream> response = FakeHttpResponse.<InputStream>builder()
                    .body(InputStream.nullInputStream())
                    .build();
            FakeDownloadSpec spec = FakeDownloadSpec.builder().response(response).build();

            CompletableFuture<HttpResponse<InputStream>> future = spec.streamAsync();

            assertSame(response, future.join());
        }

        @Test
        void exceptionConfigured_streamThrowsException() {
            RuntimeException exception = new IllegalStateException("boom");
            FakeDownloadSpec spec = FakeDownloadSpec.builder().exception(exception).build();

            assertSame(exception, assertThrows(RuntimeException.class, spec::stream));
        }

        @Test
        void unconfigured_streamThrowsUnsupportedOperationException() {
            FakeDownloadSpec spec = FakeDownloadSpec.builder().build();

            assertThrows(UnsupportedOperationException.class, spec::stream);
        }
    }

    @Nested
    class Builder {
        @Test
        void bothResponseAndException_throwsTooManyFieldsException() {
            HttpResponse<InputStream> response = FakeHttpResponse.<InputStream>builder().build();
            FakeDownloadSpec.Builder builder = FakeDownloadSpec.builder()
                    .response(response)
                    .exception(new IllegalStateException("boom"));

            assertThrows(TooManyFieldsException.class, builder::build);
        }

        @Test
        void nullResponse_throwsNullValueException() {
            FakeDownloadSpec.Builder builder = FakeDownloadSpec.builder();

            assertThrows(NullValueException.class, () -> builder.response(null));
        }

        @Test
        void nullException_throwsNullValueException() {
            FakeDownloadSpec.Builder builder = FakeDownloadSpec.builder();

            assertThrows(NullValueException.class, () -> builder.exception(null));
        }

        @Test
        void idleTimeoutNeverCalled_returnsEmpty() {
            FakeDownloadSpec spec = FakeDownloadSpec.builder().build();

            assertFalse(spec.recordedIdleTimeout().isPresent());
        }
    }
}
