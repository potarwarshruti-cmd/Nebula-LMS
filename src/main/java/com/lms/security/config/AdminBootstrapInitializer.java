package com.lms.security.config;

import com.lms.security.entity.User;
import com.lms.security.enums.Role;
import com.lms.security.repository.UserRepository;
import com.lms.security.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final SecurityProperties securityProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapInitializer(
            SecurityProperties securityProperties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.securityProperties = securityProperties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        SecurityProperties.BootstrapAdmin adminConfig = securityProperties.getBootstrapAdmin();
        if (!adminConfig.isEnabled()) {
            return;
        }

        if (!StringUtils.hasText(adminConfig.getEmail()) || !StringUtils.hasText(adminConfig.getPassword())) {
            log.warn("Bootstrap admin is enabled, but email or password is not configured; skipping admin provisioning");
            return;
        }

        String normalizedEmail = SecurityUtils.normalizeEmail(adminConfig.getEmail());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }

        String adminName = StringUtils.hasText(adminConfig.getName())
                ? adminConfig.getName().trim()
                : "System Administrator";

        User admin = new User(
                adminName,
                normalizedEmail,
                passwordEncoder.encode(adminConfig.getPassword()),
                Role.ADMIN
        );
        userRepository.save(admin);
        log.info("Provisioned bootstrap ADMIN account for {}", normalizedEmail);
    }
}
