package com.lms.security.service;

import com.lms.security.config.JwtProperties;
import com.lms.security.entity.RefreshToken;
import com.lms.security.entity.User;
import com.lms.security.enums.AccountStatus;
import com.lms.security.exception.ForbiddenOperationException;
import com.lms.security.exception.InvalidTokenException;
import com.lms.security.repository.RefreshTokenRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public RefreshToken createRefreshToken(User user) {
        String tokenValue = generateSecureToken();
        Instant expiryDate = Instant.now().plusMillis(jwtProperties.getRefreshTokenExpirationMs());
        RefreshToken refreshToken = new RefreshToken(tokenValue, user, expiryDate);
        return refreshTokenRepository.save(refreshToken);
    }

    @Transactional(readOnly = true)
    public RefreshToken validateRefreshToken(String token) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        if (refreshToken.isRevoked()) {
            throw new InvalidTokenException("Refresh token has been revoked");
        }

        if (refreshToken.isExpired()) {
            throw new InvalidTokenException("Refresh token has expired");
        }

        User user = refreshToken.getUser();
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new DisabledException("User account is inactive");
        }
        if (user.isAccountLocked()) {
            throw new LockedException("User account is locked");
        }

        return refreshToken;
    }

    @Transactional
    public void revokeToken(String token, String authenticatedEmail) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        if (!refreshToken.getUser().getEmail().equalsIgnoreCase(authenticatedEmail)) {
            throw new ForbiddenOperationException("You cannot revoke another user's refresh token");
        }

        if (!refreshToken.isRevoked()) {
            refreshToken.setRevoked(true);
            refreshTokenRepository.save(refreshToken);
        }
    }

    @Transactional
    public void revokeAllUserTokens(Long userId) {
        refreshTokenRepository.revokeAllActiveTokensByUserId(userId);
    }

    private String generateSecureToken() {
        byte[] randomBytes = new byte[48];
        SECURE_RANDOM.nextBytes(randomBytes);
        return BASE64_URL_ENCODER.encodeToString(randomBytes);
    }
}
