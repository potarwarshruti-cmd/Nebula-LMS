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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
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
        loginAttemptService = new LoginAttemptService(userRepository, properties);
    }

    @Test
    void recordFailedAttempt_shouldLockAccountAfterFifthFailure() {
        User user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setFailedLoginAttempts(4);
        when(userRepository.findByEmailIgnoreCase("alice@lms.edu")).thenReturn(Optional.of(user));

        loginAttemptService.recordFailedAttempt("alice@lms.edu");

        assertThat(user.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(user.isAccountLocked()).isTrue();
        verify(userRepository).save(user);
    }

    @Test
    void resetFailedAttempts_shouldClearCountAndUnlock() {
        User user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setFailedLoginAttempts(5);
        user.setAccountLocked(true);

        loginAttemptService.resetFailedAttempts(user);

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.isAccountLocked()).isFalse();
        verify(userRepository).save(user);
    }
}
