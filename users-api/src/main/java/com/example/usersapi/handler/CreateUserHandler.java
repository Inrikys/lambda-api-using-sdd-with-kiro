package com.example.usersapi.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.ErrorDetail;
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
 * Lambda handler for {@code POST /users}.
 *
 * <p>Parses the request body, validates it, delegates to {@link UserService},
 * and returns HTTP 201 with a {@code Location} header pointing to the new
 * resource (Requirements 1.1, 1.2, 1.3, 1.5).
 *
 * <p>All exceptions are delegated to {@link ExceptionMapper#toResponse(Throwable)}.
 * Passwords are never logged.
 */
public class CreateUserHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private static final Logger log = LoggerFactory.getLogger(CreateUserHandler.class);

    private final UserService service;

    /**
     * Default constructor used by the Lambda runtime. Wires the full production
     * dependency graph.
     */
    public CreateUserHandler() {
        this.service = new UserServiceImpl(new CognitoUserRepository());
    }

    /**
     * Constructor for test injection.
     *
     * @param service the service to use in place of the production implementation
     */
    CreateUserHandler(UserService service) {
        this.service = service;
    }

    /**
     * Handles a {@code POST /users} invocation.
     *
     * <ol>
     *   <li>Logs request start (method, path, requestId) — password is never logged.</li>
     *   <li>Deserializes the body to {@link CreateUserRequest}.</li>
     *   <li>Validates the request; throws {@link ValidationException} on failure.</li>
     *   <li>Delegates to {@link UserService#createUser(CreateUserRequest)}.</li>
     *   <li>Returns HTTP 201 with a {@code Location} header and the created user.</li>
     * </ol>
     *
     * @param event   the API Gateway HTTP event
     * @param context the Lambda execution context
     * @return an {@link APIGatewayV2HTTPResponse} — 201 on success, or an error
     *         response via {@link ExceptionMapper}
     */
    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context context) {
        String requestId = event.getRequestContext() != null
                ? event.getRequestContext().getRequestId()
                : "unknown";
        String method = event.getRequestContext() != null
                ? event.getRequestContext().getHttp().getMethod()
                : "POST";
        String path = event.getRequestContext() != null
                ? event.getRequestContext().getHttp().getPath()
                : "/v1/users";

        log.info("Request received: method={}, path={}, requestId={}", method, path, requestId);

        try {
            String baseUrl = System.getenv("BASE_URL");

            CreateUserRequest req = JsonUtil.deserialize(event.getBody(), CreateUserRequest.class);

            List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);
            if (!errors.isEmpty()) {
                throw new ValidationException(errors);
            }

            User user = service.createUser(req);

            String locationHeader = baseUrl + "/v1/users/" + user.getId();

            APIGatewayV2HTTPResponse response = ResponseBuilder.created(user, locationHeader);
            log.info("Response: status=201, requestId={}", requestId);
            return response;

        } catch (Exception e) {
            log.error("Exception handling request: requestId={}, class={}, message={}",
                    requestId, e.getClass().getSimpleName(), e.getMessage());
            return ExceptionMapper.toResponse(e);
        }
    }
}
