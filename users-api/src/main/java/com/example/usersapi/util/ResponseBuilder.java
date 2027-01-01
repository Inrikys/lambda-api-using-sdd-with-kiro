package com.example.usersapi.util;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.example.usersapi.exception.ApiException;

import java.util.HashMap;
import java.util.Map;

/**
 * Utility class for building {@link APIGatewayV2HTTPResponse} objects.
 *
 * <p>All responses include a {@code Content-Type: application/json} header.
 * Response bodies are serialized via {@link JsonUtil#serialize(Object)}.
 */
public final class ResponseBuilder {

    private static final String CONTENT_TYPE_HEADER = "Content-Type";
    private static final String APPLICATION_JSON = "application/json";

    private ResponseBuilder() {
        // utility class — no instances
    }

    /**
     * Builds an HTTP 200 OK response with a JSON-serialized body.
     *
     * @param body the response body object to serialize
     * @return a 200 response (Requirements 2.1, 3.1)
     */
    public static APIGatewayV2HTTPResponse ok(Object body) {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(200)
                .withHeaders(jsonContentTypeHeaders())
                .withBody(JsonUtil.serialize(body))
                .build();
    }

    /**
     * Builds an HTTP 201 Created response with a JSON-serialized body and a
     * {@code Location} header.
     *
     * @param body           the response body object to serialize
     * @param locationHeader the value of the {@code Location} header
     * @return a 201 response (Requirement 1.1)
     */
    public static APIGatewayV2HTTPResponse created(Object body, String locationHeader) {
        Map<String, String> headers = jsonContentTypeHeaders();
        headers.put("Location", locationHeader);
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(201)
                .withHeaders(headers)
                .withBody(JsonUtil.serialize(body))
                .build();
    }

    /**
     * Builds an HTTP 204 No Content response with no body.
     *
     * @return a 204 response (Requirement 4.1)
     */
    public static APIGatewayV2HTTPResponse noContent() {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(204)
                .withHeaders(jsonContentTypeHeaders())
                .build();
    }

    /**
     * Builds an error response whose HTTP status is taken from
     * {@link ApiException#getHttpStatus()}, with a JSON-serialized body.
     *
     * <p>The body is the exception itself, allowing {@code ExceptionMapper} to
     * supply a pre-built error POJO, or this method can be called with any
     * serializable body. Callers should pass the error POJO (e.g.
     * {@code NotFoundError}, {@code ConflictError}) rather than the raw
     * exception.
     *
     * @param e the domain exception carrying the HTTP status and error body
     * @return an error response at the status code from {@code e.getHttpStatus()}
     *         (Requirements 7.1, 7.2, 7.3, 7.4)
     */
    public static APIGatewayV2HTTPResponse error(ApiException e) {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(e.getHttpStatus())
                .withHeaders(jsonContentTypeHeaders())
                .withBody(JsonUtil.serialize(e))
                .build();
    }

    /**
     * Builds an error response at an explicit status code with a pre-built body
     * object. This overload is used by {@code ExceptionMapper} when it constructs
     * the error POJO separately from the exception itself.
     *
     * @param statusCode the HTTP status code
     * @param body       the error body object to serialize
     * @return the HTTP response (Requirements 7.1, 7.2, 7.3, 7.4, 7.5)
     */
    public static APIGatewayV2HTTPResponse error(int statusCode, Object body) {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(statusCode)
                .withHeaders(jsonContentTypeHeaders())
                .withBody(JsonUtil.serialize(body))
                .build();
    }

    private static Map<String, String> jsonContentTypeHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put(CONTENT_TYPE_HEADER, APPLICATION_JSON);
        return headers;
    }
}
