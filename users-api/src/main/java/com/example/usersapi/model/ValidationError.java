package com.example.usersapi.model;

import java.util.List;

/**
 * Response body for HTTP 422 Validation Error responses.
 * Satisfies Requirement 7.4: code is always "VALIDATION_ERROR", plus a top-level
 * message and an errors array where each element contains the offending field
 * and a human-readable message.
 */
public class ValidationError {

    private final String code = "VALIDATION_ERROR";
    private String message;
    private List<ErrorDetail> errors;

    public ValidationError() {
    }

    public ValidationError(String message, List<ErrorDetail> errors) {
        this.message = message;
        this.errors = errors;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<ErrorDetail> getErrors() {
        return errors;
    }

    public void setErrors(List<ErrorDetail> errors) {
        this.errors = errors;
    }
}
