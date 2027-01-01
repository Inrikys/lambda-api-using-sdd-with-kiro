package com.example.usersapi.repository;

import com.example.usersapi.exception.ConflictException;
import com.example.usersapi.exception.NotFoundException;
import com.example.usersapi.exception.UnauthorizedException;
import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.ErrorDetail;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminCreateUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminCreateUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminDeleteUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminSetUserPasswordRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUpdateUserAttributesRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidParameterException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ListUsersRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ListUsersResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.MessageActionType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cognito-backed implementation of {@link UserRepository}.
 *
 * <p>All user data is stored exclusively in the Cognito User Pool — no
 * secondary database is used (Requirements 10.1, 10.3). This class is
 * responsible for:
 * <ul>
 *   <li>Constructing and issuing Cognito Admin API calls.</li>
 *   <li>Mapping Cognito attribute lists to {@link User} domain objects.</li>
 *   <li>Translating Cognito SDK exceptions to domain exceptions (Req 10.5).</li>
 * </ul>
 *
 * <p>The {@link CognitoIdentityProviderClient} is initialised from environment
 * variables {@code COGNITO_USER_POOL_ID} and {@code AWS_REGION_NAME}.</p>
 */
public class CognitoUserRepository implements UserRepository {

    private static final Logger log = LoggerFactory.getLogger(CognitoUserRepository.class);

    private static final DateTimeFormatter ISO_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx").withZone(ZoneOffset.UTC);

    private final CognitoIdentityProviderClient cognitoClient;
    private final String userPoolId;

    /**
     * Initialises the repository from environment variables.
     *
     * <p>Reads {@code COGNITO_USER_POOL_ID} and {@code AWS_REGION_NAME} at
     * construction time so that the values are fixed for the lifetime of the
     * Lambda execution environment.</p>
     */
    public CognitoUserRepository() {
        this.userPoolId = System.getenv("COGNITO_USER_POOL_ID");
        String region = System.getenv("AWS_REGION_NAME");
        this.cognitoClient = CognitoIdentityProviderClient.builder()
                .region(Region.of(region))
                .build();
    }

    /**
     * Package-private constructor used by unit tests to inject a mock client.
     *
     * @param cognitoClient pre-configured SDK client (may be a mock)
     * @param userPoolId    the User Pool ID to operate against
     */
    CognitoUserRepository(CognitoIdentityProviderClient cognitoClient, String userPoolId) {
        this.cognitoClient = cognitoClient;
        this.userPoolId = userPoolId;
    }

