package com.example.usersapi.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.ErrorDetail;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;
import com.example.usersapi.repository.CognitoUserRepository;
import com.example.usersapi.service.UserService;
import com.example.usersapi.service.UserServiceImpl;
import com.example.usersapi.util.ExceptionMapper;
import com.example.usersapi.util.JsonUtil;
import com.example.usersapi.util.ResponseBuilder;
import com.example.usersapi.validator.UserRequestValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Lambda handler for {@code PUT /users/{userId}}.
 *
 * <p>Validates the {@code userId} path parameter and request body, delegates to
 * {@link UserService}, and returns HTTP 200 with the updated user as a JSON body
 * (Requirements 3.1, 3.4, 3.5, 3.6, 3.7).
 *
 * <p>All exceptions are delegated to {@link ExceptionMapper#toResponse(Throwable)}.
 * Passwords are never logged.
 */
public class UpdateUserHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private static final Logger log = LoggerFactory.getLogger(UpdateUserHandler.class);

    private final UserService service;

    /**
     * Default constructor used by the Lambda runtime. Wires the full production
     * dependency graph.
     */
    public UpdateUserHandler() {
        this.service = new UserServiceImpl(new CognitoUserRepository());
    }

    /**
     * Constructor for test injection.
     *
     * @param service the service to use in place of the production implementation
     */
    UpdateUserHandler(UserService service) {
        this.service = service;
    }

    /**
     * Handles a {@code PUT /users/{userId}} invocation.
     *
     * <ol>
     *   <li>Logs request start (method, path, requestId) — passwords are never logged.</li>
     *   <li>Extracts {@code userId} from path parameters.</li>
     *   <li>Validates {@code userId} as a well-formed UUID via
     *       {@link UserRequestValidator#validateUserId(String)}; throws
     *       {@link ValidationException} on failure.</li>
     *   <li>Deserializes the body to {@link UpdateUserRequest} via
     *       {@link JsonUtil#deserialize(String, Class)}.</li>
     *   <li>Validates the body fields via
     *       {@link UserRequestValidator#validateUpdate(UpdateUserRequest)};
     *       throws {@link ValidationException} when the list is non-empty.</li>
     *   <li>Delegates to {@link UserService#updateUser(String, UpdateUserRequest)}.</li>
     *   <li>Returns HTTP 200 with the updated {@link User} JSON body.</li>
     * </ol>
     *
     * @param event   the API Gateway HTTP event
     * @param context the Lambda execution context
     * @return an {@link APIGatewayV2HTTPResponse} — 200 on success, or an error
     *         response via {@link ExceptionMapper}
     */
    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context context) {
        String requestId = event.getRequestContext() != null
                ? event.getRequestContext().getRequestId()
                : "unknown";
        String method = event.getRequestContext() != null
                ? event.getRequestContext().getHttp().getMethod()
                : "PUT";
        String path = event.getRequestContext() != null
                ? event.getRequestContext().getHttp().getPath()
                : "/v1/users/{userId}";

        log.info("Request received: method={}, path={}, requestId={}", method, path, requestId);

        try {
            String userId = event.getPathParameters() != null
                    ? event.getPathParameters().get("userId")
                    : null;

            UserRequestValidator.validateUserId(userId);

            UpdateUserRequest req = JsonUtil.deserialize(event.getBody(), UpdateUserRequest.class);

            List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);
            if (!errors.isEmpty()) {
                throw new ValidationException(errors);
            }

            User user = service.updateUser(userId, req);

            APIGatewayV2HTTPResponse response = ResponseBuilder.ok(user);
            log.info("Response: status=200, requestId={}", requestId);
            return response;

        } catch (Exception e) {
            log.error("Exception handling request: requestId={}, class={}, message={}",
                    requestId, e.getClass().getSimpleName(), e.getMessage());
            return ExceptionMapper.toResponse(e);
        }
    }
}
