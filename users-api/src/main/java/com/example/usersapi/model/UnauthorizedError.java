package com.example.usersapi.model;

public class UnauthorizedError {

    private final String code = "UNAUTHORIZED";
    private String message;

    public UnauthorizedError() {
    }

    public UnauthorizedError(String message) {
        this.message = message;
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
}
