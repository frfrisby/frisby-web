package software.frisby.web.client.event;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.BlankValueException;
import software.frisby.core.validation.NullMapKeyException;
import software.frisby.core.validation.NullMapValueException;
import software.frisby.core.validation.NullValueException;
import software.frisby.core.validation.NumericValueOutsideRangeException;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

class RequestFailedEventTest {
    private static final URI TEST_URI = URI.create("https://api.example.com/orders/42");
    private static final Duration LATENCY = Duration.ofMillis(150);
    private static final RuntimeException CAUSE = new RuntimeException("timeout");

    // -------------------------------------------------------------------------
    // Compact constructor validation
    // -------------------------------------------------------------------------

    @Nested
    class Validation {
        @Test
        void nullMethod_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            null, TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), Map.of()
                    )
            );
        }

        @Test
        void blankMethod_throwsException() {
            assertThrows(
                    BlankValueException.class,
                    () -> new RequestFailedEvent(
                            "  ", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), Map.of()
                    )
            );
        }

        @Test
        void nullUri_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", null, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), Map.of()
                    )
            );
        }

        @Test
        void nullStatusCode_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, null, LATENCY, CAUSE, OptionalInt.empty(), Map.of()
                    )
            );
        }

        @Test
        void nullLatency_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), null, CAUSE, OptionalInt.empty(), Map.of()
                    )
            );
        }

        @Test
        void nullCause_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, null, OptionalInt.empty(), Map.of()
                    )
            );
        }

        @Test
        void nullRetryAttempt_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, null, Map.of()
                    )
            );
        }

        @Test
        void retryAttemptZero_throwsException() {
            assertThrows(
                    NumericValueOutsideRangeException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.of(0), Map.of()
                    )
            );
        }

        @Test
        void retryAttemptNegative_throwsException() {
            assertThrows(
                    NumericValueOutsideRangeException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.of(-1), Map.of()
                    )
            );
        }

        @Test
        void nullTags_throwsException() {
            assertThrows(
                    NullValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), null
                    )
            );
        }

        @Test
        void tagsWithNullKey_throwsNullMapKeyException() {
            Map<String, String> tags = new LinkedHashMap<>();
            tags.put(null, "ListUsers");

            assertThrows(
                    NullMapKeyException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), tags
                    )
            );
        }

        @Test
        void tagsWithNullValue_throwsNullMapValueException() {
            Map<String, String> tags = new LinkedHashMap<>();
            tags.put("operation", null);

            assertThrows(
                    NullMapValueException.class,
                    () -> new RequestFailedEvent(
                            "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), tags
                    )
            );
        }
    }

    // -------------------------------------------------------------------------
    // tags()
    // -------------------------------------------------------------------------

    @Nested
    class Tags {
        @Test
        void sixArgConstructor_tags_isEmpty() {
            RequestFailedEvent event = new RequestFailedEvent(
                    "GET", TEST_URI, OptionalInt.empty(), LATENCY, CAUSE, OptionalInt.empty(), Map.of()
            );

            assertEquals(Map.of(), event.tags());
        }

        @Test
        void transportFailureFourArgFactory_tags_isEmpty() {
            assertEquals(Map.of(), RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of()).tags());
        }

        @Test
        void transportFailureFiveArgFactory_tags_returnsSuppliedTags() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure(
                    "GET", TEST_URI, LATENCY, CAUSE, Map.of("operation", "ListUsers")
            );

            assertEquals(Map.of("operation", "ListUsers"), event.tags());
        }

        @Test
        void httpFailureFiveArgFactory_tags_isEmpty() {
            assertEquals(Map.of(), RequestFailedEvent.httpFailure("POST", TEST_URI, 422, LATENCY, CAUSE, Map.of()).tags());
        }

        @Test
        void httpFailureSixArgFactory_tags_returnsSuppliedTags() {
            RequestFailedEvent event = RequestFailedEvent.httpFailure(
                    "POST", TEST_URI, 422, LATENCY, CAUSE, Map.of("operation", "ListUsers")
            );

            assertEquals(Map.of("operation", "ListUsers"), event.tags());
        }

        @Test
        void withRetryAttempt_preservesTags() {
            RequestFailedEvent base = RequestFailedEvent.httpFailure(
                    "POST", TEST_URI, 422, LATENCY, CAUSE, Map.of("operation", "ListUsers")
            );

            assertEquals(Map.of("operation", "ListUsers"), base.withRetryAttempt(2).tags());
        }

        @Test
        void tags_returnsUnmodifiableMap() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure(
                    "GET", TEST_URI, LATENCY, CAUSE, Map.of("operation", "ListUsers")
            );

            assertThrows(UnsupportedOperationException.class, () -> event.tags().put("team", "Acme"));
        }
    }

    // -------------------------------------------------------------------------
    // transportFailure factory
    // -------------------------------------------------------------------------

    @Nested
    class TransportFailure {
        @Test
        void factory_setsAllFields() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertEquals("GET", event.method());
            assertEquals(TEST_URI, event.uri());
            assertEquals(LATENCY, event.latency());
            assertEquals(CAUSE, event.cause());
        }

        @Test
        void factory_statusCodeIsEmpty() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertTrue(event.statusCode().isEmpty());
        }

        @Test
        void factory_retryAttemptIsEmpty() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertTrue(event.retryAttempt().isEmpty());
        }

        @Test
        void toString_containsMethodAndUri() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());
            String s = event.toString();

            assertTrue(s.contains("GET"));
            assertTrue(s.contains(TEST_URI.toString()));
        }

        @Test
        void toString_containsLatencyAndCauseSimpleName() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());
            String s = event.toString();

            assertTrue(s.contains("150ms"));
            assertTrue(s.contains("RuntimeException"));
        }

        @Test
        void toString_doesNotContainArrow() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertFalse(event.toString().contains("→"));
        }
    }

    // -------------------------------------------------------------------------
    // httpFailure factory
    // -------------------------------------------------------------------------

    @Nested
    class HttpFailure {
        @Test
        void factory_setsAllFields() {
            RequestFailedEvent event = RequestFailedEvent.httpFailure("POST", TEST_URI, 422, LATENCY, CAUSE, Map.of());

            assertEquals("POST", event.method());
            assertEquals(TEST_URI, event.uri());
            assertEquals(LATENCY, event.latency());
            assertEquals(CAUSE, event.cause());
        }

        @Test
        void factory_statusCodeIsPresent() {
            RequestFailedEvent event = RequestFailedEvent.httpFailure("POST", TEST_URI, 422, LATENCY, CAUSE, Map.of());

            assertTrue(event.statusCode().isPresent());
            assertEquals(422, event.statusCode().getAsInt());
        }

        @Test
        void factory_retryAttemptIsEmpty() {
            RequestFailedEvent event = RequestFailedEvent.httpFailure("POST", TEST_URI, 422, LATENCY, CAUSE, Map.of());

            assertTrue(event.retryAttempt().isEmpty());
        }

        @Test
        void toString_containsStatusCode() {
            RequestFailedEvent event = RequestFailedEvent.httpFailure("POST", TEST_URI, 404, LATENCY, CAUSE, Map.of());
            String s = event.toString();

            assertTrue(s.contains("404"));
            assertTrue(s.contains("→"));
        }
    }

    // -------------------------------------------------------------------------
    // withRetryAttempt
    // -------------------------------------------------------------------------

    @Nested
    class WithRetryAttempt {
        @Test
        void setsRetryAttemptOnCopy() {
            RequestFailedEvent base = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());
            RequestFailedEvent withAttempt = base.withRetryAttempt(2);

            assertTrue(withAttempt.retryAttempt().isPresent());
            assertEquals(2, withAttempt.retryAttempt().getAsInt());
        }

        @Test
        void doesNotMutateOriginal() {
            RequestFailedEvent base = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());
            base.withRetryAttempt(1);

            assertTrue(base.retryAttempt().isEmpty());
        }

        @Test
        void preservesAllOtherFields() {
            RequestFailedEvent base = RequestFailedEvent.httpFailure("DELETE", TEST_URI, 503, LATENCY, CAUSE, Map.of());
            RequestFailedEvent withAttempt = base.withRetryAttempt(3);

            assertEquals(base.method(), withAttempt.method());
            assertEquals(base.uri(), withAttempt.uri());
            assertEquals(base.statusCode(), withAttempt.statusCode());
            assertEquals(base.latency(), withAttempt.latency());
            assertEquals(base.cause(), withAttempt.cause());
        }

        @Test
        void zeroAttempt_throwsException() {
            RequestFailedEvent base = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertThrows(
                    NumericValueOutsideRangeException.class,
                    () -> base.withRetryAttempt(0)
            );
        }

        @Test
        void toString_includesAttemptNumber() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of())
                    .withRetryAttempt(2);

            assertTrue(event.toString().contains("attempt 2"));
        }

        @Test
        void toString_withoutRetryAttempt_doesNotContainAttempt() {
            RequestFailedEvent event = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertFalse(event.toString().contains("attempt"));
        }
    }

    // -------------------------------------------------------------------------
    // record equality
    // -------------------------------------------------------------------------

    @Nested
    class RecordEquality {
        @Test
        void twoTransportFailureEventsWithSameFields_areEqual() {
            RequestFailedEvent a = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());
            RequestFailedEvent b = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of());

            assertEquals(a, b);
            assertEquals(a.hashCode(), b.hashCode());
        }

        @Test
        void twoHttpFailureEventsWithSameFields_areEqual() {
            RequestFailedEvent a = RequestFailedEvent.httpFailure("DELETE", TEST_URI, 404, LATENCY, CAUSE, Map.of());
            RequestFailedEvent b = RequestFailedEvent.httpFailure("DELETE", TEST_URI, 404, LATENCY, CAUSE, Map.of());

            assertEquals(a, b);
        }

        @Test
        void eventsWithDifferentRetryAttempt_areNotEqual() {
            RequestFailedEvent a = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of())
                    .withRetryAttempt(1);
            RequestFailedEvent b = RequestFailedEvent.transportFailure("GET", TEST_URI, LATENCY, CAUSE, Map.of())
                    .withRetryAttempt(2);

            assertNotEquals(a, b);
        }
    }
}

