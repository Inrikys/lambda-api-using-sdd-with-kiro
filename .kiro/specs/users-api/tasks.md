# Implementation Plan: Users API

## Overview

Eleven sequential phases deliver the Users API end-to-end: Maven scaffolding, domain models, exceptions, utilities, input validation, the Cognito repository layer, the service layer, four Lambda handlers, the SAM infrastructure template, unit tests for every layer, and a full integration test suite.

## Tasks

### Phase 1 — Maven Project Scaffolding

- [ ] 1.1 Initialize Maven project with `groupId=com.example`, `artifactId=users-api`, Java 21 source/target, and a top-level `pom.xml`.
  _Requirements: 8.1_
- [ ] 1.2 Add `pom.xml` runtime dependencies: `aws-lambda-java-core`, `aws-lambda-java-events`, AWS SDK v2 `cognitoidentityprovider`, `jackson-databind`, SLF4J + Log4j2 Lambda appender.
  _Requirements: 8.1_
- [ ] 1.3 Add `pom.xml` test-scope dependencies: JUnit 5, Mockito.
  _Requirements: 8.1_
- [ ] 1.4 Configure `maven-shade-plugin` to produce a fat JAR for Lambda deployment.
  _Requirements: 8.1_
- [ ] 1.5 Create source package directories under `src/main/java/com/example/usersapi/`: `handler`, `service`, `repository`, `model`, `exception`, `validator`, `util`.
  _Requirements: 8.1_

---

## Phase 2 — Model Classes

- [ ] 2.1 Create `User.java` with fields `id` (String/UUID), `firstName`, `lastName`, `email`, `createdAt` (String ISO 8601). No `password` field.
  _Requirements: 1.2, 10.1, 10.2_
- [ ] 2.2 Create `CreateUserRequest.java` with required fields `firstName`, `lastName`, `email`, `password`.
  _Requirements: 1.1, 5.4_
- [ ] 2.3 Create `UpdateUserRequest.java` with optional fields `firstName`, `lastName`, `email`.
  _Requirements: 3.1, 3.7_
- [ ] 2.4 Create `ErrorDetail.java` with fields `field` and `message`.
  _Requirements: 7.4_
- [ ] 2.5 Create `ValidationError.java` with fields `code` (constant `"VALIDATION_ERROR"`), `message`, and `errors` (`List<ErrorDetail>`).
  _Requirements: 7.4_
- [ ] 2.6 Create `ConflictError.java` with fields `code` (constant `"CONFLICT"`), `message`, `field`.
  _Requirements: 7.3_
- [ ] 2.7 Create `NotFoundError.java` with fields `code` (constant `"NOT_FOUND"`) and `message`.
  _Requirements: 7.2_
- [ ] 2.8 Create `UnauthorizedError.java` with fields `code` (constant `"UNAUTHORIZED"`) and `message`.
  _Requirements: 7.1_

---

## Phase 3 — Exception Classes

- [ ] 3.1 Create abstract `ApiException.java` extending `RuntimeException` with `httpStatus` (int) and `errorCode` (String) fields.
  _Requirements: 7.1, 7.2, 7.3, 7.4_
- [ ] 3.2 Create `ValidationException.java` extending `ApiException` (422, `VALIDATION_ERROR`), carrying `List<ErrorDetail>`.
  _Requirements: 1.5, 3.6, 5.1, 5.2, 5.3, 5.4, 5.5, 5.6_
- [ ] 3.3 Create `ConflictException.java` extending `ApiException` (409, `CONFLICT`), carrying a `field` string.
  _Requirements: 1.4, 3.5_
- [ ] 3.4 Create `NotFoundException.java` extending `ApiException` (404, `NOT_FOUND`).
  _Requirements: 2.3, 3.4, 4.4_
- [ ] 3.5 Create `UnauthorizedException.java` extending `ApiException` (401, `UNAUTHORIZED`).
  _Requirements: 2.2, 3.3, 4.3_

---

## Phase 4 — Utility Classes

- [ ] 4.1 Create `JsonUtil.java` with `serialize(Object) → String` and `deserialize(String, Class<T>) → T`. Wrap `JsonProcessingException` in a `ValidationException` with `ErrorDetail(field="body", message="Request body must be valid JSON")`.
  _Requirements: 5.6, 7.4_
- [ ] 4.2 Create `ResponseBuilder.java` with static factory methods: `ok(body)` → 200, `created(body, locationHeader)` → 201, `noContent()` → 204, `error(ApiException)` → appropriate status.
  _Requirements: 1.1, 2.1, 3.1, 4.1_
