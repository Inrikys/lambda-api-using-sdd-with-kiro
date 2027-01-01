# Design Document — Users API

## Overview

The Users API is a serverless user-management service that exposes four CRUD
operations over HTTP. Amazon Cognito is the **sole system of record** — no
external database is provisioned. The service runs on AWS Lambda (Java 21),
is exposed through an Amazon API Gateway HTTP API, and is deployed with AWS SAM.
Registration (`POST /users`) is public; all other operations require a valid
Cognito-issued JWT passed in the `Authorization: Bearer <token>` header.

### Endpoints

| Method | Path | Auth | Success | Error codes |
|--------|------|------|---------|-------------|
| POST | `/users` | None (public) | 201 + `Location` header | 409, 422 |
| GET | `/users/{userId}` | JWT required | 200 | 401, 404 |
| PUT | `/users/{userId}` | JWT required | 200 | 401, 404, 409, 422 |
| DELETE | `/users/{userId}` | JWT required | 204 (no body) | 401, 404 |

### Key decisions

- **Cognito as sole data store.** No relational or NoSQL database is provisioned.
  All user attributes live on the Cognito user record (Req 10.1–10.3).
- **One Lambda function per operation.** Each endpoint maps to its own function,
  giving independent IAM roles, deployment units, and scaling (Req 9.1).
- **JWT authorizer at the gateway.** Authentication is enforced by API Gateway
  before Lambda is invoked for protected routes, so Lambda never receives
  unauthenticated requests (Req 6.1–6.3).
- **SnapStart enabled.** Each Java 21 function uses Lambda SnapStart to reduce
  cold-start latency (Req 8.2).

---

## Architecture

### Component interaction

```
Caller
  │
  ▼
API Gateway (HTTP API)
  │  • Routes requests to the correct Lambda
  │  • JWT Authorizer validates Bearer token for protected routes
  │  • Returns 401 before invoking Lambda when token is missing/invalid
  │
  ├─► CreateUserFunction  (POST /users — no authorizer)
  ├─► GetUserFunction     (GET  /users/{userId} — JWT authorizer)
  ├─► UpdateUserFunction  (PUT  /users/{userId} — JWT authorizer)
  └─► DeleteUserFunction  (DELETE /users/{userId} — JWT authorizer)
         │
         ▼
      Cognito User Pool  (sole data store)
```

Each Lambda follows a strict three-layer design:

```
APIGatewayV2HTTPEvent
       │
       ▼
   Handler  (parse, validate, map to HTTP response)
       │
       ▼
   Service  (business rules, conflict/not-found checks)
       │
       ▼
  Repository  (all Cognito SDK calls, attribute mapping)
       │
       ▼
  Cognito User Pool
```

### SAM template structure

```yaml
# High-level resource hierarchy in template.yaml

Parameters:
  CognitoUserPoolId, CognitoUserPoolArn, CognitoClientId, Stage, BaseUrl

Globals:
  Function: runtime=java21, MemorySize=512, Timeout=15, SnapStart=PublishedVersions

Resources:
  UsersUserPool            (AWS::Cognito::UserPool)
  UsersUserPoolClient      (AWS::Cognito::UserPoolClient)
  UsersHttpApi             (AWS::Serverless::HttpApi + CognitoJwtAuthorizer)
  CreateUserFunction       (AWS::Serverless::Function — POST /users, no auth)
  GetUserFunction          (AWS::Serverless::Function — GET /users/{userId})
  UpdateUserFunction       (AWS::Serverless::Function — PUT /users/{userId})
  DeleteUserFunction       (AWS::Serverless::Function — DELETE /users/{userId})
  CreateUserFunctionRole   (AWS::IAM::Role)
  GetUserFunctionRole      (AWS::IAM::Role)
  UpdateUserFunctionRole   (AWS::IAM::Role)
  DeleteUserFunctionRole   (AWS::IAM::Role)
```

### JWT Authorizer configuration

