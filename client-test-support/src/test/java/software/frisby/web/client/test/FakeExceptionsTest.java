package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NumericValueOutsideRangeException;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link FakeExceptions} maps each recognized status code to the same
 * {@link HttpResponseException} subclass {@code client}'s internal
 * {@code ExceptionFactory} uses, falls back to {@link ClientException}/
 * {@link ServerException} for unrecognized codes, and validates the status code range.
 */
class FakeExceptionsTest {
    @Nested
    class RecognizedStatusCodes {
        @Test
        void code400_returnsBadRequestException() {
            assertInstanceOf(BadRequestException.class, FakeExceptions.forStatusCode(400));
        }

        @Test
        void code401_returnsUnauthorizedException() {
            assertInstanceOf(UnauthorizedException.class, FakeExceptions.forStatusCode(401));
        }

        @Test
        void code403_returnsForbiddenException() {
            assertInstanceOf(ForbiddenException.class, FakeExceptions.forStatusCode(403));
        }

        @Test
        void code404_returnsNotFoundException() {
            assertInstanceOf(NotFoundException.class, FakeExceptions.forStatusCode(404));
        }

        @Test
        void code405_returnsMethodNotAllowedException() {
            assertInstanceOf(MethodNotAllowedException.class, FakeExceptions.forStatusCode(405));
        }

        @Test
        void code406_returnsNotAcceptableException() {
            assertInstanceOf(NotAcceptableException.class, FakeExceptions.forStatusCode(406));
        }

        @Test
        void code408_returnsRequestTimeoutException() {
            assertInstanceOf(RequestTimeoutException.class, FakeExceptions.forStatusCode(408));
        }

        @Test
        void code409_returnsConflictException() {
            assertInstanceOf(ConflictException.class, FakeExceptions.forStatusCode(409));
        }

        @Test
        void code410_returnsGoneException() {
            assertInstanceOf(GoneException.class, FakeExceptions.forStatusCode(410));
        }

        @Test
        void code413_returnsPayloadTooLargeException() {
            assertInstanceOf(PayloadTooLargeException.class, FakeExceptions.forStatusCode(413));
        }

        @Test
        void code415_returnsUnsupportedMediaTypeException() {
            assertInstanceOf(UnsupportedMediaTypeException.class, FakeExceptions.forStatusCode(415));
        }

        @Test
        void code422_returnsUnprocessableEntityException() {
            assertInstanceOf(UnprocessableEntityException.class, FakeExceptions.forStatusCode(422));
        }

        @Test
        void code429_returnsTooManyRequestsException() {
            assertInstanceOf(TooManyRequestsException.class, FakeExceptions.forStatusCode(429));
        }

        @Test
        void code500_returnsInternalServerErrorException() {
            assertInstanceOf(InternalServerErrorException.class, FakeExceptions.forStatusCode(500));
        }

        @Test
        void code501_returnsNotImplementedException() {
            assertInstanceOf(NotImplementedException.class, FakeExceptions.forStatusCode(501));
        }

        @Test
        void code502_returnsBadGatewayException() {
            assertInstanceOf(BadGatewayException.class, FakeExceptions.forStatusCode(502));
        }

        @Test
        void code503_returnsServiceUnavailableException() {
            assertInstanceOf(ServiceUnavailableException.class, FakeExceptions.forStatusCode(503));
        }

        @Test
        void code504_returnsGatewayTimeoutException() {
            assertInstanceOf(GatewayTimeoutException.class, FakeExceptions.forStatusCode(504));
        }
    }

    @Nested
    class UnrecognizedStatusCodes {
        @Test
        void unrecognized4xx_returnsClientException() {
            HttpResponseException exception = FakeExceptions.forStatusCode(402);

            assertInstanceOf(ClientException.class, exception);
            assertEquals(402, exception.statusCode());
        }

        @Test
        void unrecognized5xx_returnsServerException() {
            HttpResponseException exception = FakeExceptions.forStatusCode(599);

            assertInstanceOf(ServerException.class, exception);
            assertEquals(599, exception.statusCode());
        }
    }

    @Nested
    class Body {
        @Test
        void bodyConfigured_isReflected() {
            HttpResponseException exception = FakeExceptions.forStatusCode(404, "missing");

            assertTrue(exception.body().isPresent());
            assertEquals("missing", exception.body().orElseThrow());
        }

        @Test
        void bodyOmitted_isEmpty() {
            HttpResponseException exception = FakeExceptions.forStatusCode(404);

            assertTrue(exception.body().isEmpty());
        }
    }

    @Nested
    class Validation {
        @Test
        void belowMinStatusCode_throwsNumericValueOutsideRangeException() {
            assertThrows(NumericValueOutsideRangeException.class, () -> FakeExceptions.forStatusCode(399));
        }

        @Test
        void aboveMaxStatusCode_throwsNumericValueOutsideRangeException() {
            assertThrows(NumericValueOutsideRangeException.class, () -> FakeExceptions.forStatusCode(600));
        }
    }
}
