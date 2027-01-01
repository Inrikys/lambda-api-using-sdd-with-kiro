package com.example.usersapi.repository;

import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;

import java.util.Optional;

/**
 * Repository interface for user persistence operations against the Cognito User Pool.
 *
 * <p>All user data is stored exclusively in Cognito — no external database is used
 * (Requirements 10.1, 10.3). Implementations are responsible for mapping between
 * domain model objects and Cognito attribute types, and for translating Cognito
 * SDK exceptions into domain exceptions.</p>
 */
public interface UserRepository {

    /**
     * Creates a new user in the Cognito User Pool.
     *
     * <p>Implementations should use {@code AdminCreateUser} (with MessageAction=SUPPRESS)
     * followed by {@code AdminSetUserPassword} (Permanent=true) to register the user
     * with a caller-supplied permanent password without sending an invitation email.</p>
     *
     * @param request the user creation request containing firstName, lastName, email, and password
     * @return the created {@link User} with server-generated id and createdAt fields populated
     */
    User createUser(CreateUserRequest request);

    /**
     * Looks up a user by their Cognito sub (User ID).
     *
     * @param userId the Cognito sub UUID of the user to retrieve
     * @return an {@link Optional} containing the {@link User} if found, or empty if no record
     *         exists for the given userId
     */
    Optional<User> findById(String userId);

    /**
     * Looks up a user by their email address.
     *
     * <p>Used for conflict detection before create and update operations.</p>
     *
     * @param email the email address to search for
     * @return an {@link Optional} containing the {@link User} if a matching record is found,
     *         or empty if no user has that email
     */
    Optional<User> findByEmail(String email);

    /**
     * Updates the specified attributes of an existing user in the Cognito User Pool.
     *
     * <p>Only attributes that are non-null in the request are updated. The caller is
     * responsible for verifying the user exists before calling this method.</p>
     *
     * @param userId  the Cognito sub UUID of the user to update
     * @param request the update request containing the fields to change
     * @return the updated {@link User} reflecting all current attributes after the change
     */
    User updateUser(String userId, UpdateUserRequest request);

    /**
     * Permanently removes a user from the Cognito User Pool.
     *
     * <p>Corresponds to {@code AdminDeleteUser} (Requirement 10.4). The caller is
     * responsible for verifying the user exists before calling this method.</p>
     *
     * @param userId the Cognito sub UUID of the user to delete
     */
    void deleteUser(String userId);
}
