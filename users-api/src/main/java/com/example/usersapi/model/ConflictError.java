package com.example.usersapi.model;

public class ConflictError {

    private final String code = "CONFLICT";
    private String message;
    private String field;

    public ConflictError() {
    }

    public ConflictError(String message, String field) {
        this.message = message;
        this.field = field;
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

    public String getField() {
        return field;
    }

    public void setField(String field) {
        this.field = field;
    }
}
