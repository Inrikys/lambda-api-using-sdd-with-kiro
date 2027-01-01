package com.example.usersapi.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Domain model representing a registered user.
 *
 * <p>The {@code id} field holds the Cognito {@code sub} (Req 10.2).
 * Password is deliberately absent from this model (Req 1.2).
 * All attributes are stored exclusively in the Cognito User Pool (Req 10.1).
 */
public class User {

    @JsonProperty("id")
    private String id;

    @JsonProperty("firstName")
    private String firstName;

    @JsonProperty("lastName")
    private String lastName;

    @JsonProperty("email")
    private String email;

    @JsonProperty("createdAt")
    private String createdAt;

    /** No-arg constructor required for Jackson deserialization. */
    public User() {
    }

    /**
     * All-args constructor.
     *
     * @param id        Cognito {@code sub} used as the canonical User ID (Req 10.2)
     * @param firstName User's first name (maps to Cognito {@code given_name})
     * @param lastName  User's last name (maps to Cognito {@code family_name})
     * @param email     User's email address
     * @param createdAt ISO 8601 timestamp of when the user was created (e.g. {@code 2024-06-01T12:00:00+00:00})
     */
    public User(String id, String firstName, String lastName, String email, String createdAt) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
