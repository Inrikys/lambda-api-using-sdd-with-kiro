package com.example.usersapi.service;

import com.example.usersapi.exception.ConflictException;
import com.example.usersapi.exception.NotFoundException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;
import com.example.usersapi.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Implements business rules for user management operations.
 *
 * <p>This class orchestrates the repository layer and enforces domain rules
 * such as email uniqueness before delegating persistence to {@link UserRepository}.
 * No Cognito SDK types are imported here — all Cognito coupling is isolated in
 * the repository layer.</p>
 *
 * <p>Validates: Requirements 1.4, 1.6, 2.1, 2.3, 3.1, 3.4, 3.5, 4.1, 4.4</p>
 */
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    private final UserRepository repository;

    public UserServiceImpl(UserRepository repository) {
        this.repository = repository;
    }

    /**
     * Creates a new user after verifying the email address is not already taken.
     *
     * <p>Validates: Requirements 1.4, 1.6</p>
     *
     * @param request the creation request containing firstName, lastName, email, and password
     * @return the newly created {@link User}
     * @throws ConflictException if the email address is already registered
     */
    @Override
    public User createUser(CreateUserRequest request) {
        Optional<User> existing = repository.findByEmail(request.getEmail());
        if (existing.isPresent()) {
            log.warn("createUser rejected — email already registered: {}", request.getEmail());
            throw new ConflictException("email");
        }

        User created = repository.createUser(request);
        log.info("createUser succeeded — userId={}", created.getId());
        return created;
    }

    /**
     * Retrieves a user by their ID.
     *
     * <p>Validates: Requirements 2.1, 2.3</p>
     *
     * @param userId the Cognito sub UUID of the user to retrieve
     * @return the {@link User} with the given ID
     * @throws NotFoundException if no user exists with the given ID
     */
    @Override
    public User getUserById(String userId) {
        Optional<User> found = repository.findById(userId);
        if (found.isEmpty()) {
            log.warn("getUserById — user not found: {}", userId);
            throw new NotFoundException("User not found: " + userId);
        }

        log.info("getUserById succeeded — userId={}", userId);
        return found.get();
    }

    /**
     * Updates an existing user's attributes.
     *
     * <p>If a new email is provided, checks that no other user already owns it
     * before proceeding with the update.</p>
     *
     * <p>Validates: Requirements 3.1, 3.4, 3.5</p>
     *
     * @param userId  the Cognito sub UUID of the user to update
     * @param request the update request; at least one field must be non-null
     * @return the updated {@link User}
     * @throws NotFoundException  if no user exists with the given ID
     * @throws ConflictException  if the requested email is already owned by a different user
     */
    @Override
    public User updateUser(String userId, UpdateUserRequest request) {
        Optional<User> existing = repository.findById(userId);
        if (existing.isEmpty()) {
            log.warn("updateUser — user not found: {}", userId);
            throw new NotFoundException("User not found: " + userId);
        }

        if (request.getEmail() != null) {
            Optional<User> emailOwner = repository.findByEmail(request.getEmail());
            if (emailOwner.isPresent() && !emailOwner.get().getId().equals(userId)) {
                log.warn("updateUser rejected — email already registered by another user: {}", request.getEmail());
                throw new ConflictException("email");
            }
        }

        User updated = repository.updateUser(userId, request);
        log.info("updateUser succeeded — userId={}", userId);
        return updated;
    }

    /**
     * Permanently deletes a user.
     *
     * <p>Validates: Requirements 4.1, 4.4</p>
     *
     * @param userId the Cognito sub UUID of the user to delete
     * @throws NotFoundException if no user exists with the given ID
     */
    @Override
    public void deleteUser(String userId) {
        Optional<User> existing = repository.findById(userId);
        if (existing.isEmpty()) {
            log.warn("deleteUser — user not found: {}", userId);
            throw new NotFoundException("User not found: " + userId);
        }

        repository.deleteUser(userId);
        log.info("deleteUser succeeded — userId={}", userId);
    }
}
