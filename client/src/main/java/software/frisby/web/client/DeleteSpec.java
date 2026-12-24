package software.frisby.web.client;

import software.frisby.web.client.exception.HttpRequestException;
import software.frisby.web.client.exception.HttpResponseException;
import software.frisby.web.client.exception.UriSyntaxException;
import software.frisby.web.client.security.SecurityProvider;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * A fluent builder for configuring and executing an HTTP {@code DELETE} request.
 * <p>
 * Obtained from {@link Client#delete()}.  Configure the request by chaining methods;
 * the request is not sent until {@link #send()} is called.
 *
 * <pre>{@code
 * client.delete()
 *         .path("/users/{id}", "id", userId)
 *         .send();
 * }</pre>
 *
 * @see Client#delete()
 */
public interface DeleteSpec {
    /**
     * Sets the URI path for this request.
     * <p>
     * The path is resolved against the base URI configured on the client.  Leading and
     * trailing slashes are normalized automatically.
     *
     * @param path The URI path relative to the client's base URI.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code path} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code path} is blank.
     */
    DeleteSpec path(String path);

    /**
     * Sets the URI path for this request, substituting a single named placeholder.
     * <p>
     * The placeholder must appear in the path surrounded by braces
     * (e.g. {@code {id}}).
     *
     * <pre>{@code
     * client.delete().path("/users/{id}", "id", userId)
     * }</pre>
     *
     * @param path           The URI path template containing the placeholder.
     * @param parameterId    The name of the placeholder to replace, without braces.
     * @param parameterValue The value to substitute for the placeholder.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code path}, {@code parameterId}, or
     *                                                             {@code parameterValue} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code path}, {@code parameterId}, or
     *                                                             {@code parameterValue} is blank.
     * @throws UriSyntaxException                                  if {@code parameterId} does not correspond to a
     *                                                             placeholder in {@code path}.
     */
    DeleteSpec path(String path, String parameterId, String parameterValue);

    /**
     * Sets the URI path for this request, substituting one or more named placeholders.
     *
     * <pre>{@code
     * client.delete().path(
     *         "/teams/{teamId}/members/{memberId}",
     *         PathParameter.of("teamId", teamId),
     *         PathParameter.of("memberId", memberId)
     * )
     * }</pre>
     *
     * @param path       The URI path template containing the placeholders.
     * @param parameters The parameters whose names and values will be substituted.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code path} or {@code parameters} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code path} is blank.
     * @throws UriSyntaxException                                  if any parameter does not correspond to a
     *                                                             placeholder in {@code path}.
     */
    DeleteSpec path(String path, PathParameter... parameters);

    /**
     * Adds a query parameter to the request URI.
     *
     * @param name  The query parameter name.
     * @param value The query parameter value.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code name} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code name} or {@code value} is blank.
     */
    DeleteSpec parameter(String name, String value);

    /**
     * Adds a multivalued query parameter to the request URI.  One {@code name=value}
     * pair is appended for each provided value.
     *
     * @param name   The query parameter name.
     * @param values The query parameter values; one entry is added per value.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException       if {@code name} is null or {@code values} is null.
     * @throws software.frisby.core.validation.MissingElementsException if {@code values} is empty.
     * @throws software.frisby.core.validation.BlankValueException      if {@code name} is blank.
     */
    DeleteSpec parameter(String name, String... values);

    /**
     * Adds a request header.
     * <p>
     * The following headers are managed by the client and must not be set here:
     * {@link Headers#ACCEPT}, {@link Headers#ACCEPT_ENCODING},
     * {@link Headers#CONTENT_TYPE}, {@link Headers#CONTENT_LENGTH},
     * {@link Headers#CONTENT_ENCODING}, and {@link Headers#TRANSFER_ENCODING}.
     * Attempting to set any of these will throw an {@link IllegalArgumentException}.
     *
     * @param name  The header name.  See {@link Headers} for well-known header name constants.
     * @param value The header value.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code name} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code name} or {@code value} is blank.
     * @throws IllegalArgumentException                            if {@code name} is a client-managed header.
     */
    DeleteSpec header(String name, String value);

    /**
     * Adds a multivalued request header.  One header entry is added per value.
     * <p>
     * The same restrictions on client-managed headers apply as for
     * {@link #header(String, String)}.
     *
     * @param name   The header name.  See {@link Headers} for well-known header name constants.
     * @param values The header values; one entry is added per value.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException       if {@code name} is null or {@code values} is null.
     * @throws software.frisby.core.validation.MissingElementsException if {@code values} is empty.
     * @throws software.frisby.core.validation.BlankValueException      if {@code name} is blank.
     * @throws IllegalArgumentException                                 if {@code name} is a client-managed header.
     */
    DeleteSpec header(String name, String... values);

    /**
     * Adds a cookie to the request.
     *
     * @param cookie The cookie to include.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code cookie} is null.
     */
    DeleteSpec cookie(HttpCookie cookie);

    /**
     * Sets the security provider that will add authentication credentials to this request.
     * <p>
     * This overrides the default security provider configured on the client for this
     * individual request.
     *
     * @param provider The security provider to apply.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code provider} is null.
     */
    DeleteSpec security(SecurityProvider provider);

    /**
     * Attaches a caller-supplied metric tag to this request, surfaced via {@link
     * software.frisby.web.client.event.RequestCompletedEvent#tags()} / {@link
     * software.frisby.web.client.event.RequestFailedEvent#tags()} on the terminal
     * event fired for this request.
     * <p>
     * Intended for low-cardinality operation labels (e.g. {@code tag("operation",
     * "ListUsers")}) that are far cheaper to key metrics on than the full request
     * URI, which often embeds path identifiers. Calling this multiple times
     * accumulates tags; calling it again with a key already set overwrites the
     * previous value for that key.
     *
     * @param key   The tag key; must not be blank.
     * @param value The tag value; must not be blank.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code key} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code key} or {@code value} is blank.
     */
    DeleteSpec tag(String key, String value);

    /**
     * Overrides, for this call only, the maximum time to wait for a response after
     * this request has been sent.
     * <p>
     * See {@link ClientConfiguration#readTimeout()} for the full explanation of what
     * {@code readTimeout} bounds. When this method is never called, the connection-wide
     * {@link ClientConfiguration#readTimeout()} default applies instead. Useful when
     * this endpoint is known to be slower than the rest without forcing that longer
     * timeout onto every other call made through the same {@link Client}.
     *
     * @param timeout The read timeout to apply to this request; must not be {@code
     *                null} or negative.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException            if {@code timeout} is null.
     * @throws software.frisby.core.validation.DurationOutsideRangeException if {@code timeout} is not positive.
     */
    DeleteSpec readTimeout(Duration timeout);

    /**
     * Sends the {@code DELETE} request.
     *
     * @return The HTTP response.  The response body is always empty for a {@code DELETE}.
     * @throws HttpResponseException if the server returns a {@code 4xx} or {@code 5xx} response.
     * @throws HttpRequestException  if the request could not be sent or no response was received
     *                               (e.g. a connect failure, or {@code connectTimeout}/
     *                               {@code readTimeout} being exceeded).
     */
    HttpResponse<Void> send();

    /**
     * Sends the {@code DELETE} request asynchronously.
     *
     * <pre>{@code
     * client.delete()
     *         .path("/users/{id}", "id", userId)
     *         .sendAsync()
     *         .thenRun(() -> log.info("User deleted"));
     * }</pre>
     * <p>
     * If the request fails, the returned future completes exceptionally with the same
     * exceptions {@link #send()} throws synchronously — {@link HttpResponseException} or
     * {@link HttpRequestException} — wrapped in a {@link java.util.concurrent.CompletionException CompletionException}
     * (via {@link CompletableFuture#join()}) or {@link java.util.concurrent.ExecutionException ExecutionException}
     * (via {@link CompletableFuture#get()}).
     *
     * @return A {@link CompletableFuture} that completes with the HTTP response.
     */
    CompletableFuture<HttpResponse<Void>> sendAsync();
}
