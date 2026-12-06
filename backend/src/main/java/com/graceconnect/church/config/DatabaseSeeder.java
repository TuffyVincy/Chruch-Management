package com.graceconnect.church.config;

import com.graceconnect.church.model.User;
import com.graceconnect.church.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DatabaseSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        ensurePrimaryAdmin();
        seedUserIfMissing("superadmin@graceconnect.org", "GraceAdmin@2026", "Super Administrator", "ADMIN");
        seedUserIfMissing("treasurer@graceconnect.org", "Treasurer@2026", "Church Treasurer", "TREASURER");
        seedUserIfMissing("staff@graceconnect.org", "Staff@2026", "Ministry Staff", "STAFF");
    }

    private void ensurePrimaryAdmin() {
        String email = "admin@graceconnect.org";
        String adminPermissions = PermissionConstants.serializePermissions("ADMIN", PermissionConstants.ALL_PERMISSIONS);

        userRepository.findByEmailIgnoreCase(email).ifPresentOrElse(existing -> {
            boolean updated = false;
            if (existing.getActive() == null) {
                existing.setActive(true);
                updated = true;
            }
            if (existing.getPermissions() == null || existing.getPermissions().isBlank()) {
                existing.setPermissions(adminPermissions);
                updated = true;
            }
            if (updated) {
                userRepository.save(existing);
                logger.info("Backfilled RBAC defaults for existing user: {} ({})", existing.getEmail(), existing.getRole());
            } else {
                logger.info("Verified primary user: {} ({})", existing.getEmail(), existing.getRole());
            }
        }, () -> {
            User admin = User.builder()
                    .email(email)
                    .password(passwordEncoder.encode("admin123"))
                    .fullName("System Administrator")
                    .role("ADMIN")
                    .permissions(adminPermissions)
                    .active(true)
                    .build();
            userRepository.save(admin);
            logger.info("Seeded primary user: {} (ADMIN)", email);
        });
    }

    private void seedUserIfMissing(String email, String rawPassword, String fullName, String role) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            logger.info("Verified seeded user present: {} ({})", normalizedEmail, role);
            return;
        }
        String normalizedRole = PermissionConstants.normalizeRole(role);
        String permissions = PermissionConstants.serializePermissions(
                normalizedRole,
                PermissionConstants.getDefaultPermissionsForRole(normalizedRole)
        );
        User user = User.builder()
                .email(normalizedEmail)
                .password(passwordEncoder.encode(rawPassword))
                .fullName(fullName)
                .role(normalizedRole)
                .permissions(permissions)
                .active(true)
                .build();
        userRepository.save(user);
        logger.info("Seeded default user: {} ({})", normalizedEmail, normalizedRole);
    }
}
