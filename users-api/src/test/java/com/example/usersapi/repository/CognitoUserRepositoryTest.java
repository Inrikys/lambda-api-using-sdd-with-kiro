package com.example.usersapi.repository;

import com.example.usersapi.exception.ConflictException;
import com.example.usersapi.exception.NotFoundException;
import com.example.usersapi.exception.UnauthorizedException;
import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminCreateUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminCreateUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminDeleteUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminDeleteUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminSetUserPasswordRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminSetUserPasswordResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUpdateUserAttributesRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUpdateUserAttributesResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidParameterException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ListUsersRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ListUsersResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CognitoUserRepository}.
 *
 * <p>All tests use the package-private constructor to inject a mocked
 * {@link CognitoIdentityProviderClient}. No real AWS calls are made.
 *
 * <p>Validates: Requirements 1.6, 2.4, 3.2, 4.2, 10.1, 10.2, 10.4, 10.5
 */
@ExtendWith(MockitoExtension.class)
class CognitoUserRepositoryTest {

    private static final String USER_POOL_ID = "us-east-1_testPool";
    private static final String USER_ID      = "550e8400-e29b-41d4-a716-446655440000";
    private static final String EMAIL        = "john.doe@example.com";
    private static final String FIRST_NAME   = "John";
    private static final String LAST_NAME    = "Doe";
    private static final Instant CREATED_AT  = Instant.parse("2024-06-01T12:00:00Z");

    @Mock
    private CognitoIdentityProviderClient cognitoClient;

    private CognitoUserRepository repository;

    @BeforeEach
    void setUp() {
        repository = new CognitoUserRepository(cognitoClient, USER_POOL_ID);
    }

    // =========================================================================
    // Helper factories
    // =========================================================================

    private List<AttributeType> userAttributes() {
        return List.of(
                AttributeType.builder().name("sub").value(USER_ID).build(),
                AttributeType.builder().name("given_name").value(FIRST_NAME).build(),
                AttributeType.builder().name("family_name").value(LAST_NAME).build(),
                AttributeType.builder().name("email").value(EMAIL).build()
        );
    }

    private AdminCreateUserResponse createUserResponse() {
        UserType userType = UserType.builder()
                .attributes(userAttributes())
                .userCreateDate(CREATED_AT)
                .build();
        return AdminCreateUserResponse.builder()
                .user(userType)
                .build();
    }

    private AdminGetUserResponse getAdminGetUserResponse() {
        return AdminGetUserResponse.builder()
                .userAttributes(userAttributes())
                .userCreateDate(CREATED_AT)
                .build();
    }

    private CreateUserRequest createRequest() {
        CreateUserRequest req = new CreateUserRequest();
        req.setFirstName(FIRST_NAME);
        req.setLastName(LAST_NAME);
        req.setEmail(EMAIL);
        req.setPassword("Secret123");
        return req;
    }

    // =========================================================================
    // createUser
    // =========================================================================

    @Nested
    class CreateUser {

        @Test
        void mapsResponseAttributesToUser() {
            when(cognitoClient.adminCreateUser(any(AdminCreateUserRequest.class)))
                    .thenReturn(createUserResponse());
            when(cognitoClient.adminSetUserPassword(any(AdminSetUserPasswordRequest.class)))
                    .thenReturn(AdminSetUserPasswordResponse.builder().build());

            User user = repository.createUser(createRequest());

            assertNotNull(user);
            assertEquals(USER_ID,     user.getId());
            assertEquals(FIRST_NAME,  user.getFirstName());
            assertEquals(LAST_NAME,   user.getLastName());
            assertEquals(EMAIL,       user.getEmail());
            assertNotNull(user.getCreatedAt());
            assertTrue(user.getCreatedAt().startsWith("2024-06-01T"),
                    "createdAt should be an ISO-8601 timestamp starting with 2024-06-01T");
        }

        @Test
        void invokesAdminSetUserPasswordWithPermanentTrue() {
            when(cognitoClient.adminCreateUser(any(AdminCreateUserRequest.class)))
                    .thenReturn(createUserResponse());
            when(cognitoClient.adminSetUserPassword(any(AdminSetUserPasswordRequest.class)))
                    .thenReturn(AdminSetUserPasswordResponse.builder().build());

            repository.createUser(createRequest());

            ArgumentCaptor<AdminSetUserPasswordRequest> captor =
                    ArgumentCaptor.forClass(AdminSetUserPasswordRequest.class);
            verify(cognitoClient).adminSetUserPassword(captor.capture());
            assertTrue(captor.getValue().permanent(), "password must be set as permanent");
        }

        @Test
        void throwsConflictExceptionOnUsernameExistsException() {
            when(cognitoClient.adminCreateUser(any(AdminCreateUserRequest.class)))
                    .thenThrow(UsernameExistsException.builder().message("exists").build());

            ConflictException ex = assertThrows(ConflictException.class,
                    () -> repository.createUser(createRequest()));
            assertEquals("email", ex.getField());
        }

        @Test
        void throwsValidationExceptionOnInvalidParameterException() {
            when(cognitoClient.adminCreateUser(any(AdminCreateUserRequest.class)))
                    .thenThrow(InvalidParameterException.builder().message("bad param").build());

            assertThrows(ValidationException.class,
                    () -> repository.createUser(createRequest()));
        }