    // -------------------------------------------------------------------------
    // UserRepository implementation
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Two-step Cognito flow (Requirement 1.6, A2):
     * <ol>
     *   <li>{@code AdminCreateUser} with {@code MessageAction=SUPPRESS} to avoid
     *       sending invitation emails.</li>
     *   <li>{@code AdminSetUserPassword} with {@code Permanent=true} to set the
     *       caller-supplied password permanently.</li>
     * </ol>
     * Maps the response {@code sub} attribute to {@link User#getId()} and
     * {@code UserCreateDate} to {@link User#getCreatedAt()} (Requirements 10.1, 10.2).
     */
    @Override
    public User createUser(CreateUserRequest request) {
        try {
            // Step 1 — create the user record, suppressing the welcome email
            AdminCreateUserRequest createRequest = AdminCreateUserRequest.builder()
                    .userPoolId(userPoolId)
                    .username(request.getEmail())
                    .messageAction(MessageActionType.SUPPRESS)
                    .userAttributes(
                            AttributeType.builder().name("given_name").value(request.getFirstName()).build(),
                            AttributeType.builder().name("family_name").value(request.getLastName()).build(),
                            AttributeType.builder().name("email").value(request.getEmail()).build()
                    )
                    .build();

            AdminCreateUserResponse createResponse = cognitoClient.adminCreateUser(createRequest);

            // Step 2 — set a permanent password so the user can log in immediately
            AdminSetUserPasswordRequest passwordRequest = AdminSetUserPasswordRequest.builder()
                    .userPoolId(userPoolId)
                    .username(request.getEmail())
                    .password(request.getPassword())
                    .permanent(true)
                    .build();

            cognitoClient.adminSetUserPassword(passwordRequest);

            // Map response attributes to domain User
            List<AttributeType> attrs = createResponse.user().attributes();
            String id = mapAttributes(attrs, "sub");
            String createdAt = ISO_FORMATTER.format(createResponse.user().userCreateDate());

            log.info("User created in Cognito: userId={}", id);
            return new User(id, request.getFirstName(), request.getLastName(), request.getEmail(), createdAt);

        } catch (UsernameExistsException e) {
            throw new ConflictException("email");
        } catch (InvalidParameterException e) {
            throw new ValidationException(List.of(new ErrorDetail("request", e.getMessage())));
        } catch (NotAuthorizedException e) {
            throw new UnauthorizedException();
        } catch (CognitoIdentityProviderException e) {
            log.error("Cognito error during createUser: {}", e.getMessage(), e);
            throw new RuntimeException("Cognito error", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>Calls {@code AdminGetUser} with the userId as the Cognito username (the
     * Cognito {@code sub}). Returns {@code Optional.empty()} when Cognito throws
     * {@code UserNotFoundException} (Requirements 2.1, 2.4, 10.2).</p>
     */
    @Override
    public Optional<User> findById(String userId) {
        try {
            AdminGetUserRequest getRequest = AdminGetUserRequest.builder()
                    .userPoolId(userPoolId)
                    .username(userId)
                    .build();

            AdminGetUserResponse response = cognitoClient.adminGetUser(getRequest);

            List<AttributeType> attrs = response.userAttributes();
            String id = mapAttributes(attrs, "sub");
            String firstName = mapAttributes(attrs, "given_name");
            String lastName = mapAttributes(attrs, "family_name");
            String email = mapAttributes(attrs, "email");
            String createdAt = ISO_FORMATTER.format(response.userCreateDate());

            return Optional.of(new User(id, firstName, lastName, email, createdAt));

        } catch (UserNotFoundException e) {
            return Optional.empty();
        } catch (NotAuthorizedException e) {
            throw new UnauthorizedException();
        } catch (CognitoIdentityProviderException e) {
            log.error("Cognito error during findById: userId={}, error={}", userId, e.getMessage(), e);
            throw new RuntimeException("Cognito error", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>Calls {@code ListUsers} with the filter {@code email = "<email>"}
     * (Requirements 1.4, 3.5). Returns the first matching user or
     * {@code Optional.empty()} when the list is empty.</p>
     */
    @Override
    public Optional<User> findByEmail(String email) {
        try {
            ListUsersRequest listRequest = ListUsersRequest.builder()
                    .userPoolId(userPoolId)
                    .filter("email = \"" + email + "\"")
                    .build();

            ListUsersResponse listResponse = cognitoClient.listUsers(listRequest);

            return listResponse.users().stream()
                    .findFirst()
                    .map(this::mapUserType);

        } catch (InvalidParameterException e) {
            throw new ValidationException(List.of(new ErrorDetail("request", e.getMessage())));
        } catch (NotAuthorizedException e) {
            throw new UnauthorizedException();
        } catch (CognitoIdentityProviderException e) {
            log.error("Cognito error during findByEmail: email={}, error={}", email, e.getMessage(), e);
            throw new RuntimeException("Cognito error", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>Builds the attribute list from only the non-null fields of
     * {@code request}, then calls {@code AdminUpdateUserAttributes}
     * (Requirements 3.1, 3.2, 10.5). Retrieves and returns the updated record
     * via {@link #findById(String)}.</p>
     */
    @Override
    public User updateUser(String userId, UpdateUserRequest request) {
        try {
            List<AttributeType> attributes = new ArrayList<>();
            if (request.getFirstName() != null) {
                attributes.add(AttributeType.builder().name("given_name").value(request.getFirstName()).build());
            }
            if (request.getLastName() != null) {
                attributes.add(AttributeType.builder().name("family_name").value(request.getLastName()).build());
            }
            if (request.getEmail() != null) {
                attributes.add(AttributeType.builder().name("email").value(request.getEmail()).build());
            }

            AdminUpdateUserAttributesRequest updateRequest = AdminUpdateUserAttributesRequest.builder()
                    .userPoolId(userPoolId)
                    .username(userId)
                    .userAttributes(attributes)
                    .build();

            cognitoClient.adminUpdateUserAttributes(updateRequest);

            log.info("User attributes updated in Cognito: userId={}", userId);
            return findById(userId).orElseThrow(NotFoundException::new);

        } catch (UserNotFoundException e) {
            throw new NotFoundException();
        } catch (InvalidParameterException e) {
            throw new ValidationException(List.of(new ErrorDetail("request", e.getMessage())));
        } catch (NotAuthorizedException e) {
            throw new UnauthorizedException();
        } catch (CognitoIdentityProviderException e) {
            log.error("Cognito error during updateUser: userId={}, error={}", userId, e.getMessage(), e);
            throw new RuntimeException("Cognito error", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>Calls {@code AdminDeleteUser} using {@code userId} as the Cognito username
     * (Requirements 4.1, 4.2, 10.4).</p>
     */
    @Override
    public void deleteUser(String userId) {
        try {
            AdminDeleteUserRequest deleteRequest = AdminDeleteUserRequest.builder()
                    .userPoolId(userPoolId)
                    .username(userId)
                    .build();

            cognitoClient.adminDeleteUser(deleteRequest);

            log.info("User deleted from Cognito: userId={}", userId);

        } catch (UserNotFoundException e) {
            throw new NotFoundException();
        } catch (NotAuthorizedException e) {
            throw new UnauthorizedException();
        } catch (CognitoIdentityProviderException e) {
            log.error("Cognito error during deleteUser: userId={}, error={}", userId, e.getMessage(), e);
            throw new RuntimeException("Cognito error", e);
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    /**
     * Extracts the value of the named attribute from the list, or {@code null}
     * if no attribute with that name is present.
     *
     * @param attrs list of Cognito {@link AttributeType} entries
     * @param name  the attribute name to look up (e.g. {@code "sub"}, {@code "email"})
     * @return the attribute value, or {@code null} if not found
     */
    private String mapAttributes(List<AttributeType> attrs, String name) {
        if (attrs == null) {
            return null;
        }
        return attrs.stream()
                .filter(a -> name.equals(a.name()))
                .map(AttributeType::value)
                .findFirst()
                .orElse(null);
    }

    /**
     * Maps a {@link UserType} (returned by {@code ListUsers}) to a {@link User}.
     *
     * <p>{@link UserType} does not expose {@code userCreateDate} through the
     * standard attribute list — it is available as {@code UserType#userCreateDate()}.
     * The {@code sub} is read from the attributes list as with all other calls.</p>
     *
     * @param userType the Cognito {@link UserType} record
     * @return the mapped domain {@link User}
     */
    private User mapUserType(UserType userType) {
        List<AttributeType> attrs = userType.attributes();
        String id = mapAttributes(attrs, "sub");
        String firstName = mapAttributes(attrs, "given_name");
        String lastName = mapAttributes(attrs, "family_name");
        String email = mapAttributes(attrs, "email");
        String createdAt = ISO_FORMATTER.format(userType.userCreateDate());
        return new User(id, firstName, lastName, email, createdAt);
    }
}
