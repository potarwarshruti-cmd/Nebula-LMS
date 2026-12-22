package com.lms.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.security.config.JwtProperties;
import com.lms.security.dto.request.CreateCourseRequest;
import com.lms.security.dto.request.LoginRequest;
import com.lms.security.dto.request.LogoutRequest;
import com.lms.security.dto.request.RefreshTokenRequest;
import com.lms.security.dto.request.RegisterRequest;
import com.lms.security.dto.request.UpdateRoleRequest;
import com.lms.security.dto.request.UpdateStatusRequest;
import com.lms.security.entity.User;
import com.lms.security.enums.AccountStatus;
import com.lms.security.enums.Role;
import com.lms.security.repository.CourseRepository;
import com.lms.security.repository.RefreshTokenRepository;
import com.lms.security.repository.UserRepository;
import com.lms.security.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        courseRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void registerUser_shouldSucceedAndNeverExposePassword() throws Exception {
        RegisterRequest request = new RegisterRequest("Alice Student", "alice@lms.edu", "StrongPass@1", Role.STUDENT);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice@lms.edu"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerUser_shouldFailWithConflictOnDuplicateEmail() throws Exception {
        RegisterRequest request = new RegisterRequest("Alice", "duplicate@lms.edu", "StrongPass@1", Role.STUDENT);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void registerUser_shouldRejectAdminRoleDuringPublicRegistration() throws Exception {
        RegisterRequest request = new RegisterRequest("Hacker", "hacker@lms.edu", "StrongPass@1", Role.ADMIN);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void registerUser_shouldReturnValidationErrorsForWeakPassword() throws Exception {
        RegisterRequest request = new RegisterRequest("Alice", "not-an-email", "weak", Role.STUDENT);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }

    @Test
    void login_shouldGenerateTokensAndRejectInvalidCredentials() throws Exception {
        createUser("Bob", "bob@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);

        LoginRequest validLogin = new LoginRequest("bob@lms.edu", "StrongPass@1");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        LoginRequest invalidLogin = new LoginRequest("bob@lms.edu", "WrongPassword@1");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void login_shouldLockAccountAfterFiveConsecutiveFailedAttemptsAndAdminCanUnlock() throws Exception {
        User user = createUser("Locked User", "locked@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);
        User admin = createUser("Admin User", "admin@lms.edu", "AdminPass@1", Role.ADMIN, AccountStatus.ACTIVE);

        LoginRequest wrongLogin = new LoginRequest("locked@lms.edu", "WrongPass@1");
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(wrongLogin)))
                    .andExpect(status().isUnauthorized());
        }

        User updated = userRepository.findById(user.getId()).orElseThrow();
        assertThat(updated.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(updated.isAccountLocked()).isTrue();

        // Even with the correct password, locked account must be rejected
        LoginRequest correctLogin = new LoginRequest("locked@lms.edu", "StrongPass@1");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(correctLogin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Admin unlocks the account
        String adminToken = loginAndGetAccessToken("admin@lms.edu", "AdminPass@1");
        mockMvc.perform(put("/api/admin/users/" + user.getId() + "/unlock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountLocked").value(false));

        // User can now log in again
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(correctLogin)))
                .andExpect(status().isOk());
    }

    @Test
    void login_shouldAutomaticallyUnlockAccountAfterLockDurationExpires() throws Exception {
        User user = createUser("Timed Lock", "timed@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);
        user.setAccountLocked(true);
        user.setFailedLoginAttempts(5);
        user.setLockedAt(java.time.Instant.now().minus(java.time.Duration.ofMinutes(16)));
        userRepository.save(user);

        LoginRequest correctLogin = new LoginRequest("timed@lms.edu", "StrongPass@1");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(correctLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        User unlocked = userRepository.findById(user.getId()).orElseThrow();
        assertThat(unlocked.isAccountLocked()).isFalse();
        assertThat(unlocked.getFailedLoginAttempts()).isZero();
        assertThat(unlocked.getLockedAt()).isNull();
    }

    @Test
    void inactiveUser_shouldNotBeAbleToLogin() throws Exception {
        createUser("Inactive", "inactive@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.INACTIVE);

        LoginRequest login = new LoginRequest("inactive@lms.edu", "StrongPass@1");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void protectedEndpoints_shouldRejectExpiredOrInvalidJwt() throws Exception {
        User user = createUser("Eve", "eve@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);

        JwtProperties expiredProps = new JwtProperties();
        expiredProps.setSecret("local-dev-only-change-in-production-minimum-256-bit-secret-key-987654");
        expiredProps.setAccessTokenExpirationMs(-5000L);
        JwtService expiredJwtService = new JwtService(expiredProps);
        String expiredToken = expiredJwtService.generateAccessToken(user);

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void courseRbac_shouldEnforceStudentInstructorAndAdminPermissions() throws Exception {
        createUser("Student", "student@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);
        createUser("Instructor", "instructor@lms.edu", "StrongPass@1", Role.INSTRUCTOR, AccountStatus.ACTIVE);
        createUser("Admin", "admin@lms.edu", "StrongPass@1", Role.ADMIN, AccountStatus.ACTIVE);

        String studentToken = loginAndGetAccessToken("student@lms.edu", "StrongPass@1");
        String instructorToken = loginAndGetAccessToken("instructor@lms.edu", "StrongPass@1");
        String adminToken = loginAndGetAccessToken("admin@lms.edu", "StrongPass@1");

        CreateCourseRequest courseRequest = new CreateCourseRequest(
                "Spring Security Mastery",
                "Detailed course covering JWT, RBAC, and Spring Security 6."
        );

        // STUDENT cannot create courses
        mockMvc.perform(post("/api/courses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(courseRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // INSTRUCTOR can create courses
        MvcResult createResult = mockMvc.perform(post("/api/courses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + instructorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(courseRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Spring Security Mastery"))
                .andReturn();

        long courseId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // STUDENT can view courses
        mockMvc.perform(get("/api/courses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(courseId));

        // STUDENT and INSTRUCTOR cannot delete courses
        mockMvc.perform(delete("/api/courses/" + courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/courses/" + courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + instructorToken))
                .andExpect(status().isForbidden());

        // Only ADMIN can delete courses
        mockMvc.perform(delete("/api/courses/" + courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Course deleted successfully"));

        // Deleting missing course returns 404
        mockMvc.perform(delete("/api/courses/" + courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void refreshToken_shouldBeRejectedAfterLogoutRevocation() throws Exception {
        createUser("Alice", "alice@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);

        JsonNode tokens = loginAndGetTokenPayload("alice@lms.edu", "StrongPass@1");
        String accessToken = tokens.get("accessToken").asText();
        String refreshToken = tokens.get("refreshToken").asText();

        // Refresh works before logout
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // Logout revokes the refresh token
        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LogoutRequest(refreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));

        // Refresh must now be rejected
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void adminUserManagement_shouldAllowAdminAndForbidNonAdmin() throws Exception {
        User student = createUser("Student", "student@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);
        createUser("Instructor", "instructor@lms.edu", "StrongPass@1", Role.INSTRUCTOR, AccountStatus.ACTIVE);
        createUser("Admin", "admin@lms.edu", "StrongPass@1", Role.ADMIN, AccountStatus.ACTIVE);

        String studentToken = loginAndGetAccessToken("student@lms.edu", "StrongPass@1");
        String instructorToken = loginAndGetAccessToken("instructor@lms.edu", "StrongPass@1");
        String adminToken = loginAndGetAccessToken("admin@lms.edu", "StrongPass@1");

        // Student and Instructor cannot access /api/admin/users
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + instructorToken))
                .andExpect(status().isForbidden());

        // Admin can list users, update role, and deactivate user via PUT
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(put("/api/admin/users/" + student.getId() + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRoleRequest(Role.INSTRUCTOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("INSTRUCTOR"));

        mockMvc.perform(put("/api/admin/users/" + student.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateStatusRequest(AccountStatus.INACTIVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void corsPreflight_shouldAllowFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
    }

    @Test
    void authenticatedProfileAndSwaggerDocs_shouldWorkAsExpected() throws Exception {
        createUser("Profile User", "profile@lms.edu", "StrongPass@1", Role.STUDENT, AccountStatus.ACTIVE);
        String token = loginAndGetAccessToken("profile@lms.edu", "StrongPass@1");

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("profile@lms.edu"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"some-token\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{malformed-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
                .andExpect(jsonPath("$.paths['/api/courses']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/users']").exists());
    }

    private User createUser(String name, String email, String rawPassword, Role role, AccountStatus status) {
        User user = new User(name, email, passwordEncoder.encode(rawPassword), role);
        user.setStatus(status);
        return userRepository.save(user);
    }

    private String loginAndGetAccessToken(String email, String password) throws Exception {
        return loginAndGetTokenPayload(email, password).get("accessToken").asText();
    }

    private JsonNode loginAndGetTokenPayload(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
