package com.example.usersapi.handler;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.exception.ConflictException;
import com.example.usersapi.model.ConflictError;
import com.example.usersapi.model.ErrorDetail;
import com.example.usersapi.model.User;
import com.example.usersapi.model.ValidationError;
import com.example.usersapi.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CreateUserHandler}.
 *
 * <p>The production Cognito dependency is replaced by a mocked {@link UserService}.
 * All tests drive the handler via {@link APIGatewayV2HTTPEvent} and assert on the
 * returned {@link APIGatewayV2HTTPResponse}.
 *
 * <p>Validates: Requirements 1.1, 1.2, 1.4, 1.5
 */
@ExtendWith(MockitoExtension.class)
class CreateUserHandlerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private UserService userService;

    private CreateUserHandler handler;

    @BeforeEach
    void setUp() {
        handler = new CreateUserHandler(userService);
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    /**
     * Builds an {@link APIGatewayV2HTTPEvent} with the given body and a minimal
     * but valid request context (requestId, HTTP method, path) so the handler's
     * logging code does not encounter nulls.
     */
    private static APIGatewayV2HTTPEvent buildEvent(String body) {
        APIGatewayV2HTTPEvent.RequestContext.Http http =
                APIGatewayV2HTTPEvent.RequestContext.Http.builder()
                        .withMethod("POST")
                        .withPath("/v1/users")
                        .build();

        APIGatewayV2HTTPEvent.RequestContext context =
                APIGatewayV2HTTPEvent.RequestContext.builder()
                        .withRequestId("test-request-id")
                        .withHttp(http)
                        .build();

        return APIGatewayV2HTTPEvent.builder()
                .withBody(body)
                .withRequestContext(context)
                .build();
    }

    /** Convenience: a fully valid CreateUserRequest body. */
    private static String validBody() {
        return """
                {
                  "firstName": "Jane",
                  "lastName": "Doe",
                  "email": "jane.doe@example.com",
                  "password": "P@ssword1"
                }
                """;
    }

    // -------------------------------------------------------------------------
    // Test groups
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("POST /users — successful creation (Req 1.1, 1.2)")
    class SuccessfulCreation {

        private User createdUser;
        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            createdUser = new User(
                    "550e8400-e29b-41d4-a716-446655440000",
                    "Jane",
                    "Doe",
                    "jane.doe@example.com",
                    "2024-06-01T12:00:00+00:00"
            );
            when(userService.createUser(any())).thenReturn(createdUser);

            response = handler.handleRequest(buildEvent(validBody()), null);
        }

        @Test
        @DisplayName("returns HTTP 201 (Req 1.1)")
        void returns201() {
            assertEquals(201, response.getStatusCode());
        }

        @Test
        @DisplayName("response body contains correct User fields (Req 1.2)")
        void bodyContainsCorrectUserFields() throws Exception {
            User returned = MAPPER.readValue(response.getBody(), User.class);

            assertEquals(createdUser.getId(), returned.getId());
            assertEquals(createdUser.getFirstName(), returned.getFirstName());
            assertEquals(createdUser.getLastName(), returned.getLastName());
            assertEquals(createdUser.getEmail(), returned.getEmail());
            assertEquals(createdUser.getCreatedAt(), returned.getCreatedAt());
        }

        @Test
        @DisplayName("Location header contains the new user's id (Req 1.1)")
        void locationHeaderContainsUserId() {
            Map<String, String> headers = response.getHeaders();
            assertNotNull(headers, "headers must not be null");

            // The header key may be "Location" (as set by ResponseBuilder) or
            // "location" depending on HTTP normalisation. Check both forms.
            String location = headers.getOrDefault("Location",
                    headers.getOrDefault("location", null));

            assertNotNull(location, "Location header must be present");
            assertTrue(location.contains(createdUser.getId()),
                    "Location header must contain the user id; got: " + location);
        }
    }

    @Nested
    @DisplayName("POST /users — duplicate email (Req 1.4)")
    class ConflictScenario {

        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            when(userService.createUser(any()))
                    .thenThrow(new ConflictException("email"));

            response = handler.handleRequest(buildEvent(validBody()), null);
        }

        @Test
        @DisplayName("returns HTTP 409")
        void returns409() {
            assertEquals(409, response.getStatusCode());
        }

        @Test
        @DisplayName("body has code=CONFLICT and field=email")
        void bodyHasConflictCodeAndEmailField() throws Exception {
            ConflictError error = MAPPER.readValue(response.getBody(), ConflictError.class);

            assertEquals("CONFLICT", error.getCode());
            assertEquals("email", error.getField());
        }
    }

    @Nested
    @DisplayName("POST /users — missing required fields → 422 (Req 1.5)")
    class ValidationErrorForMissingFields {

        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            // Body that omits all required fields
            String incompleteBody = "{}";
            response = handler.handleRequest(buildEvent(incompleteBody), null);
        }

        @Test
        @DisplayName("returns HTTP 422")
        void returns422() {
            assertEquals(422, response.getStatusCode());
        }

        @Test
        @DisplayName("body has code=VALIDATION_ERROR and non-empty errors array")
        void bodyHasValidationErrorCodeAndErrors() throws Exception {
            ValidationError error = MAPPER.readValue(response.getBody(), ValidationError.class);

            assertEquals("VALIDATION_ERROR", error.getCode());
            assertNotNull(error.getErrors(), "errors array must not be null");
            assertTrue(error.getErrors().size() > 0,
                    "errors array must contain at least one entry");
        }
    }

    @Nested
    @DisplayName("POST /users — invalid JSON body → 422 (Req 1.5 / 5.6)")
    class ValidationErrorForInvalidJson {

        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            response = handler.handleRequest(buildEvent("not valid json"), null);
        }

        @Test
        @DisplayName("returns HTTP 422")
        void returns422() {
            assertEquals(422, response.getStatusCode());
        }

        @Test
        @DisplayName("body has code=VALIDATION_ERROR and error field=body")
        void bodyHasValidationErrorWithBodyField() throws Exception {
            ValidationError error = MAPPER.readValue(response.getBody(), ValidationError.class);

            assertEquals("VALIDATION_ERROR", error.getCode());
            assertNotNull(error.getErrors(), "errors array must not be null");

            boolean hasBodyField = error.getErrors().stream()
                    .map(ErrorDetail::getField)
                    .anyMatch("body"::equals);

            assertTrue(hasBodyField,
                    "errors array must contain an entry with field='body'");
        }
    }
}