- [ ] 4.3 Create `ExceptionMapper.java` that maps each `ApiException` subclass to the correct error response POJO and uses `ResponseBuilder` to return the HTTP response. Map unknown `RuntimeException` to 500 with a minimal body (no internal detail exposed; full detail logged).
  _Requirements: 7.1, 7.2, 7.3, 7.4, 7.5_

---

## Phase 5 — Input Validator

- [ ] 5.1 Create `UserRequestValidator.java` with `validateCreate(CreateUserRequest)` enforcing: `firstName` 1–100 chars, `lastName` 1–100 chars, `email` RFC 5322 format, `password` 8–16 chars, all four fields required. Return `List<ErrorDetail>`; collect all field errors in a single pass.
  _Requirements: 5.1, 5.2, 5.3, 5.4_
- [ ] 5.2 Implement `validateUpdate(UpdateUserRequest)` enforcing: at least one field non-null; if `firstName` present, 1–100 chars; if `lastName` present, 1–100 chars; if `email` present, RFC 5322 format.
  _Requirements: 3.7, 5.1, 5.2_
- [ ] 5.3 Implement `validateUserId(String userId)` throwing `ValidationException` with a descriptive message when the value is not a valid UUID.
  _Requirements: 5.5_

---

## Phase 6 — Repository Layer

- [ ] 6.1 Create `UserRepository.java` interface with methods: `createUser(CreateUserRequest)`, `findById(String)`, `findByEmail(String)`, `updateUser(String, UpdateUserRequest)`, `deleteUser(String)`.
  _Requirements: 10.1, 10.3_
- [ ] 6.2 Create `CognitoUserRepository.java` implementing `UserRepository`. Initialise the `CognitoIdentityProviderClient` using `COGNITO_USER_POOL_ID` and `AWS_REGION_NAME` environment variables.
  _Requirements: 10.1_
- [ ] 6.3 Implement `createUser`: call `AdminCreateUser` with `MessageAction=SUPPRESS`, then call `AdminSetUserPassword` with `Permanent=true`. Map the response to a `User` using the Cognito `sub` as `id` and `UserCreateDate` as `createdAt`.
  _Requirements: 1.1, 1.6, 10.1, 10.2_
- [ ] 6.4 Implement `findById`: call `AdminGetUser` using `userId` as the username. Map Cognito attributes to `User`. Return `Optional.empty()` when `UserNotFoundException` is thrown.
  _Requirements: 2.1, 2.4, 10.2_
- [ ] 6.5 Implement `findByEmail`: call `ListUsers` with filter `email = "<email>"`. Return the first matching `User` wrapped in `Optional`, or `Optional.empty()` if none.
  _Requirements: 1.4, 3.5_
- [ ] 6.6 Implement `updateUser`: call `AdminUpdateUserAttributes` with only the non-null fields from `UpdateUserRequest`. Retrieve the updated record via `findById` and return the `User`.
  _Requirements: 3.1, 3.2, 10.5_
- [ ] 6.7 Implement `deleteUser`: call `AdminDeleteUser` using `userId` as the username.
  _Requirements: 4.1, 4.2, 10.4_
- [ ] 6.8 Translate Cognito SDK exceptions to domain exceptions: `UsernameExistsException` → `ConflictException("email")`; `UserNotFoundException` → `NotFoundException`; `InvalidParameterException` → `ValidationException`; `NotAuthorizedException` → `UnauthorizedException`; all other `CognitoIdentityProviderException` → `RuntimeException` (logged at ERROR).
  _Requirements: 1.4, 2.3, 3.4, 3.5, 4.4_

---

## Phase 7 — Service Layer

- [ ] 7.1 Create `UserService.java` interface with methods: `createUser(CreateUserRequest)`, `getUserById(String)`, `updateUser(String, UpdateUserRequest)`, `deleteUser(String)`. No Cognito SDK imports.
  _Requirements: 1.1, 2.1, 3.1, 4.1_
- [ ] 7.2 Create `UserServiceImpl.java`. Implement `createUser`: call `repository.findByEmail` — if present throw `ConflictException("email")`; then call `repository.createUser` and return `User`.
  _Requirements: 1.4, 1.6_
- [ ] 7.3 Implement `getUserById`: call `repository.findById` — if `Optional.empty()` throw `NotFoundException`; return `User`.
  _Requirements: 2.1, 2.3_
- [ ] 7.4 Implement `updateUser`: call `repository.findById` — if empty throw `NotFoundException`; if `request.getEmail()` is non-null, call `repository.findByEmail` and throw `ConflictException("email")` if a different user owns that email; call `repository.updateUser` and return `User`.
  _Requirements: 3.1, 3.4, 3.5_
- [ ] 7.5 Implement `deleteUser`: call `repository.findById` — if empty throw `NotFoundException`; call `repository.deleteUser`.
  _Requirements: 4.1, 4.4_

