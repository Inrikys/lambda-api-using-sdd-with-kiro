# Requirements Document

## Introduction

This document defines the requirements for the Users API, a serverless user management service deployed on AWS. The API exposes four HTTP endpoints for creating, retrieving, updating, and deleting users. Amazon Cognito is the sole system of record for all user data. The service runs on AWS Lambda (Java 21), is exposed through Amazon API Gateway (HTTP API), and is deployed using AWS SAM. Authentication on protected endpoints is enforced by a Cognito JWT authorizer on API Gateway.

The following capabilities are explicitly **out of scope** for this version: email verification, password reset, and social login.

---

## Glossary

| Term | Definition |
|------|------------|
| **System** | The Users API service, comprising AWS Lambda functions, Amazon API Gateway, and Amazon Cognito. |
| **Caller** | Any HTTP client invoking the API. |
| **Authenticated Caller** | A caller presenting a valid, non-expired Cognito JWT Bearer token in the `Authorization` header. |
| **User** | A registered account record stored in Amazon Cognito. |
| **User ID** | A server-generated UUID that uniquely identifies a User within the system. |
| **Cognito User Pool** | The Amazon Cognito User Pool configured as the sole data store for all User attributes. |
| **JWT Authorizer** | The Amazon API Gateway authorizer that validates Cognito-issued JWTs before forwarding requests to Lambda. |
| **Lambda Function** | An AWS Lambda function running the Java 21 runtime that handles API business logic. |
| **SAM Template** | The AWS Serverless Application Model template that defines all infrastructure resources. |
| **IAM Execution Role** | The AWS IAM role assumed by a Lambda Function at runtime. |
| **Bearer Token** | A Cognito-issued JWT supplied in the HTTP `Authorization: Bearer <token>` header. |
| **Validation Error** | A response with HTTP 422 indicating one or more request fields failed schema validation. |
| **Conflict Error** | A response with HTTP 409 indicating a duplicate unique attribute (email) already exists. |
| **Not Found Error** | A response with HTTP 404 indicating no User matches the supplied User ID. |
| **Unauthorized Error** | A response with HTTP 401 indicating a missing or invalid Bearer Token. |

---

## Requirements

### Requirement 1: User Registration

**User Story:** As a caller, I want to register a new user account by providing a first name, last name, email address, and password, so that the user can authenticate and access the system.

#### Acceptance Criteria

1.1 WHEN the caller sends a `POST /users` request with a valid `CreateUserRequest` body, THE SYSTEM SHALL create the user record in the Cognito User Pool and return HTTP 201 with a `User` response body and a `Location` header containing the URI of the newly created user.

1.2 WHEN the caller sends a `POST /users` request with a valid `CreateUserRequest` body, THE SYSTEM SHALL return a `User` response body containing `id`, `firstName`, `lastName`, `email`, and `createdAt` fields, and SHALL NOT include the password in the response.

1.3 WHEN the caller sends a `POST /users` request, THE SYSTEM SHALL treat the endpoint as public and SHALL NOT require a Bearer Token.

1.4 WHEN the caller sends a `POST /users` request with an email address that is already registered in the Cognito User Pool, THE SYSTEM SHALL return HTTP 409 with a `ConflictError` response body where `code` is `CONFLICT` and `field` is `email`.

1.5 WHEN the caller sends a `POST /users` request that fails schema validation, THE SYSTEM SHALL return HTTP 422 with a `ValidationError` response body where `code` is `VALIDATION_ERROR` and `errors` is an array listing each failing field and a human-readable message.

1.6 WHEN the caller sends a `POST /users` request, THE SYSTEM SHALL store all user attributes exclusively in the Cognito User Pool and SHALL NOT write to any external database.

---

### Requirement 2: User Retrieval

**User Story:** As an authenticated caller, I want to retrieve the details of a user by their ID, so that I can display or process their profile information.

#### Acceptance Criteria

2.1 WHEN an Authenticated Caller sends a `GET /users/{userId}` request with a valid UUID, THE SYSTEM SHALL return HTTP 200 with a `User` response body containing `id`, `firstName`, `lastName`, `email`, and `createdAt` fields sourced from the Cognito User Pool.

2.2 WHEN a caller sends a `GET /users/{userId}` request without a Bearer Token or with an invalid Bearer Token, THE SYSTEM SHALL return HTTP 401 with an `UnauthorizedError` response body where `code` is `UNAUTHORIZED`.

2.3 WHEN an Authenticated Caller sends a `GET /users/{userId}` request with a UUID that does not match any record in the Cognito User Pool, THE SYSTEM SHALL return HTTP 404 with a `NotFoundError` response body where `code` is `NOT_FOUND`.

