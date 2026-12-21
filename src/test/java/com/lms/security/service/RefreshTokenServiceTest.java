package com.lms.security.service;

import com.lms.security.config.JwtProperties;
import com.lms.security.entity.RefreshToken;
import com.lms.security.entity.User;
import com.lms.security.enums.AccountStatus;
import com.lms.security.enums.Role;
import com.lms.security.exception.ForbiddenOperationException;
import com.lms.security.exception.InvalidTokenException;
import com.lms.security.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService refreshTokenService;
    private User activeUser;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setRefreshTokenExpirationMs(604800000L);
        refreshTokenService = new RefreshTokenService(refreshTokenRepository, jwtProperties);
        activeUser = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        activeUser.setId(1L);
        activeUser.setStatus(AccountStatus.ACTIVE);
    }

    @Test
    void createRefreshToken_shouldPersistUnrevokedToken() {
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken created = refreshTokenService.createRefreshToken(activeUser);

        assertThat(created.getToken()).isNotBlank();
        assertThat(created.isRevoked()).isFalse();
        assertThat(created.getExpiryDate()).isAfter(Instant.now());
    }

    @Test
    void validateRefreshToken_shouldRejectRevokedToken() {
        RefreshToken token = new RefreshToken("revoked-token", activeUser, Instant.now().plusSeconds(300));
        token.setRevoked(true);
        when(refreshTokenRepository.findByToken("revoked-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.validateRefreshToken("revoked-token"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("revoked");
    }

    @Test
    void validateRefreshToken_shouldRejectExpiredToken() {
        RefreshToken token = new RefreshToken("expired-token", activeUser, Instant.now().minusSeconds(10));
        when(refreshTokenRepository.findByToken("expired-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.validateRefreshToken("expired-token"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void revokeToken_shouldRejectWhenOwnedByDifferentUser() {
        RefreshToken token = new RefreshToken("alice-token", activeUser, Instant.now().plusSeconds(300));
        when(refreshTokenRepository.findByToken("alice-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.revokeToken("alice-token", "other@lms.edu"))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void revokeToken_shouldMarkTokenRevokedForOwner() {
        RefreshToken token = new RefreshToken("alice-token", activeUser, Instant.now().plusSeconds(300));
        when(refreshTokenRepository.findByToken("alice-token")).thenReturn(Optional.of(token));

        refreshTokenService.revokeToken("alice-token", "alice@lms.edu");

        assertThat(token.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(token);
    }
}
