package com.example.usersapi.service;

import com.example.usersapi.exception.ConflictException;
import com.example.usersapi.exception.NotFoundException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;
import com.example.usersapi.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link UserServiceImpl}.
 *
 * <p>All Cognito I/O is replaced by a mocked {@link UserRepository}. Tests verify
 * only the service's business rules: conflict detection, not-found checks, and
 * correct delegation to the repository.</p>
 *
 * <p>Validates: Requirements 1.4, 2.3, 3.4, 3.5, 4.4</p>
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository repository;

    @InjectMocks
    private UserServiceImpl service;

    // -------------------------------------------------------------------------
    // Shared fixtures
    // -------------------------------------------------------------------------

    private static final String USER_ID       = "11111111-1111-1111-1111-111111111111";
    private static final String OTHER_USER_ID = "22222222-2222-2222-2222-222222222222";
    private static final String EMAIL         = "alice@example.com";
    private static final String CREATED_AT    = "2024-06-01T12:00:00+00:00";

    private User existingUser;

    @BeforeEach
    void setUp() {
        existingUser = new User(USER_ID, "Alice", "Smith", EMAIL, CREATED_AT);
    }

    // =========================================================================
    // createUser
    // =========================================================================

    @Nested
    @DisplayName("createUser")
    class CreateUserTests {

        private CreateUserRequest request;

        @BeforeEach
        void setUp() {
            request = new CreateUserRequest();
            request.setFirstName("Alice");
            request.setLastName("Smith");
            request.setEmail(EMAIL);
            request.setPassword("Secret123");
        }

        @Test
        @DisplayName("success — email not taken, returns created user")
        void createUser_success() {
            when(repository.findByEmail(EMAIL)).thenReturn(Optional.empty());
            when(repository.createUser(request)).thenReturn(existingUser);

            User result = service.createUser(request);

            assertSame(existingUser, result);
            verify(repository).findByEmail(EMAIL);
            verify(repository).createUser(request);
        }

        /**
         * Validates: Requirement 1.4 — duplicate email → HTTP 409 CONFLICT, field="email"
         */
        @Test
        @DisplayName("duplicate email — throws ConflictException with field=email")
        void createUser_duplicateEmail_throwsConflict() {
            when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(existingUser));

            ConflictException ex = assertThrows(
                    ConflictException.class,
                    () -> service.createUser(request)
            );

            assertEquals("email", ex.getField());
            verify(repository, never()).createUser(request);
        }
    }

    // =========================================================================
    // getUserById
    // =========================================================================

    @Nested
    @DisplayName("getUserById")
    class GetUserByIdTests {

        @Test
        @DisplayName("success — user exists, returns user")
        void getUserById_success() {
            when(repository.findById(USER_ID)).thenReturn(Optional.of(existingUser));

            User result = service.getUserById(USER_ID);

            assertSame(existingUser, result);
        }

        /**
         * Validates: Requirement 2.3 — unknown userId → HTTP 404 NOT_FOUND
         */
        @Test
        @DisplayName("not found — throws NotFoundException")
        void getUserById_notFound_throwsNotFound() {
            when(repository.findById(USER_ID)).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class, () -> service.getUserById(USER_ID));
        }
    }

    // =========================================================================
    // updateUser
    // =========================================================================

    @Nested
    @DisplayName("updateUser")
    class UpdateUserTests {

        private UpdateUserRequest request;

        @BeforeEach
        void setUp() {
            request = new UpdateUserRequest("Alice", "Updated", "newemail@example.com");
        }

        /**
         * Validates: Requirement 3.4 — unknown userId → HTTP 404 NOT_FOUND
         */
        @Test
        @DisplayName("not found — throws NotFoundException")
        void updateUser_notFound_throwsNotFound() {
            when(repository.findById(USER_ID)).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class, () -> service.updateUser(USER_ID, request));

            verify(repository, never()).updateUser(USER_ID, request);
        }

        /**
         * Validates: Requirement 3.5 — email owned by a different user → HTTP 409 CONFLICT, field="email"
         */
        @Test
        @DisplayName("email conflict — email belongs to a different user, throws ConflictException")
        void updateUser_emailConflict_throwsConflict() {
            User otherUser = new User(OTHER_USER_ID, "Bob", "Jones", "newemail@example.com", CREATED_AT);

            when(repository.findById(USER_ID)).thenReturn(Optional.of(existingUser));
            when(repository.findByEmail("newemail@example.com")).thenReturn(Optional.of(otherUser));

            ConflictException ex = assertThrows(
                    ConflictException.class,
                    () -> service.updateUser(USER_ID, request)
            );

            assertEquals("email", ex.getField());
            verify(repository, never()).updateUser(USER_ID, request);
        }

        @Test
        @DisplayName("success — email is available, returns updated user")
        void updateUser_success() {
            User updatedUser = new User(USER_ID, "Alice", "Updated", "newemail@example.com", CREATED_AT);

            when(repository.findById(USER_ID)).thenReturn(Optional.of(existingUser));
            when(repository.findByEmail("newemail@example.com")).thenReturn(Optional.empty());
            when(repository.updateUser(USER_ID, request)).thenReturn(updatedUser);

            User result = service.updateUser(USER_ID, request);

            assertSame(updatedUser, result);
            verify(repository).updateUser(USER_ID, request);
        }
    }

    // =========================================================================
    // deleteUser
    // =========================================================================

    @Nested
    @DisplayName("deleteUser")
    class DeleteUserTests {

        /**
         * Validates: Requirement 4.4 — unknown userId → HTTP 404 NOT_FOUND
         */
        @Test
        @DisplayName("not found — throws NotFoundException")
        void deleteUser_notFound_throwsNotFound() {
            when(repository.findById(USER_ID)).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class, () -> service.deleteUser(USER_ID));

            verify(repository, never()).deleteUser(USER_ID);
        }

        @Test
        @DisplayName("success — user exists, deleteUser called, no exception thrown")
        void deleteUser_success() {
            when(repository.findById(USER_ID)).thenReturn(Optional.of(existingUser));

            service.deleteUser(USER_ID); // must not throw

            verify(repository).deleteUser(USER_ID);
        }
    }
}
