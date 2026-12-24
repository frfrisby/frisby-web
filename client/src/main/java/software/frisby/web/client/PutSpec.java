package software.frisby.web.client;

import software.frisby.web.client.exception.*;
import software.frisby.web.client.security.SecurityProvider;
import software.frisby.web.serial.GenericType;

import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * A fluent builder for configuring and executing an HTTP {@code PUT} request.
 * <p>
 * Obtained from {@link Client#put()}.  Configure the request by chaining methods
 * in any order, call one of the {@code body()} methods to provide the request body,
 * then call one of the {@code send()} methods to execute the request.
 *
 * <pre>{@code
 * // PUT with a JSON body, no response body
 * client.put()
 *         .path("/users/{id}", "id", userId)
 *         .body(updatedUser)
 *         .send();
 *
 * // PUT with a JSON body, typed response
 * User replaced = client.put()
 *         .path("/users/{id}", "id", userId)
 *         .body(updatedUser)
 *         .send(User.class)
 *         .body();
 *
 * // PUT with gzip-compressed request body
 * client.put()
 *         .path("/readings/{id}", "id", readingId)
 *         .compress()
 *         .body(updatedReading)
 *         .send();
 *
 * // PUT multipart file upload (file replacement)
 * client.put()
 *         .path("/documents/{id}", "id", docId)
 *         .body(FormData.of(
 *                 FormPart.file("file", stream, "report-v2.pdf")
 *         ))
 *         .send();
 * }</pre>
 *
 * @see Client#put()
 */
public interface PutSpec {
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
    PutSpec path(String path);

    /**
     * Sets the URI path for this request, substituting a single named placeholder.
     * <p>
     * The placeholder must appear in the path surrounded by braces
     * (e.g. {@code {id}}).
     *
     * <pre>{@code
     * client.put().path("/users/{id}", "id", userId)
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
    PutSpec path(String path, String parameterId, String parameterValue);

    /**
     * Sets the URI path for this request, substituting one or more named placeholders.
     *
     * <pre>{@code
     * client.put().path(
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
    PutSpec path(String path, PathParameter... parameters);

    /**
     * Adds a query parameter to the request URI.
     *
     * @param name  The query parameter name.
     * @param value The query parameter value.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException  if {@code name} or {@code value} is null.
     * @throws software.frisby.core.validation.BlankValueException if {@code name} or {@code value} is blank.
     */
    PutSpec parameter(String name, String value);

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
    PutSpec parameter(String name, String... values);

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
    PutSpec header(String name, String value);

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
    PutSpec header(String name, String... values);

    /**
     * Adds a cookie to the request.
     *
     * @param cookie The cookie to include.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code cookie} is null.
     */
    PutSpec cookie(HttpCookie cookie);

    /**
     * Sets the security provider that will add authentication credentials to this request.
     * <p>
     * This overrides any default security provider configured on the client for this
     * individual request.
     *
     * @param provider The security provider to apply.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code provider} is null.
     */
    PutSpec security(SecurityProvider provider);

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
    PutSpec tag(String key, String value);

    /**
     * Overrides, for this call only, the maximum time to wait for a response after
     * this request has been sent.
     * <p>
     * See {@link ClientConfiguration#readTimeout()} for the full explanation of what
     * {@code readTimeout} bounds. When this method is never called, the connection-wide
     * {@link ClientConfiguration#readTimeout()} default applies instead. Useful when
     * this endpoint is known to be slower than the rest without forcing that longer
     * timeout onto every other call made through the same {@link Client}.
     * <p>
     * For large {@link FormData} file uploads, this is the knob to reach for: it
     * bounds the entire exchange, including the time spent writing the request body,
     * so it must cover the slowest upload you expect this call to make. Since the
     * override is scoped to this call alone, it can be set generously (or computed
     * dynamically, e.g. from the expected payload size) without affecting the
     * default applied to every other request made through the same {@link Client}.
     *
     * @param timeout The read timeout to apply to this request; must not be {@code
     *                null} or negative.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException            if {@code timeout} is null.
     * @throws software.frisby.core.validation.DurationOutsideRangeException if {@code timeout} is not positive.
     */
    PutSpec readTimeout(Duration timeout);

    /**
     * Enables gzip compression of the JSON request body.
     * <p>
     * Sets {@code Content-Encoding: gzip} on the request automatically.  Only use
     * this when the target server is known to support receiving compressed request bodies.
     * <p>
     * Compression applies only when the request body is a JSON entity (provided via
     * {@link #body(Object)}).  Calling this method when the request body is a
     * {@link FormData} or {@link FormUrlEncoded} payload will throw an
     * {@link IllegalStateException} at send time.
     *
     * @return This spec instance.
     */
    PutSpec compress();

    /**
     * Enables compression of the JSON request body using a custom algorithm.
     * <p>
     * The {@link ContentCompressor#encoding()} value is set as the
     * {@code Content-Encoding} header automatically.  Use the no-arg
     * {@link #compress()} for the built-in {@code gzip} algorithm.
     * <p>
     * Compression applies only when the request body is a JSON entity (provided via
     * {@link #body(Object)}).  Calling this method when the request body is a
     * {@link FormData} or {@link FormUrlEncoded} payload will throw an
     * {@link IllegalStateException} at send time.
     *
     * @param compressor The compression algorithm and implementation; must not be {@code null}.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code compressor} is null.
     */
    PutSpec compress(ContentCompressor compressor);

    /**
     * Provides the JSON request body.
     * <p>
     * The body will be serialized to JSON using the
     * {@link software.frisby.web.serial.JsonSerializer} configured on the client.
     * If the body is already a {@link String}, it is sent as-is without additional
     * serialization.
     * <p>
     * If {@link #compress()} or {@link #compress(ContentCompressor)} was called, the serialized body will be
     * compressed before being sent.
     *
     * @param body The object to serialize as the JSON request body.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code body} is null.
     */
    PutSpec body(Object body);

    /**
     * Provides a {@code multipart/form-data} request body.
     * <p>
     * The {@link FormData} is an ordered collection of {@link FormPart} instances
     * assembled via {@link FormData#of(FormPart...)}.
     * <p>
     * If {@link #compress()} or {@link #compress(ContentCompressor)} was called, an {@link IllegalStateException}
     * will be thrown at send time — compression is not supported for multipart requests.
     *
     * @param formData The multipart body; must contain at least one {@link FormPart}.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code formData} is null.
     */
    PutSpec body(FormData formData);

    /**
     * Provides an {@code application/x-www-form-urlencoded} request body.
     * <p>
     * If {@link #compress()} or {@link #compress(ContentCompressor)} was called, an {@link IllegalStateException}
     * will be thrown at send time — compression is not supported for form-urlencoded requests.
     *
     * @param formUrlEncoded The URL-encoded form fields.
     * @return This spec instance.
     * @throws software.frisby.core.validation.NullValueException if {@code formUrlEncoded} is null.
     */
    PutSpec body(FormUrlEncoded formUrlEncoded);

    /**
     * Sends the {@code PUT} request and deserializes the JSON response body to the
     * specified type.
     * <p>
     * Deserialization is only performed for {@code 2xx} responses.  If the server
     * returns a {@code 3xx} and the redirect policy is set to
     * {@link java.net.http.HttpClient.Redirect#NEVER}, {@code response.body()} will be
     * {@code null} — always check {@code response.statusCode()} before using the body.
     *
     * @param responseType The class of the expected response body type.
     * @param <T>          The response body type.
     * @return The HTTP response containing the deserialized body, or {@code null} body
     * for non-2xx responses that do not throw.
     * @throws software.frisby.core.validation.NullValueException if {@code responseType} is null.
     * @throws HttpResponseException                              if the server returns a {@code 4xx} or
     *                                                            {@code 5xx} response.
     * @throws HttpRequestException                               if the request could not be sent or no
     *                                                            response was received (e.g. a connect
     *                                                            failure, or {@code connectTimeout}/
     *                                                            {@code readTimeout} being exceeded).
     * @throws ResponseDeserializationException                   if the response body could not be
     *                                                            deserialized to {@code responseType}.
     * @throws UnsupportedContentEncodingException                if the response's {@code Content-Encoding}
     *                                                            has no registered decompressor.
     */
    <T> HttpResponse<T> send(Class<T> responseType);

    /**
     * Sends the {@code PUT} request and deserializes the JSON response body to the
     * specified generic type.
     * <p>
     * Deserialization is only performed for {@code 2xx} responses.  See
     * {@link #send(Class)} for details on non-2xx behavior.
     *
     * <pre>{@code
     * List<Item> replaced = client.put()
     *         .path("/collections/{id}", "id", collectionId)
     *         .body(items)
     *         .send(new GenericType<List<Item>>() {})
     *         .body();
     * }</pre>
     *
     * @param responseType The generic type token of the expected response body.
     * @param <T>          The response body type.
     * @return The HTTP response containing the deserialized body, or {@code null} body
     * for non-2xx responses that do not throw.
     * @throws software.frisby.core.validation.NullValueException if {@code responseType} is null.
     * @throws HttpResponseException                              if the server returns a {@code 4xx} or
     *                                                            {@code 5xx} response.
     * @throws HttpRequestException                               if the request could not be sent or no
     *                                                            response was received (e.g. a connect
     *                                                            failure, or {@code connectTimeout}/
     *                                                            {@code readTimeout} being exceeded).
     * @throws ResponseDeserializationException                   if the response body could not be
     *                                                            deserialized to {@code responseType}.
     * @throws UnsupportedContentEncodingException                if the response's {@code Content-Encoding}
     *                                                            has no registered decompressor.
     */
    <T> HttpResponse<T> send(GenericType<T> responseType);

    /**
     * Sends the {@code PUT} request without expecting a response body.
     *
     * @return The HTTP response.  The response body is empty.
     * @throws HttpResponseException if the server returns a {@code 4xx} or {@code 5xx} response.
     * @throws HttpRequestException  if the request could not be sent or no response was received
     *                               (e.g. a connect failure, or {@code connectTimeout}/
     *                               {@code readTimeout} being exceeded).
     */
    HttpResponse<Void> send();

    /**
     * Sends the {@code PUT} request asynchronously and deserializes the JSON response
     * body to the specified type.
     * <p>
     * If the request fails, the returned future completes exceptionally with the same
     * exceptions {@link #send(Class)} throws synchronously — {@link HttpResponseException},
     * {@link HttpRequestException}, {@link ResponseDeserializationException}, or
     * {@link UnsupportedContentEncodingException} — wrapped in a
     * {@link java.util.concurrent.CompletionException CompletionException} (via {@link CompletableFuture#join()})
     * or {@link java.util.concurrent.ExecutionException ExecutionException} (via {@link CompletableFuture#get()}).
     *
     * @param responseType The class of the expected response body type.
     * @param <T>          The response body type.
     * @return A {@link CompletableFuture} that completes with the HTTP response.
     * @throws software.frisby.core.validation.NullValueException if {@code responseType} is null.
     */
    <T> CompletableFuture<HttpResponse<T>> sendAsync(Class<T> responseType);

    /**
     * Sends the {@code PUT} request asynchronously and deserializes the JSON response
     * body to the specified generic type.
     *
     * <pre>{@code
     * client.put()
     *         .path("/collections/{id}", "id", collectionId)
     *         .body(items)
     *         .sendAsync(new GenericType<List<Item>>() {})
     *         .thenAccept(response -> process(response.body()));
     * }</pre>
     * <p>
     * If the request fails, the returned future completes exceptionally with the same
     * exceptions {@link #send(GenericType)} throws synchronously — {@link HttpResponseException},
     * {@link HttpRequestException}, {@link ResponseDeserializationException}, or
     * {@link UnsupportedContentEncodingException} — wrapped in a
     * {@link java.util.concurrent.CompletionException CompletionException} (via {@link CompletableFuture#join()})
     * or {@link java.util.concurrent.ExecutionException ExecutionException} (via {@link CompletableFuture#get()}).
     *
     * @param responseType The generic type token of the expected response body.
     * @param <T>          The response body type.
     * @return A {@link CompletableFuture} that completes with the HTTP response.
     * @throws software.frisby.core.validation.NullValueException if {@code responseType} is null.
     */
    <T> CompletableFuture<HttpResponse<T>> sendAsync(GenericType<T> responseType);

    /**
     * Sends the {@code PUT} request asynchronously without expecting a response body.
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
