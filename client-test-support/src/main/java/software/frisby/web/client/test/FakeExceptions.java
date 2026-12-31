package software.frisby.web.client.test;

import software.frisby.core.validation.Numbers;
import software.frisby.web.client.exception.BadGatewayException;
import software.frisby.web.client.exception.BadRequestException;
import software.frisby.web.client.exception.ClientException;
import software.frisby.web.client.exception.ConflictException;
import software.frisby.web.client.exception.ForbiddenException;
import software.frisby.web.client.exception.GatewayTimeoutException;
import software.frisby.web.client.exception.GoneException;
import software.frisby.web.client.exception.HttpResponseException;
import software.frisby.web.client.exception.InternalServerErrorException;
import software.frisby.web.client.exception.MethodNotAllowedException;
import software.frisby.web.client.exception.NotAcceptableException;
import software.frisby.web.client.exception.NotFoundException;
import software.frisby.web.client.exception.NotImplementedException;
import software.frisby.web.client.exception.PayloadTooLargeException;
import software.frisby.web.client.exception.RequestTimeoutException;
import software.frisby.web.client.exception.ServerException;
import software.frisby.web.client.exception.ServiceUnavailableException;
import software.frisby.web.client.exception.TooManyRequestsException;
import software.frisby.web.client.exception.UnauthorizedException;
import software.frisby.web.client.exception.UnprocessableEntityException;
import software.frisby.web.client.exception.UnsupportedMediaTypeException;

/**
 * Creates the most specific {@link HttpResponseException} subclass for a given HTTP
 * error status code, for use as a canned exception in a fake {@code *Spec} (e.g.
 * {@link FakeGetSpec}, {@link FakePostSpec}).
 * <p>
 * Most tests know up front exactly which exception type they want and can simply
 * construct it directly (e.g. {@code new NotFoundException("missing")}) — no helper
 * is needed for that case. This class exists for data-driven scenarios where only a
 * bare status code is available (e.g. a parameterized test iterating a table of
 * status codes), and a lookup from code to exception type is more convenient than a
 * hand-maintained {@code switch}.
 * <p>
 * The mapping mirrors {@code client}'s internal {@code ExceptionFactory} (status code
 * to exception subclass), duplicated here because that class is package-private and
 * inaccessible from this module. Unrecognized {@code 4xx} codes fall back to {@link
 * ClientException} and unrecognized {@code 5xx} codes fall back to {@link
 * ServerException}, exactly as the real client does.
 *
 * <pre>{@code
 * FakeGetSpec spec = FakeGetSpec.builder()
 *         .exception(FakeExceptions.forStatusCode(404))
 *         .build();
 * }</pre>
 */
public final class FakeExceptions {
    private static final String STATUS_CODE_ARGUMENT_NAME = "statusCode";
    private static final int MIN_STATUS_CODE = 400;
    private static final int MAX_STATUS_CODE = 599;

    private FakeExceptions() {
    }

    /**
     * Creates the most specific {@link HttpResponseException} subclass for the given
     * status code, with no response body.
     *
     * @param statusCode The HTTP error status code; must be between {@code 400} and
     *                   {@code 599} inclusive.
     * @return The appropriate exception instance; never {@code null}.
     * @throws software.frisby.core.validation.NumericValueOutsideRangeException if {@code statusCode} is outside
     *                                                                           {@code 400}-{@code 599}.
     */
    public static HttpResponseException forStatusCode(int statusCode) {
        return forStatusCode(statusCode, null);
    }

    /**
     * Creates the most specific {@link HttpResponseException} subclass for the given
     * status code and response body.
     *
     * @param statusCode The HTTP error status code; must be between {@code 400} and
     *                   {@code 599} inclusive.
     * @param body       The raw response body, or {@code null} if the response had no body.
     * @return The appropriate exception instance; never {@code null}.
     * @throws software.frisby.core.validation.NumericValueOutsideRangeException if {@code statusCode} is outside
     *                                                                           {@code 400}-{@code 599}.
     */
    public static HttpResponseException forStatusCode(int statusCode, String body) {
        Numbers.range(STATUS_CODE_ARGUMENT_NAME, statusCode, MIN_STATUS_CODE, MAX_STATUS_CODE);

        return switch (statusCode) {
            case 400 -> new BadRequestException(body);
            case 401 -> new UnauthorizedException(body);
            case 403 -> new ForbiddenException(body);
            case 404 -> new NotFoundException(body);
            case 405 -> new MethodNotAllowedException(body);
            case 406 -> new NotAcceptableException(body);
            case 408 -> new RequestTimeoutException(body);
            case 409 -> new ConflictException(body);
            case 410 -> new GoneException(body);
            case 413 -> new PayloadTooLargeException(body);
            case 415 -> new UnsupportedMediaTypeException(body);
            case 422 -> new UnprocessableEntityException(body);
            case 429 -> new TooManyRequestsException(body);
            case 500 -> new InternalServerErrorException(body);
            case 501 -> new NotImplementedException(body);
            case 502 -> new BadGatewayException(body);
            case 503 -> new ServiceUnavailableException(body);
            case 504 -> new GatewayTimeoutException(body);
            default -> statusCode < 500
                    ? new ClientException(statusCode, body)
                    : new ServerException(statusCode, body);
        };
    }
}