        @Test
        void throwsUnauthorizedExceptionOnNotAuthorizedException() {
            when(cognitoClient.adminCreateUser(any(AdminCreateUserRequest.class)))
                    .thenThrow(NotAuthorizedException.builder().message("not auth").build());

            assertThrows(UnauthorizedException.class,
                    () -> repository.createUser(createRequest()));
        }

        @Test
        void throwsRuntimeExceptionOnOtherCognitoException() {
            CognitoIdentityProviderException cause =
                    (CognitoIdentityProviderException) CognitoIdentityProviderException.builder()
                            .message("unexpected")
                            .build();
            when(cognitoClient.adminCreateUser(any(AdminCreateUserRequest.class)))
                    .thenThrow(cause);

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> repository.createUser(createRequest()));
            assertInstanceOf(RuntimeException.class, ex);
        }
    }

    // =========================================================================
    // findById
    // =========================================================================

    @Nested
    class FindById {

        @Test
        void mapsAdminGetUserResponseToUser() {
            when(cognitoClient.adminGetUser(any(AdminGetUserRequest.class)))
                    .thenReturn(getAdminGetUserResponse());

            Optional<User> result = repository.findById(USER_ID);

            assertTrue(result.isPresent());
            User user = result.get();
            assertEquals(USER_ID,    user.getId());
            assertEquals(FIRST_NAME, user.getFirstName());
            assertEquals(LAST_NAME,  user.getLastName());
            assertEquals(EMAIL,      user.getEmail());
            assertNotNull(user.getCreatedAt());
        }

        @Test
        void returnsEmptyOptionalWhenUserNotFound() {
            when(cognitoClient.adminGetUser(any(AdminGetUserRequest.class)))
                    .thenThrow(UserNotFoundException.builder().message("not found").build());

            Optional<User> result = repository.findById(USER_ID);

            assertTrue(result.isEmpty());
        }
    }

    // =========================================================================
    // findByEmail
    // =========================================================================

    @Nested
    class FindByEmail {

        @Test
        void returnsFirstUserWhenListIsNonEmpty() {
            UserType userType = UserType.builder()
                    .attributes(userAttributes())
                    .userCreateDate(CREATED_AT)
                    .build();
            ListUsersResponse response = ListUsersResponse.builder()
                    .users(List.of(userType))
                    .build();
            when(cognitoClient.listUsers(any(ListUsersRequest.class))).thenReturn(response);

            Optional<User> result = repository.findByEmail(EMAIL);

            assertTrue(result.isPresent());
            User user = result.get();
            assertEquals(USER_ID,    user.getId());
            assertEquals(FIRST_NAME, user.getFirstName());
            assertEquals(LAST_NAME,  user.getLastName());
            assertEquals(EMAIL,      user.getEmail());
        }

        @Test
        void returnsEmptyOptionalWhenListIsEmpty() {
            ListUsersResponse response = ListUsersResponse.builder()
                    .users(List.of())
                    .build();
            when(cognitoClient.listUsers(any(ListUsersRequest.class))).thenReturn(response);

            Optional<User> result = repository.findByEmail(EMAIL);

            assertTrue(result.isEmpty());
        }
    }

    // =========================================================================
    // updateUser
    // =========================================================================

    @Nested
    class UpdateUser {

        @Test
        void updatesAttributesAndReturnsRefreshedUser() {
            when(cognitoClient.adminUpdateUserAttributes(any(AdminUpdateUserAttributesRequest.class)))
                    .thenReturn(AdminUpdateUserAttributesResponse.builder().build());
            when(cognitoClient.adminGetUser(any(AdminGetUserRequest.class)))
                    .thenReturn(getAdminGetUserResponse());

            UpdateUserRequest req = new UpdateUserRequest("Jane", null, null);
            User user = repository.updateUser(USER_ID, req);

            // The returned user is sourced from the mock adminGetUser response,
            // which still returns FIRST_NAME ("John") — that is correct because
            // we want to test that the refresh call happens and the returned User
            // is populated from the Cognito response, not from the request object.
            assertNotNull(user);
            assertEquals(USER_ID, user.getId());
            assertEquals(EMAIL,   user.getEmail());
            assertNotNull(user.getCreatedAt());

            verify(cognitoClient).adminUpdateUserAttributes(any(AdminUpdateUserAttributesRequest.class));
            verify(cognitoClient).adminGetUser(any(AdminGetUserRequest.class));
        }
    }

    // =========================================================================
    // deleteUser
    // =========================================================================

    @Nested
    class DeleteUser {

        @Test
        void deletesUserWithoutException() {
            when(cognitoClient.adminDeleteUser(any(AdminDeleteUserRequest.class)))
                    .thenReturn(AdminDeleteUserResponse.builder().build());

            assertDoesNotThrow(() -> repository.deleteUser(USER_ID));

            verify(cognitoClient).adminDeleteUser(any(AdminDeleteUserRequest.class));
        }

        @Test
        void throwsNotFoundExceptionWhenUserDoesNotExist() {
            when(cognitoClient.adminDeleteUser(any(AdminDeleteUserRequest.class)))
                    .thenThrow(UserNotFoundException.builder().message("not found").build());

            assertThrows(NotFoundException.class, () -> repository.deleteUser(USER_ID));
        }
    }
}
