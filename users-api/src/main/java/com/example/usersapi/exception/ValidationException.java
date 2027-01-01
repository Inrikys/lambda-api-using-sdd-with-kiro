package com.example.usersapi.exception;

import com.example.usersapi.model.ErrorDetail;

import java.util.Collections;
import java.util.List;

/**
 * Thrown when request input fails validation rules.
 * Maps to HTTP 422 Unprocessable Entity with error code {@code VALIDATION_ERROR}.
 * Carries a list of {@link ErrorDetail} entries describing every field-level failure.
 */
public class ValidationException extends ApiException {

    private static final int HTTP_STATUS = 422;
    private static final String ERROR_CODE = "VALIDATION_ERROR";

    private final List<ErrorDetail> errors;

    /**
     * Creates a ValidationException with a default message and the supplied error details.
     *
     * @param errors one or more field-level error descriptions
     */
    public ValidationException(List<ErrorDetail> errors) {
        this("Validation failed", errors);
    }

    /**
     * Creates a ValidationException with an explicit message and the supplied error details.
     *
     * @param message human-readable summary
     * @param errors  one or more field-level error descriptions
     */
    public ValidationException(String message, List<ErrorDetail> errors) {
        super(HTTP_STATUS, ERROR_CODE, message);
        this.errors = errors != null ? Collections.unmodifiableList(errors) : Collections.emptyList();
    }

    /**
     * Convenience constructor that wraps a single field violation as an {@link ErrorDetail}.
     *
     * @param field   the field that failed validation
     * @param message description of the violation
     */
    public ValidationException(String field, String message) {
        this(Collections.singletonList(new ErrorDetail(field, message)));
    }

    /**
     * Returns the list of field-level errors associated with this exception.
     *
     * @return an unmodifiable list of {@link ErrorDetail}; never {@code null}
     */
    public List<ErrorDetail> getErrors() {
        return errors;
    }
}
