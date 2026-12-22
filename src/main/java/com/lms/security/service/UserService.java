package com.lms.security.service;

import com.lms.security.dto.response.UserResponse;
import com.lms.security.entity.User;
import com.lms.security.enums.AccountStatus;
import com.lms.security.enums.Role;
import com.lms.security.exception.ResourceNotFoundException;
import com.lms.security.repository.UserRepository;
import com.lms.security.util.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;

    public UserService(UserRepository userRepository, RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUserProfile(String email) {
        User user = userRepository.findByEmailIgnoreCase(SecurityUtils.normalizeEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse updateUserRole(Long userId, Role role) {
        User user = findUserById(userId);
        user.setRole(role);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserStatus(Long userId, AccountStatus status) {
        User user = findUserById(userId);
        user.setStatus(status);
        if (status == AccountStatus.INACTIVE) {
            refreshTokenService.revokeAllUserTokens(userId);
        }
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse unlockUserAccount(Long userId) {
        User user = findUserById(userId);
        user.setAccountLocked(false);
        user.setFailedLoginAttempts(0);
        user.setLockedAt(null);
        return UserResponse.from(userRepository.save(user));
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
    }
}
