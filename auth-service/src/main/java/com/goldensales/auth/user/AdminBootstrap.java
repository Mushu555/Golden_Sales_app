package com.goldensales.auth.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Creates the first ADMIN account on startup when BOOTSTRAP_ADMIN_EMAIL and
 * BOOTSTRAP_ADMIN_PASSWORD are set. Registration only ever creates USER accounts,
 * so without this nobody could create products, customers or sales.
 *
 * It never changes an existing account. Remove the variables once the admin exists.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String name;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${auth.bootstrap-admin.email:}") String email,
            @Value("${auth.bootstrap-admin.password:}") String password,
            @Value("${auth.bootstrap-admin.name:Administrator}") String name) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
        this.name = name;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }

        if (password.length() < 8 || password.length() > 72) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_PASSWORD must be 8 to 72 characters long");
        }

        String normalized = email.trim().toLowerCase(Locale.ROOT);

        userRepository.findByEmailIgnoreCase(normalized).ifPresentOrElse(
                existing -> {
                    if (!Role.ADMIN.equals(existing.getRole())) {
                        log.warn("Bootstrap admin {} already exists as {}; leaving it unchanged",
                                normalized, existing.getRole());
                    }
                },
                () -> {
                    userRepository.save(new User(
                            name.trim(), normalized, passwordEncoder.encode(password), Role.ADMIN));
                    log.info("Created bootstrap admin account {}", normalized);
                });
    }
}
