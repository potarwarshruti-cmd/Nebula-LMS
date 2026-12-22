# Standalone LMS Security Module

A standalone, production-structured Learning Management System (LMS) Security Module built with Java and Spring Boot `3.5.x`. It implements stateless JWT authentication, database-backed refresh tokens, BCrypt password hashing, role-based access control (RBAC), account locking after consecutive failed login attempts, active/inactive user status management, centralized JSON exception handling, and OpenAPI/Swagger documentation.

---

## Technology Stack

- **Language:** Java (compiled to Java 21 bytecode)
- **Framework:** Spring Boot `3.5.16`
- **Security:** Spring Security 6 (`SecurityFilterChain`, `@EnableMethodSecurity`, stateless sessions)
- **Authentication:** JWT (`jjwt` `0.12.6`, HS256) + database-persisted Refresh Tokens
- **Password Hashing:** BCrypt (`BCryptPasswordEncoder`)
- **ORM / Persistence:** Spring Data JPA / Hibernate
- **Databases:** H2 (local development & tests), MySQL, PostgreSQL
- **Validation:** Jakarta Bean Validation (`@NotBlank`, `@NotNull`, `@Email`, `@Size`, `@Pattern`)
- **API Docs:** Springdoc OpenAPI (`springdoc-openapi-starter-webmvc-ui` `2.8.13`)
- **Testing:** JUnit 5, Mockito, Spring MockMvc

---

## Prerequisites

- JDK 21 or newer (verified on Temurin JDK 25 with `--release 21`)
- Apache Maven 3.9+
- Optional for production mode: MySQL 8+ or PostgreSQL 15+

---

## Project Setup Instructions

1. Clone or open the repository directory:
   ```bash
   cd lms-security-module
   ```
2. Build and run the test suite (uses the `local` profile with H2 in-memory storage):
   ```bash
   mvn clean test
   ```

---

## Database Configuration

Configuration is managed in `src/main/resources/application.yml` and `src/main/resources/application-local.yml`.

### Local Development (H2 — Default)
By default, `SPRING_PROFILES_ACTIVE` defaults to `local`, which configures an in-memory H2 database (`jdbc:h2:mem:lmsdb`), `ddl-auto: create-drop`, and a local-only JWT fallback secret.

### Production (MySQL or PostgreSQL)
Set `SPRING_PROFILES_ACTIVE=prod` and provide environment variables for database credentials and secrets:

#### MySQL Example
```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL="jdbc:mysql://localhost:3306/lms_security?useSSL=true&serverTimezone=UTC"
export DB_DRIVER="com.mysql.cj.jdbc.Driver"
export DB_USERNAME="lms_user"
export DB_PASSWORD="your-strong-db-password"
export JPA_DDL_AUTO="validate"
export JWT_SECRET="replace-with-a-cryptographically-random-32-plus-byte-secret"
```

#### PostgreSQL Example
```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL="jdbc:postgresql://localhost:5432/lms_security"
export DB_DRIVER="org.postgresql.Driver"
export DB_USERNAME="lms_user"
export DB_PASSWORD="your-strong-db-password"
export JPA_DDL_AUTO="validate"
export JWT_SECRET="replace-with-a-cryptographically-random-32-plus-byte-secret"
```

