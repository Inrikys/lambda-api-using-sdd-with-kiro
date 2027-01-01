package com.example.usersapi.validator;

import com.example.usersapi.exception.ValidationException;
import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.ErrorDetail;
import com.example.usersapi.model.UpdateUserRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link UserRequestValidator}.
 *
 * Validates: Requirements 5.1, 5.2, 5.3, 5.4, 5.5
 */
class UserRequestValidatorTest {

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Builds a fully-valid CreateUserRequest. */
    private CreateUserRequest validCreate() {
        CreateUserRequest r = new CreateUserRequest();
        r.setFirstName("John");
        r.setLastName("Doe");
        r.setEmail("test@example.com");
        r.setPassword("password1");
        return r;
    }

    private boolean hasErrorForField(List<ErrorDetail> errors, String field) {
        return errors.stream().anyMatch(e -> field.equals(e.getField()));
    }

    private String repeat(char c, int times) {
        return String.valueOf(c).repeat(times);
    }

    // =========================================================================
    // validateCreate — required-field tests  (Req 5.4)
    // =========================================================================

    @Test
    void validateCreate_nullFirstName_producesFirstNameError() {
        CreateUserRequest req = validCreate();
        req.setFirstName(null);

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "firstName"),
                "Expected error for null firstName");
    }

    @Test
    void validateCreate_nullLastName_producesLastNameError() {
        CreateUserRequest req = validCreate();
        req.setLastName(null);

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "lastName"),
                "Expected error for null lastName");
    }

    @Test
    void validateCreate_nullEmail_producesEmailError() {
        CreateUserRequest req = validCreate();
        req.setEmail(null);

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "email"),
                "Expected error for null email");
    }

    @Test
    void validateCreate_nullPassword_producesPasswordError() {
        CreateUserRequest req = validCreate();
        req.setPassword(null);

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "password"),
                "Expected error for null password");
    }

    @Test
    void validateCreate_allFieldsNull_producesFourErrors() {
        CreateUserRequest req = new CreateUserRequest();
        // all fields left null

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertEquals(4, errors.size(),
                "All four required-field errors must be reported together");
    }

    // =========================================================================
    // validateCreate — firstName length  (Req 5.1)
    // =========================================================================

    @Test
    void validateCreate_firstNameBlank_producesError() {
        CreateUserRequest req = validCreate();
        req.setFirstName("");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "firstName"),
                "Empty string firstName should fail");
    }

    @Test
    void validateCreate_firstNameOneChar_isValid() {
        CreateUserRequest req = validCreate();
        req.setFirstName("A");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "firstName"),
                "Single-character firstName should be accepted");
    }

    @Test
    void validateCreate_firstName100Chars_isValid() {
        CreateUserRequest req = validCreate();
        req.setFirstName(repeat('A', 100));

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "firstName"),
                "100-character firstName should be accepted (upper boundary)");
    }

    @Test
    void validateCreate_firstName101Chars_producesError() {
        CreateUserRequest req = validCreate();
        req.setFirstName(repeat('A', 101));

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "firstName"),
                "101-character firstName should be rejected");
    }

    // =========================================================================
    // validateCreate — lastName length  (Req 5.1)
    // =========================================================================

    @Test
    void validateCreate_lastNameBlank_producesError() {
        CreateUserRequest req = validCreate();
        req.setLastName("");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "lastName"),
                "Empty string lastName should fail");
    }

    @Test
    void validateCreate_lastNameOneChar_isValid() {
        CreateUserRequest req = validCreate();
        req.setLastName("B");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "lastName"),
                "Single-character lastName should be accepted");
    }

    @Test
    void validateCreate_lastName100Chars_isValid() {
        CreateUserRequest req = validCreate();
        req.setLastName(repeat('B', 100));

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "lastName"),
                "100-character lastName should be accepted (upper boundary)");
    }

    @Test
    void validateCreate_lastName101Chars_producesError() {
        CreateUserRequest req = validCreate();
        req.setLastName(repeat('B', 101));

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "lastName"),
                "101-character lastName should be rejected");
    }

    // =========================================================================
    // validateCreate — email format  (Req 5.2)
    // =========================================================================

    @Test
    void validateCreate_validEmail_noError() {
        CreateUserRequest req = validCreate();
        req.setEmail("test@example.com");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "email"),
                "Well-formed email should be accepted");
    }

    @Test
    void validateCreate_emailWithoutAtSign_producesError() {
        CreateUserRequest req = validCreate();
        req.setEmail("notanemail");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "email"),
                "'notanemail' has no @ sign and must be rejected");
    }

    @Test
    void validateCreate_emailMissingDomain_producesError() {
        CreateUserRequest req = validCreate();
        req.setEmail("missing@");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "email"),
                "'missing@' has no domain and must be rejected");
    }

    @Test
    void validateCreate_emailMissingTld_producesError() {
        CreateUserRequest req = validCreate();
        req.setEmail("test@");

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "email"),
                "'test@' with no domain label must be rejected");
    }

    // =========================================================================
    // validateCreate — password length  (Req 5.3)
    // =========================================================================

    @Test
    void validateCreate_password7Chars_producesError() {
        CreateUserRequest req = validCreate();
        req.setPassword("abc1234"); // 7 chars

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "password"),
                "7-character password is below the 8-char minimum");
    }

    @Test
    void validateCreate_password8Chars_isValid() {
        CreateUserRequest req = validCreate();
        req.setPassword("abcd1234"); // 8 chars

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "password"),
                "8-character password should be accepted (lower boundary)");
    }

    @Test
    void validateCreate_password16Chars_isValid() {
        CreateUserRequest req = validCreate();
        req.setPassword("abcdefgh12345678"); // 16 chars

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertFalse(hasErrorForField(errors, "password"),
                "16-character password should be accepted (upper boundary)");
    }

    @Test
    void validateCreate_password17Chars_producesError() {
        CreateUserRequest req = validCreate();
        req.setPassword("abcdefgh123456789"); // 17 chars

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(hasErrorForField(errors, "password"),
                "17-character password exceeds the 16-char maximum");
    }

    // =========================================================================
    // validateCreate — all valid
    // =========================================================================

    @Test
    void validateCreate_allFieldsValid_returnsEmptyErrorList() {
        CreateUserRequest req = validCreate();

        List<ErrorDetail> errors = UserRequestValidator.validateCreate(req);

        assertTrue(errors.isEmpty(),
                "A fully-valid request must produce no errors");
    }

    // =========================================================================
    // validateUpdate — at-least-one-field rule  (Req 3.7)
    // =========================================================================

    @Test
    void validateUpdate_allFieldsNull_producesRequestError() {
        UpdateUserRequest req = new UpdateUserRequest(null, null, null);

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertEquals(1, errors.size(), "Exactly one error expected");
        assertEquals("request", errors.get(0).getField(),
                "Error field must be 'request'");
    }

    // =========================================================================
    // validateUpdate — partial updates are valid  (Req 5.1, 5.2)
    // =========================================================================

    @Test
    void validateUpdate_onlyFirstNameProvided_noError() {
        UpdateUserRequest req = new UpdateUserRequest("Jane", null, null);

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(errors.isEmpty(),
                "A valid firstName-only update must produce no errors");
    }

    @Test
    void validateUpdate_onlyLastNameProvided_noError() {
        UpdateUserRequest req = new UpdateUserRequest(null, "Smith", null);

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(errors.isEmpty(),
                "A valid lastName-only update must produce no errors");
    }

    @Test
    void validateUpdate_onlyValidEmailProvided_noError() {
        UpdateUserRequest req = new UpdateUserRequest(null, null, "user@domain.org");

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(errors.isEmpty(),
                "A valid email-only update must produce no errors");
    }

    // =========================================================================
    // validateUpdate — field-level constraint violations
    // =========================================================================

    @Test
    void validateUpdate_firstNameBlank_producesError() {
        UpdateUserRequest req = new UpdateUserRequest("", null, null);

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(hasErrorForField(errors, "firstName"),
                "Blank firstName must be rejected");
    }

    @Test
    void validateUpdate_firstName101Chars_producesError() {
        UpdateUserRequest req = new UpdateUserRequest(repeat('X', 101), null, null);

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(hasErrorForField(errors, "firstName"),
                "101-character firstName must be rejected");
    }

    @Test
    void validateUpdate_invalidEmailFormat_producesError() {
        UpdateUserRequest req = new UpdateUserRequest(null, null, "badformat");

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(hasErrorForField(errors, "email"),
                "Invalid email format must be rejected");
    }

    @Test
    void validateUpdate_allValidFields_noError() {
        UpdateUserRequest req = new UpdateUserRequest("Jane", "Smith", "jane@example.com");

        List<ErrorDetail> errors = UserRequestValidator.validateUpdate(req);

        assertTrue(errors.isEmpty(),
                "A fully-valid update request must produce no errors");
    }

    // =========================================================================
    // validateUserId  (Req 5.5)
    // =========================================================================

    @Test
    void validateUserId_validUuid_noExceptionThrown() {
        assertDoesNotThrow(
                () -> UserRequestValidator.validateUserId("550e8400-e29b-41d4-a716-446655440000"),
                "A well-formed UUID must not throw");
    }

    @Test
    void validateUserId_nullUserId_throwsValidationException() {
        assertThrows(ValidationException.class,
                () -> UserRequestValidator.validateUserId(null),
                "null userId must throw ValidationException");
    }

    @Test
    void validateUserId_emptyString_throwsValidationException() {
        assertThrows(ValidationException.class,
                () -> UserRequestValidator.validateUserId(""),
                "Empty string userId must throw ValidationException");
    }

    @Test
    void validateUserId_notAUuid_throwsValidationException() {
        assertThrows(ValidationException.class,
                () -> UserRequestValidator.validateUserId("not-a-uuid"),
                "'not-a-uuid' must throw ValidationException");
    }

    @Test
    void validateUserId_numericString_throwsValidationException() {
        assertThrows(ValidationException.class,
                () -> UserRequestValidator.validateUserId("12345"),
                "Plain numeric string must throw ValidationException");
    }
}
