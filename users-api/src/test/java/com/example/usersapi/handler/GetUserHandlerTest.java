package com.example.usersapi.handler;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.exception.NotFoundException;
import com.example.usersapi.model.NotFoundError;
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
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link GetUserHandler}.
 *
 * <p>The production Cognito dependency is replaced by a mocked {@link UserService}.
 * All tests drive the handler via {@link APIGatewayV2HTTPEvent} and assert on the
 * returned {@link APIGatewayV2HTTPResponse}.
 *
 * <p>Validates: Requirements 2.1, 2.3, 5.5
 */
@ExtendWith(MockitoExtension.class)
class GetUserHandlerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String VALID_USER_ID = "550e8400-e29b-41d4-a716-446655440000";

    @Mock
    private UserService userService;

    private GetUserHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GetUserHandler(userService);
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    /**
     * Builds an {@link APIGatewayV2HTTPEvent} with the given userId path parameter
     * and a minimal but valid request context (requestId, HTTP method, path) so the
     * handler's logging code does not encounter nulls.
     */
    private static APIGatewayV2HTTPEvent buildEvent(String userId) {
        APIGatewayV2HTTPEvent.RequestContext.Http http =
                APIGatewayV2HTTPEvent.RequestContext.Http.builder()
                        .withMethod("GET")
                        .withPath("/v1/users/" + userId)
                        .build();

        APIGatewayV2HTTPEvent.RequestContext context =
                APIGatewayV2HTTPEvent.RequestContext.builder()
                        .withRequestId("test-request-id")
                        .withHttp(http)
                        .build();

        return APIGatewayV2HTTPEvent.builder()
                .withPathParameters(Map.of("userId", userId))
                .withRequestContext(context)
                .build();
    }

    // -------------------------------------------------------------------------
    // Test groups
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("GET /users/{userId} — successful retrieval (Req 2.1)")
    class SuccessfulRetrieval {

        private User expectedUser;
        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            expectedUser = new User(
                    VALID_USER_ID,
                    "Jane",
                    "Doe",
                    "jane.doe@example.com",
                    "2024-06-01T12:00:00+00:00"
            );
            when(userService.getUserById(VALID_USER_ID)).thenReturn(expectedUser);

            response = handler.handleRequest(buildEvent(VALID_USER_ID), null);
        }

        @Test
        @DisplayName("returns HTTP 200 (Req 2.1)")
        void returns200() {
            assertEquals(200, response.getStatusCode());
        }

        @Test
        @DisplayName("response body contains correct User fields (Req 2.1)")
        void bodyContainsCorrectUserFields() throws Exception {
            User returned = MAPPER.readValue(response.getBody(), User.class);

            assertEquals(expectedUser.getId(), returned.getId());
            assertEquals(expectedUser.getFirstName(), returned.getFirstName());
            assertEquals(expectedUser.getLastName(), returned.getLastName());
            assertEquals(expectedUser.getEmail(), returned.getEmail());
            assertEquals(expectedUser.getCreatedAt(), returned.getCreatedAt());
        }
    }

    @Nested
    @DisplayName("GET /users/{userId} — user not found (Req 2.3)")
    class NotFoundScenario {

        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            when(userService.getUserById(VALID_USER_ID))
                    .thenThrow(new NotFoundException());

            response = handler.handleRequest(buildEvent(VALID_USER_ID), null);
        }

        @Test
        @DisplayName("returns HTTP 404 (Req 2.3)")
        void returns404() {
            assertEquals(404, response.getStatusCode());
        }

        @Test
        @DisplayName("body has code=NOT_FOUND (Req 2.3)")
        void bodyHasNotFoundCode() throws Exception {
            NotFoundError error = MAPPER.readValue(response.getBody(), NotFoundError.class);

            assertEquals("NOT_FOUND", error.getCode());
            assertNotNull(error.getMessage(), "message must not be null");
        }
    }

    @Nested
    @DisplayName("GET /users/{userId} — invalid UUID path param (Req 5.5)")
    class InvalidUuidScenario {

        private APIGatewayV2HTTPResponse response;

        @BeforeEach
        void arrange() {
            response = handler.handleRequest(buildEvent("not-a-uuid"), null);
        }

        @Test
        @DisplayName("returns HTTP 422 (Req 5.5)")
        void returns422() {
            assertEquals(422, response.getStatusCode());
        }

        @Test
        @DisplayName("body has code=VALIDATION_ERROR (Req 5.5)")
        void bodyHasValidationErrorCode() throws Exception {
            ValidationError error = MAPPER.readValue(response.getBody(), ValidationError.class);

            assertEquals("VALIDATION_ERROR", error.getCode());
        }

        @Test
        @DisplayName("errors array mentions userId (Req 5.5)")
        void errorsArrayMentionsUserId() throws Exception {
            ValidationError error = MAPPER.readValue(response.getBody(), ValidationError.class);

            assertNotNull(error.getErrors(), "errors array must not be null");
            assertTrue(error.getErrors().size() > 0, "errors array must not be empty");

            boolean mentionsUserId = error.getErrors().stream()
                    .anyMatch(e -> "userId".equals(e.getField())
                            || (e.getMessage() != null && e.getMessage().contains("userId")));

            assertTrue(mentionsUserId,
                    "errors array must contain an entry referencing userId; got: " + error.getErrors());
        }
    }
}