| Property | Value |
|----------|-------|
| Authorizer type | `JWT` (native HTTP API feature) |
| Token source | `$request.header.Authorization` |
| Issuer | `https://cognito-idp.<region>.amazonaws.com/<UserPoolId>` |
| Audience | `[<CognitoAppClientId>]` |
| Token format | Bearer — API Gateway strips the `Bearer ` prefix before validation |

### Endpoint authorization

| Endpoint | Authorizer | 401 source |
|----------|-----------|------------|
| `POST /users` | NONE | N/A |
| `GET /users/{userId}` | `CognitoJwtAuthorizer` | API Gateway (Req 6.2) |
| `PUT /users/{userId}` | `CognitoJwtAuthorizer` | API Gateway (Req 6.2) |
| `DELETE /users/{userId}` | `CognitoJwtAuthorizer` | API Gateway (Req 6.2) |

For protected endpoints, API Gateway validates the token before invoking Lambda.
Lambda functions therefore never receive unauthenticated requests and do not
need to re-validate the JWT themselves (Req 6.1–6.3).

---

## Components and Interfaces

### Project structure

```
users-api/
├── pom.xml
├── template.yaml
└── src/
    └── main/
        └── java/
            └── com/example/usersapi/
                ├── handler/
                │   ├── CreateUserHandler.java
                │   ├── GetUserHandler.java
                │   ├── UpdateUserHandler.java
                │   └── DeleteUserHandler.java
                ├── service/
                │   ├── UserService.java          (interface)
                │   └── UserServiceImpl.java
                ├── repository/
                │   ├── UserRepository.java       (interface)
                │   └── CognitoUserRepository.java
                ├── model/
                │   ├── User.java
                │   ├── CreateUserRequest.java
                │   ├── UpdateUserRequest.java
                │   ├── ValidationError.java
                │   ├── ErrorDetail.java
                │   ├── ConflictError.java
                │   ├── NotFoundError.java
                │   └── UnauthorizedError.java
                ├── exception/
                │   ├── ApiException.java         (abstract)
                │   ├── ValidationException.java
                │   ├── ConflictException.java
                │   ├── NotFoundException.java
                │   └── UnauthorizedException.java
                ├── validator/
                │   └── UserRequestValidator.java
                └── util/
                    ├── JsonUtil.java
                    ├── ResponseBuilder.java
                    └── ExceptionMapper.java
    └── test/
        └── java/
            └── com/example/usersapi/
                ├── handler/
                ├── service/
                ├── repository/
                └── validator/
```

### Package responsibilities

| Package | Responsibility | Key classes |
|---------|---------------|-------------|
| `handler` | Entry point for each Lambda invocation. Parses the API Gateway event, delegates to the service layer, maps results/exceptions to HTTP responses. | `CreateUserHandler`, `GetUserHandler`, `UpdateUserHandler`, `DeleteUserHandler` |
| `service` | Business rules and orchestration. Calls the repository and translates repository errors into domain exceptions. | `UserService` (interface), `UserServiceImpl` |
| `repository` | All Cognito SDK calls. Maps Cognito types to domain models and Cognito exceptions to domain exceptions. | `UserRepository` (interface), `CognitoUserRepository` |
| `model` | Plain Java objects for API request/response bodies and the domain `User` entity. | `User`, `CreateUserRequest`, `UpdateUserRequest`, error POJOs |
| `exception` | Typed domain exceptions used across layers. | `ApiException`, `ValidationException`, `ConflictException`, `NotFoundException`, `UnauthorizedException` |
| `validator` | Stateless validation logic applied before the service layer. | `UserRequestValidator` |
| `util` | Shared utilities: JSON serialization, HTTP response assembly, exception mapping. | `JsonUtil`, `ResponseBuilder`, `ExceptionMapper` |

### Handler interfaces

All handlers implement `RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse>`.

