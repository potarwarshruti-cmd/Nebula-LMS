package com.lms.security.security;

import com.lms.security.config.JwtProperties;
import com.lms.security.entity.User;
import com.lms.security.enums.Role;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "test-jwt-secret-key-at-least-32-bytes-long-123456";

    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(TEST_SECRET);
        properties.setAccessTokenExpirationMs(900000L);
        jwtService = new JwtService(properties);

        user = new User("Bob", "bob@lms.edu", "encoded", Role.INSTRUCTOR);
        user.setId(7L);
    }

    @Test
    void generateAndValidateToken_shouldExtractUsernameAndRoles() {
        String token = jwtService.generateAccessToken(user);
        CustomUserDetails details = new CustomUserDetails(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo("bob@lms.edu");
        assertThat(jwtService.extractRoles(token)).containsExactly("INSTRUCTOR");
        assertThat(jwtService.isTokenValid(token, details)).isTrue();
    }

    @Test
    void parseClaims_shouldRejectExpiredToken() {
        JwtProperties expiredProps = new JwtProperties();
        expiredProps.setSecret(TEST_SECRET);
        expiredProps.setAccessTokenExpirationMs(-1000L);
        JwtService expiredJwtService = new JwtService(expiredProps);

        String expiredToken = expiredJwtService.generateAccessToken(user);

        assertThatThrownBy(() -> jwtService.parseClaims(expiredToken))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void parseClaims_shouldRejectTamperedToken() {
        String token = jwtService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        assertThatThrownBy(() -> jwtService.parseClaims(tampered))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void parseClaims_shouldRejectMalformedToken() {
        assertThatThrownBy(() -> jwtService.parseClaims("not.a.valid.jwt"))
                .isInstanceOf(MalformedJwtException.class);
    }
}