### Admin Provisioning Rules
Public registration (`POST /api/auth/register`) strictly prohibits `ADMIN` role assignment (`403 Forbidden`). An initial `ADMIN` account can be provisioned safely via externalized bootstrap properties/environment variables (`BOOTSTRAP_ADMIN_ENABLED=true`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`). In the `local` profile only, a development admin (`admin@lms.local`) is bootstrapped if not already present. Once logged in, an `ADMIN` can promote other users via `PUT /api/admin/users/{id}/role`.

---

## How to Run the Application

### Run Locally (H2 Profile)
```bash
mvn spring-boot:run
```
The server starts on `http://localhost:8080`.

### Package and Run JAR
```bash
mvn clean package
java -jar target/lms-security-module-1.0.0.jar
```

---

## User Role and Permission Table

| Capability | STUDENT | INSTRUCTOR | ADMIN |
|---|:---:|:---:|:---:|
| Public Registration (`STUDENT` / `INSTRUCTOR`) | Yes | Yes | No (Provisioned / Promoted) |
| Login / Refresh / Logout | Yes | Yes | Yes |
| View Own Profile (`GET /api/me`) | Yes | Yes | Yes |
| View Courses (`GET /api/courses`) | Yes | Yes | Yes |
| Create Courses (`POST /api/courses`) | No (`403`) | Yes | Yes |
| Delete Courses (`DELETE /api/courses/{id}`) | No (`403`) | No (`403`) | Yes |
| List All Users (`GET /api/admin/users`) | No (`403`) | No (`403`) | Yes |
| Change User Role (`PUT /api/admin/users/{id}/role`) | No (`403`) | No (`403`) | Yes |
| Activate/Deactivate User (`PUT /api/admin/users/{id}/status`) | No (`403`) | No (`403`) | Yes |
| Unlock Locked User (`PUT /api/admin/users/{id}/unlock`) | No (`403`) | No (`403`) | Yes |

---

## Authentication Flow

1. **Register (`POST /api/auth/register`)**: Client submits `name`, `email`, `password` (8–100 chars, uppercase, lowercase, digit, special char), and `role` (`STUDENT` or `INSTRUCTOR`). Password is hashed with BCrypt and the user is stored as `ACTIVE`.
2. **Login (`POST /api/auth/login`)**: Credentials are verified via Spring Security `AuthenticationManager`.
   - Inactive accounts (`INACTIVE`) and locked accounts (`accountLocked = true`) are rejected with `403 Forbidden`.
   - Bad credentials increment `failedLoginAttempts` and return `401 Unauthorized`. After **5 consecutive failures**, the account is locked (`accountLocked = true`, `lockedAt` recorded). Locked accounts automatically unlock after the configured lock duration (`ACCOUNT_LOCK_DURATION_MINUTES`, default 15 minutes) or immediately via an `ADMIN` call to `PUT /api/admin/users/{id}/unlock`.
   - Successful login resets `failedLoginAttempts` to `0`, generates a short-lived JWT access token (~15 minutes) containing user identity and role claims, and persists a cryptographic refresh token in the `refresh_tokens` table.
3. **Authorize Protected APIs**: Requests include `Authorization: Bearer <accessToken>`. `JwtAuthenticationFilter` validates signature, expiration, user status, and lock state before populating `SecurityContextHolder`.
4. **Refresh Access Token (`POST /api/auth/refresh`)**: Validates that the refresh token exists, is not revoked, is not expired, and belongs to an active, unlocked user before issuing a new access token.
5. **Logout (`POST /api/auth/logout`)**: Requires an authenticated JWT and marks the user's refresh token as `revoked = true` so it can never be reused.

---

## API Endpoint Documentation

### Authentication APIs
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/auth/register` | Public | Register a new `STUDENT` or `INSTRUCTOR` (`201 Created`) |
| `POST` | `/api/auth/login` | Public | Authenticate and receive access + refresh tokens (`200 OK`) |
| `POST` | `/api/auth/refresh` | Public | Obtain a new access token using a valid refresh token (`200 OK`) |
| `POST` | `/api/auth/logout` | Authenticated | Revoke the provided refresh token (`200 OK`) |

### User Management APIs
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/me` | Authenticated | Retrieve current user's profile (`200 OK`) |
| `GET` | `/api/admin/users` | `ADMIN` | List all users (`200 OK`) |
| `PUT` | `/api/admin/users/{id}/role` | `ADMIN` | Update a user's role (`200 OK`) |
| `PUT` | `/api/admin/users/{id}/status` | `ADMIN` | Set `ACTIVE` or `INACTIVE` status; deactivating revokes active tokens (`200 OK`) |
| `PUT` | `/api/admin/users/{id}/unlock` | `ADMIN` | Reset failed attempts and unlock an account (`200 OK`) |

### Course APIs
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/courses` | Authenticated | List all courses (`200 OK`) |
| `POST` | `/api/courses` | `INSTRUCTOR`, `ADMIN` | Create a new course (`201 Created`) |
| `DELETE` | `/api/courses/{id}` | `ADMIN` | Delete a course by ID (`200 OK`) |

---

## How to Test the APIs

1. **Automated Test Suite**:
   ```bash
   mvn clean test
   ```
   Covers unit tests (`AuthServiceTest`, `JwtServiceTest`, `LoginAttemptServiceTest`, `RefreshTokenServiceTest`, `CourseServiceTest`, `UserServiceTest`) and full Spring Boot + `MockMvc` security integration tests (`SecurityIntegrationTest`).

2. **Swagger UI**:
   - Start the application and open `http://localhost:8080/swagger-ui.html`.
   - Call `POST /api/auth/login`, copy `accessToken`, click **Authorize**, enter the JWT token, and test protected endpoints directly.

3. **Postman Collection**:
   - Import `postman/lms-security-module.postman_collection.json` into Postman.
   - Run requests in sequence to verify registration, login, RBAC enforcement across `STUDENT`, `INSTRUCTOR`, and `ADMIN`, token refresh, logout, and revoked-token rejection.
