package com.example.usersapi.util;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.exception.ConflictException;
import com.example.usersapi.exception.NotFoundException;
import com.example.usersapi.exception.UnauthorizedException;
import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.ConflictError;
import com.example.usersapi.model.NotFoundError;
import com.example.usersapi.model.UnauthorizedError;
import com.example.usersapi.model.ValidationError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Maps throwables to {@link APIGatewayV2HTTPResponse} objects.
 *
 * <p>Each {@code ApiException} subclass is translated to its matching error POJO
 * and HTTP status. Any other {@link RuntimeException} is mapped to HTTP 500 with
 * a minimal, safe body — the full exception is logged at ERROR level so internal
 * details are never exposed to callers (Requirements 7.1, 7.2, 7.3, 7.4, 7.5).
 */
public final class ExceptionMapper {

    private static final Logger log = LoggerFactory.getLogger(ExceptionMapper.class);

    private ExceptionMapper() {
        // utility class — no instances
    }

    /**
     * Converts a throwable into an HTTP response.
     *
     * <ul>
     *   <li>{@link ValidationException} → 422, {@link ValidationError} body (Req 7.4)</li>
     *   <li>{@link ConflictException}   → 409, {@link ConflictError} body (Req 7.3)</li>
     *   <li>{@link NotFoundException}   → 404, {@link NotFoundError} body (Req 7.2)</li>
     *   <li>{@link UnauthorizedException} → 401, {@link UnauthorizedError} body (Req 7.1)</li>
     *   <li>Any other {@link RuntimeException} → 500, minimal body; full detail logged (Req 7.5)</li>
     * </ul>
     *
     * @param e the throwable to map
     * @return an {@link APIGatewayV2HTTPResponse} with {@code Content-Type: application/json}
     */
    public static APIGatewayV2HTTPResponse toResponse(Throwable e) {
        if (e instanceof ValidationException ve) {
            return ResponseBuilder.error(422,
                    new ValidationError(ve.getMessage(), ve.getErrors()));
        }

        if (e instanceof ConflictException ce) {
            return ResponseBuilder.error(409,
                    new ConflictError(ce.getMessage(), ce.getField()));
        }

        if (e instanceof NotFoundException ne) {
            return ResponseBuilder.error(404,
                    new NotFoundError(ne.getMessage()));
        }

        if (e instanceof UnauthorizedException ue) {
            return ResponseBuilder.error(401,
                    new UnauthorizedError(ue.getMessage()));
        }

        // Unknown RuntimeException — log full detail, expose nothing to caller
        log.error("Unhandled exception", e);
        return ResponseBuilder.error(500,
                new InternalErrorBody("INTERNAL_ERROR", "An internal error occurred"));
    }

    /**
     * Minimal body for HTTP 500 responses. Not part of the public model — used
     * only here to avoid coupling the general model package to internal failures.
     */
    private static final class InternalErrorBody {

        private final String code;
        private final String message;

        InternalErrorBody(String code, String message) {
            this.code = code;
            this.message = message;
        }

        public String getCode() {
            return code;
        }

        public String getMessage() {
            return message;
        }
    }
}
