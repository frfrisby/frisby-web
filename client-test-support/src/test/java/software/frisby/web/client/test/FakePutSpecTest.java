package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.TooManyFieldsException;
import software.frisby.web.client.ContentCompressor;
import software.frisby.web.client.FormData;
import software.frisby.web.client.FormPart;
import software.frisby.web.client.FormUrlEncoded;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.PutSpec;
import software.frisby.web.client.security.SecurityProvider;
import software.frisby.web.serial.GenericType;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link FakePutSpec} records its builder-chain, body/compression, and
 * response-type configuration, and resolves its terminal methods to the configured
 * canned response or exception. Shared base-accessor recording behavior is already
 * verified in depth by {@link FakeGetSpecTest} and {@link SpecRecorderTest}.
 */
class FakePutSpecTest {
    @Test
    void builderChain_recordsEveryOverride() {
        FakePutSpec spec = FakePutSpec.builder().build();
        SecurityProvider provider = request -> {
        };

        PutSpec chained = spec.path("/initial")
                .path("/items/{id}", "id", "42")
                .path("/items", PathParameter.of("ignored", "1"))
                .parameter("page", "1")
                .parameter("tag", "a", "b")
                .header("X-Trace", "abc")
                .header("Accept", "a", "b")
                .cookie(new HttpCookie("session", "abc123"))
                .security(provider)
                .tag("team", "payments")
                .readTimeout(Duration.ofSeconds(5));

        assertSame(spec, chained);
        assertEquals("/items", spec.recordedPath().orElseThrow());
        assertEquals(Duration.ofSeconds(5), spec.recordedReadTimeout().orElseThrow());
        assertSame(provider, spec.recordedSecurity().orElseThrow());
    }

    @Nested
    class BodyAndCompression {
        @Test
        void body_object_isRecorded() {
            FakePutSpec spec = FakePutSpec.builder().build();
            Object body = new Object();

            spec.body(body);

            assertSame(body, spec.recordedBody().orElseThrow());
            assertFalse(spec.recordedFormDataBody().isPresent());
            assertFalse(spec.recordedFormUrlEncodedBody().isPresent());
        }

        @Test
        void body_formData_isRecorded() {
            FakePutSpec spec = FakePutSpec.builder().build();
            FormData formData = FormData.of(FormPart.text("category", "invoices"));

            spec.body(formData);

            assertSame(formData, spec.recordedFormDataBody().orElseThrow());
        }

        @Test
        void body_formUrlEncoded_isRecorded() {
            FakePutSpec spec = FakePutSpec.builder().build();
            FormUrlEncoded formUrlEncoded = FormUrlEncoded.builder().field("grant_type", "client_credentials").build();

            spec.body(formUrlEncoded);

            assertSame(formUrlEncoded, spec.recordedFormUrlEncodedBody().orElseThrow());
        }

        @Test
        void nullBody_throwsNullValueException() {
            FakePutSpec spec = FakePutSpec.builder().build();

            assertThrows(NullValueException.class, () -> spec.body((Object) null));
        }

        @Test
        void compress_noArg_recordsCompressionRequestedWithNoCustomCompressor() {
            FakePutSpec spec = FakePutSpec.builder().build();

            spec.compress();

            assertTrue(spec.recordedCompressionRequested());
            assertFalse(spec.recordedContentCompressor().isPresent());
        }

        @Test
        void compress_withCompressor_recordsBoth() {
            FakePutSpec spec = FakePutSpec.builder().build();
            ContentCompressor compressor = ContentCompressor.of("br", body -> body);

            spec.compress(compressor);

            assertTrue(spec.recordedCompressionRequested());
            assertSame(compressor, spec.recordedContentCompressor().orElseThrow());
        }

        @Test
        void compress_neverCalled_recordedCompressionRequestedIsFalse() {
            FakePutSpec spec = FakePutSpec.builder().build();

            assertFalse(spec.recordedCompressionRequested());
        }

        @Test
        void nullCompressor_throwsNullValueException() {
            FakePutSpec spec = FakePutSpec.builder().build();

            assertThrows(NullValueException.class, () -> spec.compress(null));
        }
    }

    @Nested
    class TerminalMethods {
        @Test
        void send_noArgs_returnsResponse() {
            HttpResponse<Void> response = FakeHttpResponse.<Void>builder().build();
            FakePutSpec spec = FakePutSpec.builder().response(response).build();

            assertSame(response, spec.send());
        }

        @Test
        void send_withClassToken_recordsTokenAndReturnsResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hi").build();
            FakePutSpec spec = FakePutSpec.builder().response(response).build();

            assertSame(response, spec.send(String.class));
            assertEquals(String.class, spec.recordedResponseType().orElseThrow());
        }

        @Test
        void send_withGenericTypeToken_recordsTokenAndReturnsResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hi").build();
            FakePutSpec spec = FakePutSpec.builder().response(response).build();
            GenericType<String> type = new GenericType<>() {
            };

            assertSame(response, spec.send(type));
            assertEquals(type, spec.recordedGenericResponseType().orElseThrow());
        }

        @Test
        void sendAsync_noArgs_completesWithResponse() {
            HttpResponse<Void> response = FakeHttpResponse.<Void>builder().build();
            FakePutSpec spec = FakePutSpec.builder().response(response).build();

            CompletableFuture<HttpResponse<Void>> future = spec.sendAsync();

            assertSame(response, future.join());
        }

        @Test
        void sendAsync_withClassToken_recordsTokenAndCompletesWithResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hi").build();
            FakePutSpec spec = FakePutSpec.builder().response(response).build();

            CompletableFuture<HttpResponse<String>> future = spec.sendAsync(String.class);

            assertSame(response, future.join());
            assertEquals(String.class, spec.recordedResponseType().orElseThrow());
        }

        @Test
        void sendAsync_withGenericTypeToken_recordsTokenAndCompletesWithResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hi").build();
            FakePutSpec spec = FakePutSpec.builder().response(response).build();
            GenericType<String> type = new GenericType<>() {
            };

            CompletableFuture<HttpResponse<String>> future = spec.sendAsync(type);

            assertSame(response, future.join());
            assertEquals(type, spec.recordedGenericResponseType().orElseThrow());
        }

        @Test
        void exceptionConfigured_sendThrowsException() {
            RuntimeException exception = new IllegalStateException("boom");
            FakePutSpec spec = FakePutSpec.builder().exception(exception).build();

            assertSame(exception, assertThrows(RuntimeException.class, spec::send));
        }

        @Test
        void unconfigured_sendThrowsUnsupportedOperationException() {
            FakePutSpec spec = FakePutSpec.builder().build();

            assertThrows(UnsupportedOperationException.class, spec::send);
        }
    }

    @Nested
    class Builder {
        @Test
        void bothResponseAndException_throwsTooManyFieldsException() {
            HttpResponse<Void> response = FakeHttpResponse.<Void>builder().build();
            FakePutSpec.Builder builder = FakePutSpec.builder()
                    .response(response)
                    .exception(new IllegalStateException("boom"));

            assertThrows(TooManyFieldsException.class, builder::build);
        }

        @Test
        void nullResponse_throwsNullValueException() {
            FakePutSpec.Builder builder = FakePutSpec.builder();

            assertThrows(NullValueException.class, () -> builder.response(null));
        }

        @Test
        void nullException_throwsNullValueException() {
            FakePutSpec.Builder builder = FakePutSpec.builder();

            assertThrows(NullValueException.class, () -> builder.exception(null));
        }
    }
}
