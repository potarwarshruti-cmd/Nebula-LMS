package com.lms.security.service;

import com.lms.security.dto.response.UserResponse;
import com.lms.security.entity.User;
import com.lms.security.enums.AccountStatus;
import com.lms.security.enums.Role;
import com.lms.security.exception.ResourceNotFoundException;
import com.lms.security.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private UserService userService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("Alice", "alice@lms.edu", "encoded", Role.STUDENT);
        user.setId(5L);
        user.setCreatedAt(Instant.now());
    }

    @Test
    void updateUserStatus_shouldRevokeTokensWhenDeactivating() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = userService.updateUserStatus(5L, AccountStatus.INACTIVE);

        assertThat(response.status()).isEqualTo(AccountStatus.INACTIVE);
        verify(refreshTokenService).revokeAllUserTokens(5L);
    }

    @Test
    void unlockUserAccount_shouldResetLockAndAttempts() {
        user.setAccountLocked(true);
        user.setFailedLoginAttempts(5);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = userService.unlockUserAccount(5L);

        assertThat(response.accountLocked()).isFalse();
        assertThat(user.getFailedLoginAttempts()).isZero();
    }

    @Test
    void updateUserRole_shouldThrowWhenUserMissing() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateUserRole(404L, Role.INSTRUCTOR))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
