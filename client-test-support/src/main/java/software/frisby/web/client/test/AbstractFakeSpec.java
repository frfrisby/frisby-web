package software.frisby.web.client.test;

import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Package-private base providing the {@code recorded*} accessors shared verbatim by
 * every {@code Fake*Spec} — the subset of {@link SpecRecorder}'s recordings that are
 * identical across all seven HTTP verbs. Not part of the public API: every concrete
 * {@code Fake*Spec} is {@code public final}, so this class is purely an internal
 * deduplication detail, invisible to consumers beyond the inherited accessor methods
 * appearing on each spec's own Javadoc page.
 * <p>
 * Deliberately excludes the per-call timeout accessor, since its name legitimately
 * differs by verb ({@code recordedReadTimeout()} vs. {@code recordedIdleTimeout()}
 * for {@link FakeDownloadSpec}), and excludes anything related to the terminal
 * response/exception result, which varies in shape per verb.
 */
abstract class AbstractFakeSpec {
    final SpecRecorder recorder;

    AbstractFakeSpec() {
        this.recorder = new SpecRecorder();
    }

    /**
     * Returns the URI path template recorded by whichever {@code path(...)} overload
     * was last called.
     *
     * @return The recorded path template, or empty if {@code path(...)} was never
     * called.
     */
    public Optional<String> recordedPath() {
        return Optional.ofNullable(recorder.recordedPathTemplate());
    }

    /**
     * Returns the path placeholder substitutions recorded by whichever
     * {@code path(...)} overload was last called.
     *
     * @return The recorded path parameters; empty if none were recorded.
     */
    public List<PathParameter> recordedPathParameters() {
        return recorder.recordedPathParameters();
    }

    /**
     * Returns the query parameters recorded across every {@code parameter(...)} call.
     *
     * @return The recorded parameters, keyed by name; empty if none were recorded.
     */
    public Map<String, List<String>> recordedParameters() {
        return recorder.recordedParameters();
    }

    /**
     * Returns the request headers recorded across every {@code header(...)} call.
     *
     * @return The recorded headers, keyed by name; empty if none were recorded.
     */
    public Map<String, List<String>> recordedHeaders() {
        return recorder.recordedHeaders();
    }

    /**
     * Returns the cookies recorded across every {@code cookie(...)} call.
     *
     * @return The recorded cookies; empty if none were recorded.
     */
    public List<HttpCookie> recordedCookies() {
        return recorder.recordedCookies();
    }

    /**
     * Returns the security provider recorded by {@code security(...)}.
     *
     * @return The recorded security provider, or empty if never called.
     */
    public Optional<SecurityProvider> recordedSecurity() {
        return recorder.recordedSecurity();
    }

    /**
     * Returns the tags recorded across every {@code tag(...)} call.
     *
     * @return The recorded tags, keyed by tag key; empty if none were recorded.
     */
    public Map<String, String> recordedTags() {
        return recorder.recordedTags();
    }
}