**Common handler pattern:**
1. Extract body / path params from `APIGatewayV2HTTPEvent`.
2. Deserialize JSON with `JsonUtil`; malformed JSON → 422.
3. Invoke `UserRequestValidator`; on failure throw `ValidationException`.
4. Call service method.
5. On success: build 2xx response via `ResponseBuilder`.
6. On exception: delegate to `ExceptionMapper`.

#### CreateUserHandler

- **Input:** JSON body → `CreateUserRequest`
- **Output:** 201 + `Location: {baseUrl}/v1/users/{id}` header + `User` JSON body
- **Exceptions:** `ConflictException` → 409, `ValidationException` → 422

#### GetUserHandler

- **Input:** path parameter `userId`
- **Output:** 200 + `User` JSON body
- **Exceptions:** `NotFoundException` → 404

#### UpdateUserHandler

- **Input:** path parameter `userId` + JSON body → `UpdateUserRequest`
- **Output:** 200 + updated `User` JSON body
- **Exceptions:** `NotFoundException` → 404, `ConflictException` → 409, `ValidationException` → 422

#### DeleteUserHandler

- **Input:** path parameter `userId`
- **Output:** 204, no body
- **Exceptions:** `NotFoundException` → 404

### Service interface

```java
public interface UserService {
    User createUser(CreateUserRequest request);
    User getUserById(String userId);
    User updateUser(String userId, UpdateUserRequest request);
    void deleteUser(String userId);
}
```

`UserServiceImpl` never imports Cognito SDK classes — all Cognito coupling is
isolated in the repository layer.

#### createUser

1. `repository.findByEmail(email)` — if found, throw `ConflictException("email")`.
2. `repository.createUser(request)` — return `User`.

#### getUserById

1. `repository.findById(userId)` — returns `Optional<User>`; if empty, throw `NotFoundException`.
2. Return the unwrapped `User`.

#### updateUser

1. `repository.findById(userId)` — returns `Optional<User>`; if empty, throw `NotFoundException`.
2. If `request.getEmail()` non-null: `repository.findByEmail(email)` — if found
   with a different ID, throw `ConflictException("email")`.
3. `repository.updateUser(userId, request)` — return updated `User`.

#### deleteUser

1. `repository.findById(userId)` — returns `Optional<User>`; if empty, throw `NotFoundException`.
2. `repository.deleteUser(userId)`.

### Repository interface

```java
public interface UserRepository {
    User createUser(CreateUserRequest request);
    Optional<User> findById(String userId);
    Optional<User> findByEmail(String email);
    User updateUser(String userId, UpdateUserRequest request);
    void deleteUser(String userId);
}
```

### Cognito API mapping

| Repository method | Cognito API | Notes |
|-------------------|-------------|-------|
| `createUser` | `AdminCreateUser` (SUPPRESS) then `AdminSetUserPassword` (permanent=true) | Two-step to set caller-supplied permanent password without sending email |
| `findById` | `AdminGetUser` — username = `userId` (the sub) | Returns `Optional<User>`; empty when Cognito throws `UserNotFoundException` |
| `findByEmail` | `ListUsers` with filter `email = "<email>"` | Used for conflict detection |
| `updateUser` | `AdminUpdateUserAttributes` | Only sends attributes present in request |
| `deleteUser` | `AdminDeleteUser` | Req 4.1, 10.4 |

### Validator interface

```java
// UserRequestValidator (stateless, static methods)
List<ErrorDetail> validateCreate(CreateUserRequest req);
List<ErrorDetail> validateUpdate(UpdateUserRequest req);
void              validateUserId(String userId);   // throws ValidationException
```

Non-empty list → handler throws `new ValidationException(details)`.

---

## Data Models

### Domain model: User

| Field | Type | Source | Notes |
|-------|------|--------|-------|
| `id` | `String` (UUID) | Cognito `sub` | Req 10.2 — Cognito-generated, never caller-supplied |
| `firstName` | `String` | Cognito `given_name` | 1–100 chars |
| `lastName` | `String` | Cognito `family_name` | 1–100 chars |
| `email` | `String` | Cognito `email` | Unique, RFC 5322 format |
| `createdAt` | `String` (ISO 8601) | Cognito `UserCreateDate` | Formatted as `2024-06-01T12:00:00+00:00` |

