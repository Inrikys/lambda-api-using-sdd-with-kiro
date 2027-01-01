package com.example.usersapi.validator;

import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.ErrorDetail;
import com.example.usersapi.model.UpdateUserRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stateless utility class that enforces input constraints for user-related requests.
 *
 * <p>All methods are static. Validation is performed in a single pass — every
 * violation is collected before returning, so callers receive a complete list of
 * errors rather than just the first one found.
 *
 * <p>Covers requirements 5.1–5.5 and 3.7.
 */
public final class UserRequestValidator {

    /**
     * RFC 5322-inspired email regex. Covers the vast majority of real-world addresses
     * without the full complexity of the RFC. Rejects addresses that are null or blank
     * before this pattern is tested.
     */
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+"
            + "@"
            + "[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?"
            + "(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*"
            + "\\.[a-zA-Z]{2,}$"
    );

    private UserRequestValidator() {
        // Utility class — not instantiable.
    }

    // -------------------------------------------------------------------------
    // Task 5.1 — validateCreate
    // -------------------------------------------------------------------------

    /**
     * Validates a {@link CreateUserRequest}, collecting every field violation in a
     * single pass (Req 5.1–5.4).
     *
     * <ul>
     *   <li>{@code firstName}: required, 1–100 characters.</li>
     *   <li>{@code lastName}: required, 1–100 characters.</li>
     *   <li>{@code email}: required, RFC 5322 format.</li>
     *   <li>{@code password}: required, 8–16 characters.</li>
     * </ul>
     *
     * @param req the create request to validate; must not be {@code null}
     * @return an unmodifiable list of {@link ErrorDetail} entries — empty when the
     *         request is valid
     */
    public static List<ErrorDetail> validateCreate(CreateUserRequest req) {
        List<ErrorDetail> errors = new ArrayList<>();

        // firstName
        if (isBlank(req.getFirstName())) {
            errors.add(new ErrorDetail("firstName", "firstName is required"));
        } else if (req.getFirstName().length() < 1 || req.getFirstName().length() > 100) {
            errors.add(new ErrorDetail("firstName", "firstName must be between 1 and 100 characters"));
        }

        // lastName
        if (isBlank(req.getLastName())) {
            errors.add(new ErrorDetail("lastName", "lastName is required"));
        } else if (req.getLastName().length() < 1 || req.getLastName().length() > 100) {
            errors.add(new ErrorDetail("lastName", "lastName must be between 1 and 100 characters"));
        }

        // email
        if (isBlank(req.getEmail())) {
            errors.add(new ErrorDetail("email", "email is required"));
        } else if (!EMAIL_PATTERN.matcher(req.getEmail()).matches()) {
            errors.add(new ErrorDetail("email", "email must be a valid email address"));
        }

        // password
        if (isBlank(req.getPassword())) {
            errors.add(new ErrorDetail("password", "password is required"));
        } else if (req.getPassword().length() < 8 || req.getPassword().length() > 16) {
            errors.add(new ErrorDetail("password", "password must be between 8 and 16 characters"));
        }

        return Collections.unmodifiableList(errors);
    }

    // -------------------------------------------------------------------------
    // Task 5.2 — validateUpdate
    // -------------------------------------------------------------------------

    /**
     * Validates an {@link UpdateUserRequest}, collecting every field violation in a
     * single pass (Req 3.7, 5.1, 5.2).
     *
     * <ul>
     *   <li>At least one field must be non-null (Req 3.7).</li>
     *   <li>{@code firstName} (if present): 1–100 characters.</li>
     *   <li>{@code lastName} (if present): 1–100 characters.</li>
     *   <li>{@code email} (if present): RFC 5322 format.</li>
     * </ul>
     *
     * @param req the update request to validate; must not be {@code null}
     * @return an unmodifiable list of {@link ErrorDetail} entries — empty when the
     *         request is valid
     */
    public static List<ErrorDetail> validateUpdate(UpdateUserRequest req) {
        List<ErrorDetail> errors = new ArrayList<>();

        boolean allNull = req.getFirstName() == null
                && req.getLastName() == null
                && req.getEmail() == null;

        if (allNull) {
            errors.add(new ErrorDetail("request", "At least one field must be provided"));
            return Collections.unmodifiableList(errors);
        }

        // firstName (only when provided)
        if (req.getFirstName() != null) {
            if (req.getFirstName().isBlank()) {
                errors.add(new ErrorDetail("firstName", "firstName must not be blank"));
            } else if (req.getFirstName().length() < 1 || req.getFirstName().length() > 100) {
                errors.add(new ErrorDetail("firstName", "firstName must be between 1 and 100 characters"));
            }
        }

        // lastName (only when provided)
        if (req.getLastName() != null) {
            if (req.getLastName().isBlank()) {
                errors.add(new ErrorDetail("lastName", "lastName must not be blank"));
            } else if (req.getLastName().length() < 1 || req.getLastName().length() > 100) {
                errors.add(new ErrorDetail("lastName", "lastName must be between 1 and 100 characters"));
            }
        }

        // email (only when provided)
        if (req.getEmail() != null) {
            if (req.getEmail().isBlank()) {
                errors.add(new ErrorDetail("email", "email must not be blank"));
            } else if (!EMAIL_PATTERN.matcher(req.getEmail()).matches()) {
                errors.add(new ErrorDetail("email", "email must be a valid email address"));
            }
        }

        return Collections.unmodifiableList(errors);
    }

    // -------------------------------------------------------------------------
    // Task 5.3 — validateUserId
    // -------------------------------------------------------------------------

    /**
     * Validates that {@code userId} is a well-formed UUID (Req 5.5).
     *
     * @param userId the path parameter value to validate
     * @throws ValidationException with {@code field="userId"} when the value is
     *                             {@code null}, blank, or not a valid UUID
     */
    public static void validateUserId(String userId) {
        if (isBlank(userId)) {
            throw new ValidationException(
                    Collections.singletonList(
                            new ErrorDetail("userId", "userId must be a valid UUID")));
        }
        try {
            UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(
                    Collections.singletonList(
                            new ErrorDetail("userId", "userId must be a valid UUID")));
        }
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
