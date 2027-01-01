package com.example.usersapi.util;

import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.ErrorDetail;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Collections;

/**
 * Utility class for JSON serialization and deserialization.
 *
 * <p>All methods use a single shared {@link ObjectMapper} instance. Deserialization
 * failures are surfaced as a {@link ValidationException} (Requirements 5.6, 7.4).
 */
public final class JsonUtil {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private JsonUtil() {
        // utility class — no instances
    }

    /**
     * Serializes {@code obj} to a JSON string.
     *
     * @param obj the object to serialize; may be {@code null}
     * @return the JSON representation
     * @throws RuntimeException if Jackson cannot serialize the value
     */
    public static String serialize(Object obj) {
        try {
            return OBJECT_MAPPER.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize object to JSON", e);
        }
    }

    /**
     * Deserializes a JSON string into an instance of {@code clazz}.
     *
     * @param json  the JSON string to parse
     * @param clazz the target type
     * @param <T>   the target type parameter
     * @return the deserialized object
     * @throws ValidationException with {@code ErrorDetail(field="body",
     *         message="Request body must be valid JSON")} when the input is not valid JSON
     *         (Requirements 5.6, 7.4)
     */
    public static <T> T deserialize(String json, Class<T> clazz) {
        try {
            return OBJECT_MAPPER.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            throw new ValidationException(
                    Collections.singletonList(
                            new ErrorDetail("body", "Request body must be valid JSON")));
        }
    }
}