---

## Phase 8 — Lambda Handlers

- [ ] 8.1 Create `CreateUserHandler.java` implementing `RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse>`. Deserialise body to `CreateUserRequest`, run `validateCreate`, call service, return 201 with `User` body and `Location: {BASE_URL}/v1/users/{id}` header. Delegate all exceptions to `ExceptionMapper`.
  _Requirements: 1.1, 1.2, 1.3, 1.5_
- [ ] 8.2 Create `GetUserHandler.java`. Extract `userId` path parameter, run `validateUserId`, call service, return 200 with `User` body. Delegate exceptions to `ExceptionMapper`.
  _Requirements: 2.1, 2.3, 5.5_
- [ ] 8.3 Create `UpdateUserHandler.java`. Extract `userId`, run `validateUserId`, deserialise body to `UpdateUserRequest`, run `validateUpdate`, call service, return 200 with updated `User` body. Delegate exceptions to `ExceptionMapper`.
  _Requirements: 3.1, 3.4, 3.5, 3.6, 3.7_
- [ ] 8.4 Create `DeleteUserHandler.java`. Extract `userId`, run `validateUserId`, call service, return 204 with no body. Delegate exceptions to `ExceptionMapper`.
  _Requirements: 4.1, 4.4_
- [ ] 8.5 Add structured logging to each handler: log request start (method, path, `requestId` from event context), response status on success, and exception class + message on error. Never log `password` values.
  _Requirements: 1.2_

---

## Phase 9 — SAM Template

- [ ] 9.1 Create `template.yaml`. Set `Globals.Function` with `Runtime=java21`, `MemorySize=512`, `Timeout=15`, `SnapStart=PublishedVersions`, `AutoPublishAlias=live`.
  _Requirements: 8.1, 8.2_
- [ ] 9.2 Add SAM Parameters: `CognitoUserPoolId`, `CognitoUserPoolArn`, `CognitoClientId`, `Stage`, `BaseUrl`.
  _Requirements: 8.1_
- [ ] 9.3 Define `AWS::Cognito::UserPool` with standard attributes `given_name`, `family_name`, `email` (required, mutable). Define `AWS::Cognito::UserPoolClient` with no secret.
  _Requirements: 10.1, 10.3_
- [ ] 9.4 Define `AWS::Serverless::HttpApi` (`UsersHttpApi`) with a `CognitoJwtAuthorizer` (`JWT` type, token source `$request.header.Authorization`, issuer from User Pool, audience from Client ID). Configure a custom `401` response body returning the `UnauthorizedError` JSON schema with `Content-Type: application/json`.
  _Requirements: 6.1, 6.2, 6.3, 7.1, 7.5_
- [ ] 9.5 Define `CreateUserFunction` (`AWS::Serverless::Function`) with handler `com.example.usersapi.handler.CreateUserHandler`, event `POST /users` on `UsersHttpApi` with `AuthorizationType: NONE`, and environment variables `COGNITO_USER_POOL_ID`, `COGNITO_CLIENT_ID`, `AWS_REGION_NAME`, `BASE_URL`.
  _Requirements: 1.3, 6.4_
- [ ] 9.6 Define `GetUserFunction` with handler `GetUserHandler`, event `GET /users/{userId}` using `CognitoJwtAuthorizer`.
  _Requirements: 6.1_
- [ ] 9.7 Define `UpdateUserFunction` with handler `UpdateUserHandler`, event `PUT /users/{userId}` using `CognitoJwtAuthorizer`.
  _Requirements: 6.1_
- [ ] 9.8 Define `DeleteUserFunction` with handler `DeleteUserHandler`, event `DELETE /users/{userId}` using `CognitoJwtAuthorizer`.
  _Requirements: 6.1_
- [ ] 9.9 Define four dedicated `AWS::IAM::Role` resources (`CreateUserFunctionRole`, `GetUserFunctionRole`, `UpdateUserFunctionRole`, `DeleteUserFunctionRole`), each attaching `AWSLambdaBasicExecutionRole` and a least-privilege inline Cognito policy scoped to `!GetAtt UsersUserPool.Arn` using only the actions required per Section 1 of the design. No broad policies attached.
  _Requirements: 9.1, 9.2, 9.3, 9.4_

---

## Phase 10 — Unit Tests

- [ ] 10.1 Create `UserRequestValidatorTest`: cover every constraint rule for `validateCreate` (required field missing, length boundary at 0/1/100/101, invalid email format, password length 7/8/16/17), every rule for `validateUpdate` (empty request, single field, each constraint), and `validateUserId` (valid UUID, malformed strings).
  _Requirements: 5.1, 5.2, 5.3, 5.4, 5.5_
