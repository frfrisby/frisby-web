package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.BlankValueException;
import software.frisby.core.validation.MissingElementsException;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.NumericValueOutsideRangeException;

import java.lang.reflect.Proxy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import javax.net.ssl.SSLSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link FakeHttpResponse}'s defaults, overrides, and builder-method
 * validation against the {@link HttpResponse} contract it implements.
 */
class FakeHttpResponseTest {
    @Nested
    class Defaults {
        @Test
        void unconfigured_usesDefaults() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().build();

            assertEquals(200, response.statusCode());
            assertNull(response.body());
            assertNull(response.uri());
            assertNull(response.request());
            assertEquals(HttpClient.Version.HTTP_1_1, response.version());
            assertTrue(response.headers().map().isEmpty());
            assertFalse(response.previousResponse().isPresent());
            assertFalse(response.sslSession().isPresent());
        }
    }

    @Nested
    class Overrides {
        @Test
        void statusCode_isReflected() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().statusCode(404).build();

            assertEquals(404, response.statusCode());
        }

        @Test
        void statusCode_belowMin_throwsNumericValueOutsideRangeException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NumericValueOutsideRangeException.class, () -> builder.statusCode(99));
        }

        @Test
        void statusCode_aboveMax_throwsNumericValueOutsideRangeException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NumericValueOutsideRangeException.class, () -> builder.statusCode(600));
        }

        @Test
        void body_isReflected() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder().body("hello").build();

            assertEquals("hello", response.body());
        }

        @Test
        void singleHeaderValue_isReflected() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder()
                    .header("Location", "/users/42")
                    .build();

            assertEquals("/users/42", response.headers().firstValue("Location").orElseThrow());
        }

        @Test
        void singleHeaderValue_nullName_throwsNullValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NullValueException.class, () -> builder.header(null, "value"));
        }

        @Test
        void singleHeaderValue_blankValue_throwsBlankValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(BlankValueException.class, () -> builder.header("name", " "));
        }

        @Test
        void multiHeaderValue_isReflected() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder()
                    .header("Set-Cookie", "a=1", "b=2")
                    .build();

            assertEquals(2, response.headers().allValues("Set-Cookie").size());
        }

        @Test
        void multiHeaderValue_emptyArray_throwsMissingElementsException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(MissingElementsException.class, () -> builder.header("Set-Cookie"));
        }

        @Test
        void uri_isReflected() {
            URI uri = URI.create("https://example.com/users/42");
            HttpResponse<String> response = FakeHttpResponse.<String>builder().uri(uri).build();

            assertSame(uri, response.uri());
        }

        @Test
        void uri_null_throwsNullValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NullValueException.class, () -> builder.uri(null));
        }

        @Test
        void version_isReflected() {
            HttpResponse<String> response = FakeHttpResponse.<String>builder()
                    .version(HttpClient.Version.HTTP_2)
                    .build();

            assertEquals(HttpClient.Version.HTTP_2, response.version());
        }

        @Test
        void version_null_throwsNullValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NullValueException.class, () -> builder.version(null));
        }

        @Test
        void request_isReflected() {
            HttpRequest request = new MinimalHttpRequest();
            HttpResponse<String> response = FakeHttpResponse.<String>builder().request(request).build();

            assertSame(request, response.request());
        }

        @Test
        void request_null_throwsNullValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NullValueException.class, () -> builder.request(null));
        }

        @Test
        void previousResponse_isReflected() {
            HttpResponse<String> previous = FakeHttpResponse.<String>builder().statusCode(301).build();
            HttpResponse<String> response = FakeHttpResponse.<String>builder()
                    .previousResponse(previous)
                    .build();

            assertSame(previous, response.previousResponse().orElseThrow());
        }

        @Test
        void previousResponse_null_throwsNullValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NullValueException.class, () -> builder.previousResponse(null));
        }

        @Test
        void sslSession_null_throwsNullValueException() {
            FakeHttpResponse.Builder<String> builder = FakeHttpResponse.builder();

            assertThrows(NullValueException.class, () -> builder.sslSession(null));
        }

        @Test
        void sslSession_isReflected() {
            SSLSession sslSession = (SSLSession) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{SSLSession.class},
                    (proxy, method, args) -> null);
            HttpResponse<String> response = FakeHttpResponse.<String>builder()
                    .body("hello")
                    .sslSession(sslSession)
                    .build();

            assertSame(sslSession, response.sslSession().orElseThrow());
        }
    }

    /**
     * A minimal, directly-subclassed {@link HttpRequest}, avoiding the real JDK
     * {@code HttpClient}'s own implementation (built via {@code HttpRequest.newBuilder()})
     * so constructing one in a test does not trigger loading JDK-internal
     * {@code jdk.internal.net.http} classes.
     */
    private static final class MinimalHttpRequest extends HttpRequest {
        @Override
        public Optional<HttpRequest.BodyPublisher> bodyPublisher() {
            return Optional.empty();
        }

        @Override
        public String method() {
            return "GET";
        }

        @Override
        public Optional<Duration> timeout() {
            return Optional.empty();
        }

        @Override
        public boolean expectContinue() {
            return false;
        }

        @Override
        public URI uri() {
            return URI.create("https://example.com");
        }

        @Override
        public Optional<HttpClient.Version> version() {
            return Optional.empty();
        }

        @Override
        public HttpHeaders headers() {
            return HttpHeaders.of(Map.of(), (name, value) -> true);
        }
    }
}
