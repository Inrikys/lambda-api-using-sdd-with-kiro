package com.example.usersapi.exception;

/**
 * Thrown when a request lacks valid authentication credentials (HTTP 401).
 * Maps to error code {@code UNAUTHORIZED}.
 */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException() {
        super(401, "UNAUTHORIZED", "Unauthorized");
    }

    public UnauthorizedException(String message) {
        super(401, "UNAUTHORIZED", message);
    }
}
