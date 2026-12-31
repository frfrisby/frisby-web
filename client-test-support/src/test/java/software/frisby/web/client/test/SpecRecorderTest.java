package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.BlankValueException;
import software.frisby.core.validation.MissingElementsException;
import software.frisby.core.validation.NullElementException;
import software.frisby.core.validation.NullValueException;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link SpecRecorder} records every builder-chain call and applies the same
 * validation the real {@code *Spec} interfaces document for each method.
 */
class SpecRecorderTest {
    @Nested
    class Path {
        @Test
        void simplePath_recordsPathAndClearsParameters() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordPath("/users");

            assertEquals("/users", recorder.recordedPathTemplate());
            assertTrue(recorder.recordedPathParameters().isEmpty());
        }

        @Test
        void nullPath_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordPath(null));
        }

        @Test
        void blankPath_throwsBlankValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(BlankValueException.class, () -> recorder.recordPath(" "));
        }

        @Test
        void singleParameterPath_recordsPathParameter() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordPath("/users/{id}", "id", "42");

            assertEquals("/users/{id}", recorder.recordedPathTemplate());
            List<PathParameter> parameters = recorder.recordedPathParameters();
            assertEquals(1, parameters.size());
            assertEquals("id", parameters.get(0).id());
            assertEquals("42", parameters.get(0).value());
        }

        @Test
        void singleParameterPath_nullParameterId_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(
                    NullValueException.class,
                    () -> recorder.recordPath("/users/{id}", null, "42")
            );
        }

        @Test
        void singleParameterPath_blankParameterValue_throwsBlankValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(
                    BlankValueException.class,
                    () -> recorder.recordPath("/users/{id}", "id", " ")
            );
        }

        @Test
        void varargsPath_recordsPathParameters() {
            SpecRecorder recorder = new SpecRecorder();
            PathParameter[] params = {PathParameter.of("id", "42"), PathParameter.of("group", "admins")};

            recorder.recordPath("/groups/{group}/users/{id}", params);

            assertEquals("/groups/{group}/users/{id}", recorder.recordedPathTemplate());
            assertEquals(List.of(params), recorder.recordedPathParameters());
        }

        @Test
        void varargsPath_nullArray_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(
                    NullValueException.class,
                    () -> recorder.recordPath("/users", (PathParameter[]) null)
            );
        }
    }

    @Nested
    class Parameter {
        @Test
        void singleValue_recordsParameter() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordParameter("page", "1");

            assertEquals(Map.of("page", List.of("1")), recorder.recordedParameters());
        }

        @Test
        void singleValue_accumulatesAcrossCalls() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordParameter("tag", "a");
            recorder.recordParameter("tag", "b");

            assertEquals(Map.of("tag", List.of("a", "b")), recorder.recordedParameters());
        }

        @Test
        void singleValue_nullName_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordParameter(null, "1"));
        }

        @Test
        void singleValue_blankValue_throwsBlankValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(BlankValueException.class, () -> recorder.recordParameter("page", " "));
        }

        @Test
        void multiValue_recordsEachValue() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordParameter("tag", "a", "b");

            assertEquals(Map.of("tag", List.of("a", "b")), recorder.recordedParameters());
        }

        @Test
        void multiValue_emptyArray_throwsMissingElementsException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(MissingElementsException.class, () -> recorder.recordParameter("tag"));
        }

        @Test
        void multiValue_nullElement_throwsNullElementException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(
                    NullElementException.class,
                    () -> recorder.recordParameter("tag", "a", null)
            );
        }
    }

    @Nested
    class Header {
        @Test
        void singleValue_recordsHeader() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordHeader("X-Trace", "abc");

            assertEquals(Map.of("X-Trace", List.of("abc")), recorder.recordedHeaders());
        }

        @Test
        void singleValue_nullValue_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordHeader("X-Trace", (String) null));
        }

        @Test
        void multiValue_recordsEachValue() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordHeader("Accept", "application/json", "text/plain");

            assertEquals(Map.of("Accept", List.of("application/json", "text/plain")), recorder.recordedHeaders());
        }
    }

    @Nested
    class Cookie {
        @Test
        void recordsCookie() {
            SpecRecorder recorder = new SpecRecorder();
            HttpCookie cookie = new HttpCookie("session", "abc123");

            recorder.recordCookie(cookie);

            assertEquals(List.of(cookie), recorder.recordedCookies());
        }

        @Test
        void nullCookie_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordCookie(null));
        }
    }

    @Nested
    class Security {
        @Test
        void recordsProvider() {
            SpecRecorder recorder = new SpecRecorder();
            SecurityProvider provider = request -> {
            };

            recorder.recordSecurity(provider);

            assertEquals(provider, recorder.recordedSecurity().orElseThrow());
        }

        @Test
        void neverCalled_returnsEmpty() {
            SpecRecorder recorder = new SpecRecorder();

            assertFalse(recorder.recordedSecurity().isPresent());
        }

        @Test
        void nullProvider_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordSecurity(null));
        }
    }

    @Nested
    class Tag {
        @Test
        void recordsTag() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordTag("team", "payments");

            assertEquals(Map.of("team", "payments"), recorder.recordedTags());
        }

        @Test
        void nullKey_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordTag(null, "payments"));
        }

        @Test
        void blankValue_throwsBlankValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(BlankValueException.class, () -> recorder.recordTag("team", " "));
        }
    }

    @Nested
    class Timeout {
        @Test
        void recordsTimeout() {
            SpecRecorder recorder = new SpecRecorder();

            recorder.recordTimeout(Duration.ofSeconds(5));

            assertEquals(Duration.ofSeconds(5), recorder.recordedTimeout().orElseThrow());
        }

        @Test
        void neverCalled_returnsEmpty() {
            SpecRecorder recorder = new SpecRecorder();

            assertFalse(recorder.recordedTimeout().isPresent());
        }

        @Test
        void nullTimeout_throwsNullValueException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(NullValueException.class, () -> recorder.recordTimeout(null));
        }

        @Test
        void negativeTimeout_throwsDurationOutsideRangeException() {
            SpecRecorder recorder = new SpecRecorder();

            assertThrows(
                    software.frisby.core.validation.DurationOutsideRangeException.class,
                    () -> recorder.recordTimeout(Duration.ofSeconds(-1))
            );
        }
    }
}
