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
import com.lms.security.util.SecurityUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService loginAttemptService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.loginAttemptService = loginAttemptService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new ForbiddenOperationException("ADMIN role cannot be assigned during public registration");
        }

        String normalizedEmail = SecurityUtils.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.role()
        );
        User savedUser = userRepository.save(user);
        return UserResponse.from(savedUser);
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = SecurityUtils.normalizeEmail(request.email());
        loginAttemptService.unlockIfLockExpired(normalizedEmail);

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
        } catch (BadCredentialsException ex) {
            loginAttemptService.recordFailedAttempt(normalizedEmail);
            throw new BadCredentialsException("Invalid email or password");
        }

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        loginAttemptService.resetFailedAttempts(user);

        String accessToken = jwtService.generateAccessToken(user);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);

        return new AuthResponse(
                accessToken,
                refreshToken.getToken(),
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenService.validateRefreshToken(request.refreshToken());
        User user = refreshToken.getUser();
        String newAccessToken = jwtService.generateAccessToken(user);

        return new AuthResponse(
                newAccessToken,
                refreshToken.getToken(),
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
    }

    @Transactional
    public MessageResponse logout(LogoutRequest request, String authenticatedEmail) {
        refreshTokenService.revokeToken(request.refreshToken(), authenticatedEmail);
        return MessageResponse.of("Logged out successfully");
    }
}
