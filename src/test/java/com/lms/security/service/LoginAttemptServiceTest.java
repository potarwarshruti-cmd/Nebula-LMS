package com.lms.security.service;

import com.lms.security.config.SecurityProperties;
import com.lms.security.entity.User;
import com.lms.security.enums.Role;
import com.lms.security.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    @Mock
    private UserRepository userRepository;

    private LoginAttemptService loginAttemptService;

    @BeforeEach
    void setUp() {
        SecurityProperties properties = new SecurityProperties();
        properties.setMaxFailedLoginAttempts(5);
        properties.setLockDurationMinutes(15L);
        loginAttemptService = new LoginAttemptService(userRepository, properties);
    }

    @Test
    void recordFailedAttempt_shouldLockAccountAndSetLockedAtAfterFifthFailure() {
        User user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setFailedLoginAttempts(4);
        when(userRepository.findByEmailIgnoreCase("alice@lms.edu")).thenReturn(Optional.of(user));

        loginAttemptService.recordFailedAttempt("alice@lms.edu");

        assertThat(user.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(user.isAccountLocked()).isTrue();
        assertThat(user.getLockedAt()).isNotNull();
        verify(userRepository).save(user);
    }

    @Test
    void unlockIfLockExpired_shouldUnlockAfterLockDuration() {
        User user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setAccountLocked(true);
        user.setFailedLoginAttempts(5);
        user.setLockedAt(Instant.now().minus(Duration.ofMinutes(16)));
        when(userRepository.findByEmailIgnoreCase("alice@lms.edu")).thenReturn(Optional.of(user));

        loginAttemptService.unlockIfLockExpired("alice@lms.edu");

        assertThat(user.isAccountLocked()).isFalse();
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLockedAt()).isNull();
        verify(userRepository).save(user);
    }

    @Test
    void unlockIfLockExpired_shouldKeepAccountLockedBeforeDurationExpires() {
        User user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setAccountLocked(true);
        user.setFailedLoginAttempts(5);
        user.setLockedAt(Instant.now().minus(Duration.ofMinutes(5)));
        when(userRepository.findByEmailIgnoreCase("alice@lms.edu")).thenReturn(Optional.of(user));

        loginAttemptService.unlockIfLockExpired("alice@lms.edu");

        assertThat(user.isAccountLocked()).isTrue();
        assertThat(user.getFailedLoginAttempts()).isEqualTo(5);
        verify(userRepository, never()).save(user);
    }

    @Test
    void resetFailedAttempts_shouldClearCountAndUnlock() {
        User user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setFailedLoginAttempts(5);
        user.setAccountLocked(true);
        user.setLockedAt(Instant.now());

        loginAttemptService.resetFailedAttempts(user);

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.isAccountLocked()).isFalse();
        assertThat(user.getLockedAt()).isNull();
        verify(userRepository).save(user);
    }
}