2.4 WHEN an Authenticated Caller sends a `GET /users/{userId}` request, THE SYSTEM SHALL retrieve all user attributes exclusively from the Cognito User Pool and SHALL NOT query any external database.

---

### Requirement 3: User Update

**User Story:** As an authenticated caller, I want to update one or more fields of an existing user, so that the user's profile can be kept current.

#### Acceptance Criteria

3.1 WHEN an Authenticated Caller sends a `PUT /users/{userId}` request with a valid `UpdateUserRequest` body containing at least one field, THE SYSTEM SHALL update the specified attributes in the Cognito User Pool and return HTTP 200 with the full updated `User` response body.

3.2 WHEN an Authenticated Caller sends a `PUT /users/{userId}` request, THE SYSTEM SHALL persist all attribute changes exclusively in the Cognito User Pool and SHALL NOT write to any external database.

3.3 WHEN a caller sends a `PUT /users/{userId}` request without a Bearer Token or with an invalid Bearer Token, THE SYSTEM SHALL return HTTP 401 with an `UnauthorizedError` response body where `code` is `UNAUTHORIZED`.

3.4 WHEN an Authenticated Caller sends a `PUT /users/{userId}` request with a UUID that does not match any record in the Cognito User Pool, THE SYSTEM SHALL return HTTP 404 with a `NotFoundError` response body where `code` is `NOT_FOUND`.

3.5 WHEN an Authenticated Caller sends a `PUT /users/{userId}` request with an email that is already registered to a different user in the Cognito User Pool, THE SYSTEM SHALL return HTTP 409 with a `ConflictError` response body where `code` is `CONFLICT` and `field` is `email`.

3.6 WHEN an Authenticated Caller sends a `PUT /users/{userId}` request that fails schema validation, THE SYSTEM SHALL return HTTP 422 with a `ValidationError` response body where `code` is `VALIDATION_ERROR` and `errors` is an array listing each failing field and a human-readable message.

3.7 WHEN an Authenticated Caller sends a `PUT /users/{userId}` request with an `UpdateUserRequest` body that contains no fields, THE SYSTEM SHALL return HTTP 422 with a `ValidationError` response body indicating that at least one field must be provided.

---

### Requirement 4: User Deletion

**User Story:** As an authenticated caller, I want to permanently delete a user account by their ID, so that the user's data is removed from the system.

#### Acceptance Criteria

4.1 WHEN an Authenticated Caller sends a `DELETE /users/{userId}` request with a valid UUID, THE SYSTEM SHALL permanently remove the user record from the Cognito User Pool and return HTTP 204 with no response body.

4.2 WHEN an Authenticated Caller sends a `DELETE /users/{userId}` request, THE SYSTEM SHALL delete user data exclusively from the Cognito User Pool and SHALL NOT interact with any external database.

4.3 WHEN a caller sends a `DELETE /users/{userId}` request without a Bearer Token or with an invalid Bearer Token, THE SYSTEM SHALL return HTTP 401 with an `UnauthorizedError` response body where `code` is `UNAUTHORIZED`.

4.4 WHEN an Authenticated Caller sends a `DELETE /users/{userId}` request with a UUID that does not match any record in the Cognito User Pool, THE SYSTEM SHALL return HTTP 404 with a `NotFoundError` response body where `code` is `NOT_FOUND`.

---

### Requirement 5: Input Validation

**User Story:** As a caller, I want the API to reject malformed or out-of-range inputs with a clear error message, so that I can correct my request before retrying.

#### Acceptance Criteria

5.1 WHEN the caller provides a `firstName` or `lastName` field in any request, THE SYSTEM SHALL accept values between 1 and 100 characters inclusive and SHALL reject values outside that range with a `ValidationError`.

5.2 WHEN the caller provides an `email` field in any request, THE SYSTEM SHALL accept only values that conform to RFC 5322 email format and SHALL reject non-conforming values with a `ValidationError`.

5.3 WHEN the caller provides a `password` field in a `CreateUserRequest`, THE SYSTEM SHALL accept values between 8 and 16 characters inclusive and SHALL reject values outside that range with a `ValidationError`.

5.4 WHEN the caller omits a required field (`firstName`, `lastName`, `email`, or `password`) from a `CreateUserRequest`, THE SYSTEM SHALL return HTTP 422 with a `ValidationError` identifying each missing field.

5.5 WHEN the caller provides a `{userId}` path parameter that is not a valid UUID, THE SYSTEM SHALL return HTTP 422 with a `ValidationError` indicating the format requirement.

5.6 WHEN the caller sends a request body that is not valid JSON, THE SYSTEM SHALL return HTTP 422 with a `ValidationError`.

---

### Requirement 6: Authentication and Authorization

**User Story:** As a system operator, I want protected endpoints to reject unauthenticated requests at the API Gateway layer, so that Lambda functions are never invoked without a valid identity.

