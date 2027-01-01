package com.example.usersapi.model;

/**
 * Request body for PUT /users/{userId}.
 *
 * All three fields are optional — any subset may be supplied. At least one
 * field must be non-null; that constraint is enforced by
 * {@code UserRequestValidator.validateUpdate} (Req 3.7), not here.
 */
public class UpdateUserRequest {

    private String firstName;
    private String lastName;
    private String email;

    /** No-arg constructor required by Jackson for deserialization. */
    public UpdateUserRequest() {
    }

    public UpdateUserRequest(String firstName, String lastName, String email) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
