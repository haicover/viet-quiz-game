package com.quizgame.config;

import com.quizgame.entity.UserAccount;
import com.quizgame.entity.UserRole;
import com.quizgame.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/**
 * Seeds the initial ADMIN account from environment variables when no ADMIN exists yet.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String adminUsername;
    private final String adminPassword;

    public AdminBootstrapRunner(
            UserAccountRepository userRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            @Value("${app.bootstrap.admin-username:}") String adminUsername,
            @Value("${app.bootstrap.admin-password:}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(UserRole.ADMIN)) {
            return;
        }
        if (adminUsername == null || adminUsername.isBlank()
                || adminPassword == null || adminPassword.isBlank()) {
            log.warn("No ADMIN account exists and bootstrap credentials are not configured.");
            return;
        }

        String normalized = adminUsername.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(normalized)) {
            return;
        }

        userRepository.save(new UserAccount(
                normalized,
                "Quản trị viên",
                passwordEncoder.encode(adminPassword),
                UserRole.ADMIN,
                Instant.now(clock)
        ));
        log.info("Bootstrapped initial ADMIN account: username={}", normalized);
    }
}
