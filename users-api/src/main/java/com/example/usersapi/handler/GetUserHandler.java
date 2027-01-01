package com.example.usersapi.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.model.User;
import com.example.usersapi.repository.CognitoUserRepository;
import com.example.usersapi.service.UserService;
import com.example.usersapi.service.UserServiceImpl;
import com.example.usersapi.util.ExceptionMapper;
import com.example.usersapi.util.ResponseBuilder;
import com.example.usersapi.validator.UserRequestValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lambda handler for {@code GET /users/{userId}}.
 *
 * <p>Validates the {@code userId} path parameter, delegates to {@link UserService},
 * and returns HTTP 200 with the user as a JSON body (Requirements 2.1, 2.3, 5.5).
 *
 * <p>All exceptions are delegated to {@link ExceptionMapper#toResponse(Throwable)}.
 */
public class GetUserHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private static final Logger log = LoggerFactory.getLogger(GetUserHandler.class);

    private final UserService service;

    /**
     * Default constructor used by the Lambda runtime. Wires the full production
     * dependency graph.
     */
    public GetUserHandler() {
        this.service = new UserServiceImpl(new CognitoUserRepository());
    }

    /**
     * Constructor for test injection.
     *
     * @param service the service to use in place of the production implementation
     */
    GetUserHandler(UserService service) {
        this.service = service;
    }

    /**
     * Handles a {@code GET /users/{userId}} invocation.
     *
     * <ol>
     *   <li>Logs request start (method, path, requestId).</li>
     *   <li>Extracts {@code userId} from path parameters.</li>
     *   <li>Validates {@code userId} as a well-formed UUID via
     *       {@link UserRequestValidator#validateUserId(String)}; throws
     *       {@link com.example.usersapi.exception.ValidationException} on failure.</li>
     *   <li>Delegates to {@link UserService#getUserById(String)}.</li>
     *   <li>Returns HTTP 200 with the {@link User} JSON body.</li>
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
                : "GET";
        String path = event.getRequestContext() != null
                ? event.getRequestContext().getHttp().getPath()
                : "/v1/users/{userId}";

        log.info("Request received: method={}, path={}, requestId={}", method, path, requestId);

        try {
            String userId = event.getPathParameters() != null
                    ? event.getPathParameters().get("userId")
                    : null;

            UserRequestValidator.validateUserId(userId);

            User user = service.getUserById(userId);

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
