package com.example.usersapi.exception;

/**
 * Thrown when a create or update operation conflicts with an existing resource.
 * Maps to HTTP 409 with error code "CONFLICT".
 *
 * <p>Carries the name of the field that triggered the conflict (e.g. "email")
 * so callers can include it in the error response body.
 *
 * <p>Validates: Requirements 1.4, 3.5
 */
public class ConflictException extends ApiException {

    private static final int HTTP_STATUS = 409;
    private static final String ERROR_CODE = "CONFLICT";
    private static final String DEFAULT_MESSAGE = "Resource already exists";

    private final String field;

    /**
     * Creates a ConflictException with the default message "Resource already exists".
     *
     * @param field the field that caused the conflict (e.g. "email")
     */
    public ConflictException(String field) {
        this(field, DEFAULT_MESSAGE);
    }

    /**
     * Creates a ConflictException with a custom message.
     *
     * @param field   the field that caused the conflict (e.g. "email")
     * @param message human-readable description of the conflict
     */
    public ConflictException(String field, String message) {
        super(HTTP_STATUS, ERROR_CODE, message);
        this.field = field;
    }

    /**
     * Returns the name of the field that caused the conflict.
     *
     * @return field name (e.g. "email")
     */
    public String getField() {
        return field;
    }
}
