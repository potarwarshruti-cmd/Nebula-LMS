package com.lms.security.service;

import com.lms.security.dto.request.LoginRequest;
import com.lms.security.dto.request.LogoutRequest;
import com.lms.security.dto.request.RefreshTokenRequest;
import com.lms.security.dto.request.RegisterRequest;
import com.lms.security.dto.response.AuthResponse;
import com.lms.security.dto.response.MessageResponse;
import com.lms.security.dto.response.UserResponse;
import com.lms.security.entity.RefreshToken;
import com.lms.security.entity.User;
import com.lms.security.enums.Role;
import com.lms.security.exception.DuplicateEmailException;
import com.lms.security.exception.ForbiddenOperationException;
import com.lms.security.repository.UserRepository;
import com.lms.security.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private LoginAttemptService loginAttemptService;

    @InjectMocks
    private AuthService authService;

    private User student;

    @BeforeEach
    void setUp() {
        student = new User("Alice", "alice@lms.edu", "$2a$10$encoded", Role.STUDENT);
        student.setId(1L);
        student.setCreatedAt(Instant.now());
    }

    @Test
    void register_shouldEncodePasswordAndSaveStudent() {
        RegisterRequest request = new RegisterRequest("Alice", "Alice@LMS.edu", "Pass@1234", Role.STUDENT);
        when(userRepository.existsByEmailIgnoreCase("alice@lms.edu")).thenReturn(false);
        when(passwordEncoder.encode("Pass@1234")).thenReturn("$2a$10$encoded");
        when(userRepository.save(any(User.class))).thenReturn(student);

        UserResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getPassword()).isEqualTo("$2a$10$encoded");
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("alice@lms.edu");
        assertThat(response.email()).isEqualTo("alice@lms.edu");
        assertThat(response.role()).isEqualTo(Role.STUDENT);
    }

    @Test
    void register_shouldRejectAdminRoleDuringPublicRegistration() {
        RegisterRequest request = new RegisterRequest("Mallory", "mallory@lms.edu", "Pass@1234", Role.ADMIN);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("ADMIN role cannot be assigned");
    }

    @Test
    void register_shouldThrowDuplicateEmailWhenEmailExists() {
        RegisterRequest request = new RegisterRequest("Alice", "alice@lms.edu", "Pass@1234", Role.STUDENT);
        when(userRepository.existsByEmailIgnoreCase("alice@lms.edu")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void login_shouldReturnTokensAndResetAttemptsOnSuccess() {
        LoginRequest request = new LoginRequest("alice@lms.edu", "Pass@1234");
        RefreshToken refreshToken = new RefreshToken("refresh-123", student, Instant.now().plusSeconds(3600));

        when(userRepository.findByEmailIgnoreCase("alice@lms.edu")).thenReturn(Optional.of(student));
        when(jwtService.generateAccessToken(student)).thenReturn("jwt-access-token");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);
        when(refreshTokenService.createRefreshToken(student)).thenReturn(refreshToken);

        AuthResponse response = authService.login(request);

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(loginAttemptService).resetFailedAttempts(student);
        assertThat(response.accessToken()).isEqualTo("jwt-access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-123");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(900L);
    }

    @Test
    void login_shouldRecordFailedAttemptOnBadCredentials() {
        LoginRequest request = new LoginRequest("alice@lms.edu", "WrongPass");
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(loginAttemptService).recordFailedAttempt("alice@lms.edu");
    }

    @Test
    void refreshToken_shouldIssueNewAccessToken() {
        RefreshToken refreshToken = new RefreshToken("refresh-123", student, Instant.now().plusSeconds(3600));
        when(refreshTokenService.validateRefreshToken("refresh-123")).thenReturn(refreshToken);
        when(jwtService.generateAccessToken(student)).thenReturn("new-access-token");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);

        AuthResponse response = authService.refreshToken(new RefreshTokenRequest("refresh-123"));

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-123");
    }

    @Test
    void logout_shouldRevokeRefreshToken() {
        MessageResponse response = authService.logout(new LogoutRequest("refresh-123"), "alice@lms.edu");

        verify(refreshTokenService).revokeToken("refresh-123", "alice@lms.edu");
        assertThat(response.message()).isEqualTo("Logged out successfully");
    }
}
