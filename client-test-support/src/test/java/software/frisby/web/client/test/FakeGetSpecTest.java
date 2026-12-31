package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.TooManyFieldsException;
import software.frisby.web.client.GetSpec;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;
import software.frisby.web.serial.GenericType;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link FakeGetSpec} records every builder-chain call (including the
 * {@link AbstractFakeSpec}-inherited accessors, exercised fully here since every other
 * {@code Fake*Spec} shares the identical implementation) and resolves its terminal
 * methods to the configured canned response or exception.
 */
class FakeGetSpecTest {
    @Nested
    class BuilderChain {
        @Test
        void path_isRecorded() {
            GetSpec spec = FakeGetSpec.builder().build();

            spec.path("/users/{id}", "id", "42");

            FakeGetSpec fake = assertInstanceOf(FakeGetSpec.class, spec);
            assertEquals("/users/{id}", fake.recordedPath().orElseThrow());
            assertEquals(1, fake.recordedPathParameters().size());
            assertEquals("id", fake.recordedPathParameters().get(0).id());
        }

        @Test
        void path_neverCalled_returnsEmpty() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertFalse(spec.recordedPath().isPresent());
        }

        @Test
        void path_withPathParameterArray_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            spec.path("/a/{x}", PathParameter.of("x", "1"));

            assertEquals(1, spec.recordedPathParameters().size());
        }

        @Test
        void parameter_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            spec.parameter("page", "1");
            spec.parameter("tag", "a", "b");

            assertEquals(1, spec.recordedParameters().get("page").size());
            assertEquals(2, spec.recordedParameters().get("tag").size());
        }

        @Test
        void header_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            spec.header("X-Trace", "abc");
            spec.header("Accept", "a", "b");

            assertEquals(1, spec.recordedHeaders().get("X-Trace").size());
            assertEquals(2, spec.recordedHeaders().get("Accept").size());
        }

        @Test
        void cookie_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();
            HttpCookie cookie = new HttpCookie("session", "abc123");

            spec.cookie(cookie);

            assertEquals(1, spec.recordedCookies().size());
            assertSame(cookie, spec.recordedCookies().get(0));
        }

        @Test
        void security_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();
            SecurityProvider provider = request -> {
            };

            spec.security(provider);

            assertSame(provider, spec.recordedSecurity().orElseThrow());
        }

        @Test
        void security_neverCalled_returnsEmpty() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertFalse(spec.recordedSecurity().isPresent());
        }

        @Test
        void tag_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            spec.tag("team", "payments");

            assertEquals("payments", spec.recordedTags().get("team"));
        }

        @Test
        void readTimeout_isRecorded() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            spec.readTimeout(Duration.ofSeconds(5));

            assertEquals(Duration.ofSeconds(5), spec.recordedReadTimeout().orElseThrow());
        }

        @Test
        void readTimeout_neverCalled_returnsEmpty() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertFalse(spec.recordedReadTimeout().isPresent());
        }

        @Test
        void builderChain_returnsSameInstance() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            GetSpec chained = spec.path("/a").parameter("p", "1").header("h", "1")
                    .cookie(new HttpCookie("c", "v")).tag("k", "v").readTimeout(Duration.ofSeconds(1));

            assertSame(spec, chained);
        }
    }

    @Nested
    class TerminalMethods {
        @Test
        void send_withClassToken_recordsTokenAndReturnsResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            FakeGetSpec spec = FakeGetSpec.builder().response(response).build();

            HttpResponse<String> result = spec.send(String.class);

            assertSame(response, result);
            assertEquals(String.class, spec.recordedResponseType().orElseThrow());
            assertFalse(spec.recordedGenericResponseType().isPresent());
        }

        @Test
        void send_withGenericTypeToken_recordsTokenAndReturnsResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            FakeGetSpec spec = FakeGetSpec.builder().response(response).build();
            GenericType<String> type = new GenericType<>() {
            };

            HttpResponse<String> result = spec.send(type);

            assertSame(response, result);
            assertEquals(type, spec.recordedGenericResponseType().orElseThrow());
            assertFalse(spec.recordedResponseType().isPresent());
        }

        @Test
        void send_nullClassToken_throwsNullValueException() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertThrows(NullValueException.class, () -> spec.send((Class<String>) null));
        }

        @Test
        void send_nullGenericTypeToken_throwsNullValueException() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertThrows(NullValueException.class, () -> spec.send((GenericType<String>) null));
        }

        @Test
        void sendAsync_withClassToken_recordsTokenAndCompletesWithResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            FakeGetSpec spec = FakeGetSpec.builder().response(response).build();

            CompletableFuture<HttpResponse<String>> future = spec.sendAsync(String.class);

            assertSame(response, future.join());
            assertEquals(String.class, spec.recordedResponseType().orElseThrow());
        }

        @Test
        void sendAsync_withGenericTypeToken_recordsTokenAndCompletesWithResponse() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();
            FakeGetSpec spec = FakeGetSpec.builder().response(response).build();
            GenericType<String> type = new GenericType<>() {
            };

            CompletableFuture<HttpResponse<String>> future = spec.sendAsync(type);

            assertSame(response, future.join());
            assertEquals(type, spec.recordedGenericResponseType().orElseThrow());
        }

        @Test
        void exceptionConfigured_sendThrowsException() {
            RuntimeException exception = new IllegalStateException("boom");
            FakeGetSpec spec = FakeGetSpec.builder().exception(exception).build();

            RuntimeException thrown = assertThrows(RuntimeException.class, () -> spec.send(String.class));

            assertSame(exception, thrown);
        }

        @Test
        void unconfigured_sendThrowsUnsupportedOperationException() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertThrows(UnsupportedOperationException.class, () -> spec.send(String.class));
        }
    }

    @Nested
    class Builder {
        @Test
        void bothResponseAndException_throwsTooManyFieldsException() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().build();
            FakeGetSpec.Builder builder = FakeGetSpec.builder()
                    .response(response)
                    .exception(new IllegalStateException("boom"));

            assertThrows(TooManyFieldsException.class, builder::build);
        }

        @Test
        void nullResponse_throwsNullValueException() {
            FakeGetSpec.Builder builder = FakeGetSpec.builder();

            assertThrows(NullValueException.class, () -> builder.response(null));
        }

        @Test
        void nullException_throwsNullValueException() {
            FakeGetSpec.Builder builder = FakeGetSpec.builder();

            assertThrows(NullValueException.class, () -> builder.exception(null));
        }

        @Test
        void neitherConfigured_buildsSuccessfully() {
            FakeGetSpec spec = FakeGetSpec.builder().build();

            assertInstanceOf(GetSpec.class, spec);
        }
    }
}
