package com.example.usersapi.exception;

/**
 * Abstract base exception for all domain-level API errors.
 * Carries an HTTP status code and a machine-readable error code that
 * subclasses fix at construction time.
 */
public abstract class ApiException extends RuntimeException {

    private final int httpStatus;
    private final String errorCode;

    protected ApiException(int httpStatus, String errorCode, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