Password is **never** stored in the domain model or returned in any response (Req 1.2).

### Cognito attribute mapping

| Domain field | Cognito attribute | Standard? |
|--------------|-------------------|-----------|
| `id` | `sub` | System attribute |
| `firstName` | `given_name` | Standard |
| `lastName` | `family_name` | Standard |
| `email` | `email` | Standard |
| `createdAt` | `UserCreateDate` on `UserType` | System field |

All user attributes are stored exclusively in Cognito — no secondary store (Req 10.1, 10.3).

### Request models

**CreateUserRequest**

| Field | Required | Constraints |
|-------|----------|-------------|
| `firstName` | Yes | 1–100 chars |
| `lastName` | Yes | 1–100 chars |
| `email` | Yes | Valid email (RFC 5322 subset) |
| `password` | Yes | 8–16 chars |

**UpdateUserRequest**

| Field | Required | Constraints |
|-------|----------|-------------|
| `firstName` | No | 1–100 chars if present |
| `lastName` | No | 1–100 chars if present |
| `email` | No | Valid email if present |

At least one field must be non-null (Req 3.7).

### Error response models

| Schema | Fields |
|--------|--------|
| `ValidationError` | `code="VALIDATION_ERROR"`, `message`, `errors: [{field, message}]` |
| `ConflictError` | `code="CONFLICT"`, `message`, `field` |
| `NotFoundError` | `code="NOT_FOUND"`, `message` |
| `UnauthorizedError` | `code="UNAUTHORIZED"`, `message` |

### SAM environment variables

| Variable | Purpose |
|----------|---------|
| `COGNITO_USER_POOL_ID` | Repository — User Pool to call |
| `COGNITO_CLIENT_ID` | Informational / auth flows |
| `AWS_REGION_NAME` | Repository — SDK client region |
| `BASE_URL` | Handler — builds `Location` header value |

---

## Error Handling

### Exception hierarchy

```
RuntimeException
└── ApiException (abstract — carries httpStatus + errorCode)
    ├── ValidationException   (422, VALIDATION_ERROR, List<ErrorDetail>)
    ├── ConflictException     (409, CONFLICT, field name)
    ├── NotFoundException     (404, NOT_FOUND)
    └── UnauthorizedException (401, UNAUTHORIZED)
```

### Exception-to-response mapping

| Exception | HTTP status | `code` value | Response schema |
|-----------|-------------|--------------|-----------------|
| `ValidationException` | 422 | `VALIDATION_ERROR` | `ValidationError` — `errors[]` with `field` + `message` |
| `ConflictException` | 409 | `CONFLICT` | `ConflictError` — includes `field` |
| `NotFoundException` | 404 | `NOT_FOUND` | `NotFoundError` |
| `UnauthorizedException` | 401 | `UNAUTHORIZED` | `UnauthorizedError` |
| Any other `RuntimeException` | 500 | `INTERNAL_ERROR` | Minimal body — full detail logged, not exposed |

`ExceptionMapper` centralises this mapping; each handler delegates to it from
its top-level try/catch.

### Cognito error translation (in repository)

| Cognito exception | Domain exception |
|-------------------|-----------------|
| `UsernameExistsException` | `ConflictException("email")` |
| `UserNotFoundException` | `NotFoundException` |
| `InvalidParameterException` | `ValidationException` |
| `NotAuthorizedException` | `UnauthorizedException` |
| Other `CognitoIdentityProviderException` | Re-thrown as `RuntimeException` (→ 500) |

### 401 from API Gateway

By default, API Gateway HTTP API returns a plain-text body on JWT rejection.
A custom response override is configured in the SAM template to return the
`UnauthorizedError` JSON schema (`Content-Type: application/json`) as required
by Req 7.1 and 7.5.

---

## Correctness Properties

