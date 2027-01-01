package com.example.usersapi.model;

public class NotFoundError {

    private final String code = "NOT_FOUND";
    private String message;

    public NotFoundError() {
    }

    public NotFoundError(String message) {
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