#### Acceptance Criteria

6.1 WHEN a caller invokes any endpoint other than `POST /users`, THE SYSTEM SHALL validate the Bearer Token against the Cognito User Pool using the API Gateway JWT Authorizer before forwarding the request to the Lambda Function.

6.2 WHEN the JWT Authorizer determines that the Bearer Token is missing, expired, or invalid, THE SYSTEM SHALL return HTTP 401 with an `UnauthorizedError` response body and SHALL NOT invoke the Lambda Function.

6.3 WHEN the JWT Authorizer successfully validates the Bearer Token, THE SYSTEM SHALL forward the request to the Lambda Function.

6.4 WHEN the caller invokes `POST /users`, THE SYSTEM SHALL bypass the JWT Authorizer and SHALL NOT require a Bearer Token.

---

### Requirement 7: Error Response Format

**User Story:** As a caller, I want all error responses to follow a consistent JSON schema, so that I can parse and handle errors uniformly.

#### Acceptance Criteria

7.1 WHEN THE SYSTEM returns HTTP 401, THE SYSTEM SHALL include a JSON body conforming to the `UnauthorizedError` schema with `code` set to `UNAUTHORIZED` and a human-readable `message`.

7.2 WHEN THE SYSTEM returns HTTP 404, THE SYSTEM SHALL include a JSON body conforming to the `NotFoundError` schema with `code` set to `NOT_FOUND` and a human-readable `message`.

7.3 WHEN THE SYSTEM returns HTTP 409, THE SYSTEM SHALL include a JSON body conforming to the `ConflictError` schema with `code` set to `CONFLICT`, a human-readable `message`, and the `field` that caused the conflict.

7.4 WHEN THE SYSTEM returns HTTP 422, THE SYSTEM SHALL include a JSON body conforming to the `ValidationError` schema with `code` set to `VALIDATION_ERROR`, a top-level `message`, and an `errors` array where each element contains the offending `field` and a human-readable `message`.

7.5 THE SYSTEM SHALL return `Content-Type: application/json` on all error responses.

---

### Requirement 8: Non-Functional — Lambda Cold Start Awareness

**User Story:** As a system operator, I want the Lambda functions to be configured to minimize observable latency from cold starts, so that the API meets acceptable response-time expectations under infrequent or burst traffic.

#### Acceptance Criteria

8.1 THE SYSTEM SHALL configure each Lambda Function with a memory allocation and timeout value that balances cold-start duration with cost, as specified in the SAM Template.

8.2 WHEN the SAM Template is deployed, THE SYSTEM SHALL enable Lambda SnapStart for Java 21 on each Lambda Function to reduce cold-start latency.

---

### Requirement 9: Non-Functional — IAM Least Privilege

**User Story:** As a security engineer, I want each Lambda function's IAM execution role to grant only the permissions it requires, so that the blast radius of a compromised function is minimized.

#### Acceptance Criteria

9.1 THE SYSTEM SHALL define a dedicated IAM Execution Role for each Lambda Function in the SAM Template.

9.2 THE SYSTEM SHALL grant each IAM Execution Role only the specific Amazon Cognito API actions required for that function's operation and SHALL NOT attach broad policies such as `AdministratorAccess` or `AmazonCognitoPowerUser`.

9.3 THE SYSTEM SHALL scope each IAM Execution Role's Cognito resource ARN to the specific Cognito User Pool used by the system, not to a wildcard resource.

9.4 THE SYSTEM SHALL grant Lambda Functions basic execution permissions (CloudWatch Logs write access) through the `AWSLambdaBasicExecutionRole` managed policy or an equivalent least-privilege inline policy.

---

### Requirement 10: Data Management — Cognito as Sole Data Store

**User Story:** As a system architect, I want all user data to live exclusively in Amazon Cognito, so that there is no secondary database to provision, synchronize, or secure.

#### Acceptance Criteria

10.1 THE SYSTEM SHALL store `firstName`, `lastName`, `email`, and `createdAt` as custom or standard attributes on the Cognito User Pool user record.

10.2 THE SYSTEM SHALL use the Cognito-generated sub (subject claim) as the canonical User ID returned in API responses.

10.3 THE SYSTEM SHALL NOT provision or reference any relational database, NoSQL database, or other persistent data store outside of the Cognito User Pool.

10.4 WHEN a user is deleted via `DELETE /users/{userId}`, THE SYSTEM SHALL invoke the Cognito `AdminDeleteUser` API (or equivalent) to remove the record from the Cognito User Pool.

10.5 WHEN user attributes are updated via `PUT /users/{userId}`, THE SYSTEM SHALL invoke the Cognito `AdminUpdateUserAttributes` API (or equivalent) to persist the changes in the Cognito User Pool.