- [ ] 10.2 Create `CognitoUserRepositoryTest` using a mocked `CognitoIdentityProviderClient`. Verify Cognito attribute mapping for all five repository methods and Cognito-to-domain exception translation for all five Cognito exception types.
  _Requirements: 1.6, 2.4, 3.2, 4.2, 10.1, 10.2, 10.4, 10.5_
- [ ] 10.3 Create `UserServiceImplTest` using a mocked `UserRepository`. Verify: `createUser` succeeds and throws `ConflictException` on duplicate email; `getUserById` returns user and throws `NotFoundException`; `updateUser` covers all three paths (not found, email conflict, success); `deleteUser` covers not-found and success.
  _Requirements: 1.4, 2.3, 3.4, 3.5, 4.4_
- [ ] 10.4 Create `CreateUserHandlerTest` using a mocked `UserService`. Verify: 201 status, correct `User` body, `Location` header present and correctly formatted, 409 response body, 422 response body with `errors` array, invalid JSON body yields 422.
  _Requirements: 1.1, 1.2, 1.4, 1.5_
- [ ] 10.5 Create `GetUserHandlerTest`. Verify: 200 + correct body, 404 body on not-found, 422 on invalid UUID.
  _Requirements: 2.1, 2.3, 5.5_
- [ ] 10.6 Create `UpdateUserHandlerTest`. Verify: 200 + full body, 404, 409, 422 validation error, 422 on empty request body.
  _Requirements: 3.1, 3.4, 3.5, 3.6, 3.7_
- [ ] 10.7 Create `DeleteUserHandlerTest`. Verify: 204 with no body, 404 body.
  _Requirements: 4.1, 4.4_
- [ ] 10.8 Create `ExceptionMapperTest`. Verify each exception subclass produces the correct HTTP status, `code` value, and `Content-Type: application/json` header.
  _Requirements: 7.1, 7.2, 7.3, 7.4, 7.5_

---

## Phase 11 — Integration Tests

- [ ] 11.1 Create `UserApiIntegrationTest` running against a real or LocalStack-emulated Cognito User Pool. Implement a full lifecycle test: `POST /users` (201) → `GET /users/{id}` (200) → `PUT /users/{id}` (200) → `DELETE /users/{id}` (204) → `GET /users/{id}` (404).
  _Requirements: 1.1, 2.1, 3.1, 4.1_
- [ ] 11.2 Add negative-path integration tests: duplicate email on create (409), duplicate email on update (409), non-existent user ID on get/update/delete (404), request to protected endpoint without JWT (401).
  _Requirements: 1.4, 2.2, 2.3, 3.3, 3.5, 4.3, 4.4_
- [ ] 11.3 Validate every integration-test response shape (status, headers, body) against `users-api.yaml` using the Atlassian `swagger-request-validator` library.
  _Requirements: 7.1, 7.2, 7.3, 7.4, 7.5_

---

## Task Dependency Graph

```json
{
  "waves": [
    { "id": 0, "tasks": ["1.1", "1.2", "1.3", "1.4", "1.5"] },
    { "id": 1, "tasks": ["2.1", "2.2", "2.3", "2.4", "2.5", "2.6", "2.7", "2.8"] },
    { "id": 2, "tasks": ["3.1", "3.2", "3.3", "3.4", "3.5"] },
    { "id": 3, "tasks": ["4.1", "4.2", "4.3"] },
    { "id": 4, "tasks": ["5.1", "5.2", "5.3"] },
    { "id": 5, "tasks": ["6.1", "6.2", "6.3", "6.4", "6.5", "6.6", "6.7", "6.8"] },
    { "id": 6, "tasks": ["7.1", "7.2", "7.3", "7.4", "7.5"] },
    { "id": 7, "tasks": ["8.1", "8.2", "8.3", "8.4", "8.5"] },
    { "id": 8, "tasks": ["9.1", "9.2", "9.3", "9.4", "9.5", "9.6", "9.7", "9.8", "9.9"] },
    { "id": 9, "tasks": ["10.1", "10.2", "10.3", "10.4", "10.5", "10.6", "10.7", "10.8"] },
    { "id": 10, "tasks": ["11.1", "11.2", "11.3"] }
  ]
}
```

## Notes

- **Implementation language:** Java 21 (AWS Lambda).
- **Infrastructure tooling:** AWS SAM (`template.yaml`).
- **Data store:** Amazon Cognito User Pool — no secondary database.
- **Test environments:** Unit tests use mocked Cognito SDK clients; integration tests target a real or LocalStack-emulated Cognito User Pool.
- **Open questions (from design):** Q1–Q5 in the design document should be resolved before starting Phase 9 (SAM template) and before finalising Phase 11 (integration tests).