The API behavior is dominated by Cognito side effects (create, update, delete
user records), IaC configuration, and simple CRUD flows. Pure property-based
testing is not applicable for most operations. The one structural invariant
worth formalising is validation completeness.

### Property 1: Validation rejects all out-of-range inputs

For any `CreateUserRequest` or `UpdateUserRequest` where at least one field
violates the OpenAPI schema constraints (firstName/lastName length 1–100, email
format, password length 8–16), `UserRequestValidator` must return a non-empty
error list, and the handler must respond with HTTP 422. No invalid request should
reach the service layer.

**Validates: Requirements 5.1, 5.2, 5.3, 5.4, 5.5, 5.6**

This property is verified by exhaustive example-based unit tests in
`UserRequestValidatorTest` rather than a property-based test library, because
the constraint space is small and finite (bounded string lengths, fixed format
rules) and the logic is side-effect-free.

---

## Testing Strategy

### Unit tests

| Layer | Tool | Coverage focus |
|-------|------|---------------|
| Handler | JUnit 5 + Mockito | JSON parse, validation wiring, HTTP status codes, `Location` header, exception-to-response mapping |
| Service | JUnit 5 + Mockito | Business rules: conflict detection, not-found checks, delegation |
| Repository | JUnit 5 + Mockito (mock SDK client) | Attribute mapping, Cognito error translation, two-step create flow |
| Validator | JUnit 5 (no mocks) | All field constraints, empty `UpdateUserRequest`, invalid UUID formats |

### Integration tests

