package software.frisby.web.client.test;

import software.frisby.core.validation.Durations;
import software.frisby.core.validation.Strings;
import software.frisby.core.validation.StringSequences;
import software.frisby.core.validation.Values;
import software.frisby.web.client.PathParameter;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Records the builder-chain calls common to every {@code *Spec} fake (path, parameters,
 * headers, cookies, security, tags, and a per-call timeout override), so each
 * {@code Fake*Spec} only has to implement what is unique to it (body, compression).
 * <p>
 * Validates each call the same way the real {@code *Spec} interfaces document for that
 * method — same exception types for null/blank arguments — so generated code that
 * mishandles a validation exception behaves identically against a fake or a real
 * {@link software.frisby.web.client.Client}. Two exceptions, both out of scope for a
 * fake that must not replicate {@code client}'s internal wire-format/URI-resolution
 * logic:
 * <ul>
 *   <li>{@code path(path, parameterId, parameterValue)} does not verify that
 *       {@code parameterId} corresponds to a placeholder actually present in
 *       {@code path} — the real client's {@code UriSyntaxException} for a mismatched
 *       placeholder is not reproduced.</li>
 *   <li>{@code header(...)} does not reject client-managed header names (e.g.
 *       {@code Content-Type}) the way the real client does — it records whatever
 *       header name/value pairs it is given.</li>
 * </ul>
 */
final class SpecRecorder {
    private static final String PATH_ARGUMENT_NAME = "path";
    private static final String PARAMETER_ID_ARGUMENT_NAME = "parameterId";
    private static final String PARAMETER_VALUE_ARGUMENT_NAME = "parameterValue";
    private static final String PARAMETERS_ARGUMENT_NAME = "parameters";
    private static final String NAME_ARGUMENT_NAME = "name";
    private static final String VALUE_ARGUMENT_NAME = "value";
    private static final String VALUES_ARGUMENT_NAME = "values";
    private static final String COOKIE_ARGUMENT_NAME = "cookie";
    private static final String PROVIDER_ARGUMENT_NAME = "provider";
    private static final String KEY_ARGUMENT_NAME = "key";
    private static final String TIMEOUT_ARGUMENT_NAME = "timeout";

    private final Map<String, List<String>> parameters;
    private final Map<String, List<String>> headers;
    private final List<HttpCookie> cookies;
    private final Map<String, String> tags;
    private String pathTemplate;
    private List<PathParameter> pathParameters;
    private SecurityProvider security;
    private Duration timeout;

    SpecRecorder() {
        this.parameters = new LinkedHashMap<>();
        this.headers = new LinkedHashMap<>();
        this.cookies = new ArrayList<>();
        this.tags = new LinkedHashMap<>();
        this.pathTemplate = null;
        this.pathParameters = List.of();
        this.security = null;
        this.timeout = null;
    }

    void recordPath(String path) {
        this.pathTemplate = Strings.notBlank(PATH_ARGUMENT_NAME, path);
        this.pathParameters = List.of();
    }

    void recordPath(String path, String parameterId, String parameterValue) {
        this.pathTemplate = Strings.notBlank(PATH_ARGUMENT_NAME, path);
        // PathParameter.of applies the same NullValueException/BlankValueException
        // validation GetSpec#path(String, String, String) itself documents for
        // parameterId/parameterValue.
        this.pathParameters = List.of(PathParameter.of(
                Strings.notBlank(PARAMETER_ID_ARGUMENT_NAME, parameterId),
                Strings.notBlank(PARAMETER_VALUE_ARGUMENT_NAME, parameterValue)
        ));
    }

    void recordPath(String path, PathParameter... parameters) {
        this.pathTemplate = Strings.notBlank(PATH_ARGUMENT_NAME, path);

        PathParameter[] validParameters = Values.notNull(PARAMETERS_ARGUMENT_NAME, parameters);
        this.pathParameters = List.of(validParameters);
    }

    void recordParameter(String name, String value) {
        addValue(parameters, Strings.notBlank(NAME_ARGUMENT_NAME, name), Strings.notBlank(VALUE_ARGUMENT_NAME, value));
    }

    void recordParameter(String name, String... values) {
        addValues(parameters, name, values);
    }

    void recordHeader(String name, String value) {
        addValue(headers, Strings.notBlank(NAME_ARGUMENT_NAME, name), Strings.notBlank(VALUE_ARGUMENT_NAME, value));
    }

    void recordHeader(String name, String... values) {
        addValues(headers, name, values);
    }

    void recordCookie(HttpCookie cookie) {
        cookies.add(Values.notNull(COOKIE_ARGUMENT_NAME, cookie));
    }

    void recordSecurity(SecurityProvider provider) {
        this.security = Values.notNull(PROVIDER_ARGUMENT_NAME, provider);
    }

    void recordTag(String key, String value) {
        tags.put(Strings.notBlank(KEY_ARGUMENT_NAME, key), Strings.notBlank(VALUE_ARGUMENT_NAME, value));
    }

    void recordTimeout(Duration timeout) {
        this.timeout = Durations.positive(TIMEOUT_ARGUMENT_NAME, timeout);
    }

    String recordedPathTemplate() {
        return pathTemplate;
    }

    List<PathParameter> recordedPathParameters() {
        return pathParameters;
    }

    Map<String, List<String>> recordedParameters() {
        return unmodifiableMultiMap(parameters);
    }

    Map<String, List<String>> recordedHeaders() {
        return unmodifiableMultiMap(headers);
    }

    List<HttpCookie> recordedCookies() {
        return Collections.unmodifiableList(cookies);
    }

    Optional<SecurityProvider> recordedSecurity() {
        return Optional.ofNullable(security);
    }

    Map<String, String> recordedTags() {
        return Collections.unmodifiableMap(tags);
    }

    Optional<Duration> recordedTimeout() {
        return Optional.ofNullable(timeout);
    }

    private static void addValue(Map<String, List<String>> target, String name, String value) {
        target.computeIfAbsent(name, key -> new ArrayList<>()).add(value);
    }

    private static void addValues(Map<String, List<String>> target, String name, String... values) {
        String validName = Strings.notBlank(NAME_ARGUMENT_NAME, name);
        String[] validValues = StringSequences.notBlank(VALUES_ARGUMENT_NAME, values);

        for (String value : validValues) {
            addValue(target, validName, value);
        }
    }

    private static Map<String, List<String>> unmodifiableMultiMap(Map<String, List<String>> source) {
        Map<String, List<String>> copy = new LinkedHashMap<>();

        for (Map.Entry<String, List<String>> entry : source.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
        }

        return Collections.unmodifiableMap(copy);
    }
}
