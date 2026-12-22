package com.lms.security.service;

import com.lms.security.config.SecurityProperties;
import com.lms.security.entity.User;
import com.lms.security.repository.UserRepository;
import com.lms.security.util.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class LoginAttemptService {

    private final UserRepository userRepository;
    private final SecurityProperties securityProperties;

    public LoginAttemptService(UserRepository userRepository, SecurityProperties securityProperties) {
        this.userRepository = userRepository;
        this.securityProperties = securityProperties;
    }

    @Transactional
    public void recordFailedAttempt(String email) {
        String normalizedEmail = SecurityUtils.normalizeEmail(email);
        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
            if (!user.isAccountLocked()) {
                int newAttempts = user.getFailedLoginAttempts() + 1;
                user.setFailedLoginAttempts(newAttempts);
                if (newAttempts >= securityProperties.getMaxFailedLoginAttempts()) {
                    user.setAccountLocked(true);
                    user.setLockedAt(Instant.now());
                }
                userRepository.save(user);
            }
        });
    }

    @Transactional
    public void unlockIfLockExpired(String email) {
        String normalizedEmail = SecurityUtils.normalizeEmail(email);
        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
            if (user.isAccountLocked() && user.getLockedAt() != null) {
                Instant unlockTime = user.getLockedAt()
                        .plus(Duration.ofMinutes(securityProperties.getLockDurationMinutes()));
                if (!Instant.now().isBefore(unlockTime)) {
                    user.setAccountLocked(false);
                    user.setFailedLoginAttempts(0);
                    user.setLockedAt(null);
                    userRepository.save(user);
                }
            }
        });
    }

    @Transactional
    public void resetFailedAttempts(User user) {
        if (user.getFailedLoginAttempts() > 0 || user.isAccountLocked() || user.getLockedAt() != null) {
            user.setFailedLoginAttempts(0);
            user.setAccountLocked(false);
            user.setLockedAt(null);
            userRepository.save(user);
        }
    }
}
