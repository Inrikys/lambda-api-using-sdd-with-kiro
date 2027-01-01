package com.example.usersapi.exception;

/**
 * Thrown when a requested resource does not exist in Cognito.
 * Maps to HTTP 404 with error code NOT_FOUND.
 */
public class NotFoundException extends ApiException {

    private static final int HTTP_STATUS = 404;
    private static final String ERROR_CODE = "NOT_FOUND";
    private static final String DEFAULT_MESSAGE = "Resource not found";

    public NotFoundException() {
        super(HTTP_STATUS, ERROR_CODE, DEFAULT_MESSAGE);
    }

    public NotFoundException(String message) {
        super(HTTP_STATUS, ERROR_CODE, message);
    }
}