- Run against a real Cognito User Pool in a dedicated test AWS account, or against
  [LocalStack](https://localstack.cloud/) for Cognito emulation.
- Test the full lifecycle: create → get → update → delete.
- Cover error paths: duplicate email (409), non-existent user (404), invalid JWT (401).
- Validate response shapes against `users-api.yaml` using
  [Atlassian swagger-request-validator](https://bitbucket.org/atlassian/swagger-request-validator).

### SAM local testing

`sam local start-api` with environment overrides can exercise Lambda handlers
locally before deployment.

---

## 0. Detailed Design Sections

> The numbered sections below expand on each area referenced in the Architecture
> and Components sections above.

### Section 1 — IAM Roles

Each function has a dedicated IAM role (Req 9.1) with two attachments:

1. `AWSLambdaBasicExecutionRole` managed policy (CloudWatch Logs).
2. An inline policy scoped to the User Pool ARN.

| Function | Cognito actions |
|----------|----------------|
| `CreateUserFunction` | `cognito-idp:AdminCreateUser`, `cognito-idp:AdminSetUserPassword`, `cognito-idp:ListUsers` |
| `GetUserFunction` | `cognito-idp:AdminGetUser` |
| `UpdateUserFunction` | `cognito-idp:AdminGetUser`, `cognito-idp:AdminUpdateUserAttributes`, `cognito-idp:ListUsers` |
| `DeleteUserFunction` | `cognito-idp:AdminGetUser`, `cognito-idp:AdminDeleteUser` |

Resource ARN for all policies: `!GetAtt UsersUserPool.Arn` (Req 9.3).
No broad policies (`AdministratorAccess`, `AmazonCognitoPowerUser`) are attached (Req 9.2).

### Section 2 — Input Validation

**Field constraints enforced by `UserRequestValidator`:**

| Field | Rule |
|-------|------|
| `firstName` | Required in create; 1–100 chars (Req 5.1, 5.4) |
| `lastName` | Required in create; 1–100 chars (Req 5.1, 5.4) |
| `email` | Required in create; RFC 5322 format (Req 5.2, 5.4) |
| `password` | Required in create; 8–16 chars (Req 5.3, 5.4) |
| `UpdateUserRequest` | At least one field non-null (Req 3.7) |
| `{userId}` path param | Valid UUID (Req 5.5) |
| Request body | Valid JSON (Req 5.6) |

Custom validators using plain Java (no Bean Validation / Hibernate Validator)
keep the dependency set minimal for cold-start performance. All field errors are
collected in a single pass and returned together in the `errors` array (Req 7.4).

`JsonUtil.deserialize` wraps `JsonProcessingException` in a `ValidationException`
with `ErrorDetail(field="body", message="Request body must be valid JSON")`.

### Section 3 — Non-Functional Aspects

**Logging**

| Layer | What is logged |
|-------|---------------|
| Handler | Request start (method, path, requestId), response status, exception class + message |
| Service | Business rule outcomes (user created, conflict detected, not found) |
| Repository | Cognito API called, userId, outcome; exceptions logged at WARN/ERROR |

`requestId` from `APIGatewayV2HTTPEvent.getRequestContext().getRequestId()` is
included in every log line as a correlation ID. Passwords are **never** logged.

**Metrics**

| Metric | Source |
|--------|--------|
| Lambda invocations, errors, duration | CloudWatch automatic Lambda metrics |
| Cold-start duration | Lambda REPORT logs |
| 4xx / 5xx counts per route | API Gateway access logs (structured JSON) |

**Configuration**

All environment-specific values are SAM parameters injected as Lambda environment
variables (`COGNITO_USER_POOL_ID`, `COGNITO_CLIENT_ID`, `AWS_REGION_NAME`, `BASE_URL`).

### Section 4 — Assumptions and Open Questions

#### Assumptions

| ID | Assumption |
|----|-----------|
| A1 | The Cognito User Pool is created by this SAM template. If using an existing pool, remove `AWS::Cognito::UserPool` and pass in pool ID/ARN as parameters. |
| A2 | `AdminCreateUser` (MessageAction=SUPPRESS) + `AdminSetUserPassword` (Permanent=true) registers a user with a caller-supplied permanent password without sending an invitation email. |
| A3 | The Cognito `sub` is a UUID and is used directly as `User.id`. The repository uses `sub` as the Cognito username for subsequent Admin API calls. |
| A4 | API Gateway HTTP API custom responses can be configured to return the `UnauthorizedError` JSON body on JWT rejection. If not, a Lambda authorizer replaces the JWT authorizer. |
| A5 | Password validation (8–16 chars) is enforced by the Lambda validator before calling Cognito. Cognito may enforce additional complexity rules depending on pool configuration. |
| A6 | `firstName` and `lastName` map to Cognito standard attributes `given_name` and `family_name`. No custom attributes are needed. |
| A7 | `createdAt` is sourced from `UserType.userCreateDate()` and formatted as ISO 8601 UTC, e.g. `2024-06-01T12:00:00+00:00`. |
| A8 | Email uniqueness for updates is checked via `ListUsers`. For large pools, catching `AliasExistsException` from `AdminUpdateUserAttributes` is a more efficient alternative. |
| A9 | SnapStart requires published versions. The SAM template uses `AutoPublishAlias: live` to publish a version on each deployment. |

#### Open questions

| ID | Question | Owner |
|----|---------|-------|
| Q1 | Should `PUT /users/{userId}` allow a caller to update another user's attributes, or only their own? | Product Owner |
| Q2 | How do callers obtain a JWT for protected endpoints? Is there a separate auth/token endpoint outside this spec? | Architect |
| Q3 | What AWS region will the User Pool be deployed to? | Architect |
| Q4 | Are there Cognito password complexity requirements beyond the 8–16 char length constraint? | Product Owner |
| Q5 | Should the SAM template include `samconfig.toml` for CI/CD pipeline configuration? | Team Lead |

### Section 5 — Implementation Task List

#### Phase 1 — Maven project scaffolding

1. Initialize Maven project (`groupId=com.example`, `artifactId=users-api`, Java 21).
2. Add `pom.xml` dependencies: AWS Lambda Java core, AWS Lambda Java events, AWS SDK v2 `cognito-identity-provider`, Jackson Databind, SLF4J + Log4j2 Lambda appender, JUnit 5 + Mockito (test scope).
3. Add `maven-shade-plugin` for fat JAR.
4. Create all package directories.

#### Phase 2 — Model classes

5. Create `User.java`: fields `id`, `firstName`, `lastName`, `email`, `createdAt`.
6. Create `CreateUserRequest.java`: fields `firstName`, `lastName`, `email`, `password`.
7. Create `UpdateUserRequest.java`: optional fields `firstName`, `lastName`, `email`.
8. Create error POJOs: `ValidationError`, `ErrorDetail`, `ConflictError`, `NotFoundError`, `UnauthorizedError`.

#### Phase 3 — Exception classes

9. Create abstract `ApiException.java` with `httpStatus` (int) and `errorCode` (String).
10. Create `ValidationException.java` carrying `List<ErrorDetail>`.
11. Create `ConflictException.java` carrying `field` (String).
12. Create `NotFoundException.java`.
13. Create `UnauthorizedException.java`.

#### Phase 4 — Utility classes

14. Create `JsonUtil.java`: `serialize(Object)` and `deserialize(String, Class<T>)`.
15. Create `ResponseBuilder.java`: static methods `ok`, `created`, `noContent`, `fromException`.
16. Create `ExceptionMapper.java`: maps `ApiException` subclasses to response bodies.

#### Phase 5 — Validator

17. Create `UserRequestValidator.java`: `validateCreate`, `validateUpdate`, `validateUserId` with all field rules from Section 2.

#### Phase 6 — Repository layer

18. Create `UserRepository.java` interface.
19. Create `CognitoUserRepository.java`:
    - `createUser`: `AdminCreateUser` (SUPPRESS) then `AdminSetUserPassword` (permanent=true).
    - `findById`: `AdminGetUser`; map attributes to `User`; catch `UserNotFoundException` and return `Optional.empty()` instead of throwing.
    - `findByEmail`: `ListUsers` with email filter.
    - `updateUser`: `AdminUpdateUserAttributes`; return updated `User` via `findById`.
    - `deleteUser`: `AdminDeleteUser`.
    - Translate Cognito exceptions to domain exceptions.

#### Phase 7 — Service layer

20. Create `UserService.java` interface.
21. Create `UserServiceImpl.java` with business rules per the Components section.

#### Phase 8 — Handlers

22. Create `CreateUserHandler.java`: parse, validate, call service, return 201 + `Location`.
23. Create `GetUserHandler.java`: validate userId, call service, return 200.
24. Create `UpdateUserHandler.java`: validate userId, parse, validate body, call service, return 200.
25. Create `DeleteUserHandler.java`: validate userId, call service, return 204.

#### Phase 9 — SAM template

26. Create `template.yaml`:
    - Globals: `java21`, `MemorySize=512`, `Timeout=15`, `SnapStart=PublishedVersions`.
    - Parameters: `CognitoUserPoolId`, `CognitoUserPoolArn`, `CognitoClientId`, `Stage`, `BaseUrl`.
    - `AWS::Cognito::UserPool` and `AWS::Cognito::UserPoolClient`.
    - `AWS::Serverless::HttpApi` with `CognitoJwtAuthorizer`.
    - Four `AWS::Serverless::Function` resources wired to routes.
    - Four `AWS::IAM::Role` resources with least-privilege Cognito policies.
    - Custom 401 response override.

#### Phase 10 — Unit tests

27. `UserRequestValidatorTest`: all constraint rules, empty update, invalid UUID.
28. `CognitoUserRepositoryTest`: mock SDK client; attribute mapping, exception translation.
29. `UserServiceImplTest`: mock repository; conflict detection, not-found handling.
30. Handler tests (`CreateUserHandlerTest`, `GetUserHandlerTest`, `UpdateUserHandlerTest`, `DeleteUserHandlerTest`): mock service; status codes, headers, error mapping.

#### Phase 11 — Integration tests

31. `UserApiIntegrationTest`: full lifecycle, 409, 404, 401 at gateway level; validate shapes against `users-api.yaml`.
