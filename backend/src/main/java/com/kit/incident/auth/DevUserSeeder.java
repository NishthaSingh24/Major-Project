package com.kit.incident.auth;

import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(1)
@Profile("dev")
@ConditionalOnProperty(prefix = "app.dev-seed", name = "enabled", havingValue = "true")
public class DevUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String devSeedPassword;

    public DevUserSeeder(UserRepository userRepository,
                         PasswordEncoder passwordEncoder,
                         @Value("${app.dev-seed.password:}") String devSeedPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.devSeedPassword = devSeedPassword;
    }

    @Override
    public void run(String... args) {
        if (devSeedPassword == null || devSeedPassword.isBlank()) {
            log.warn("DEV_SEED_PASSWORD is blank; skipping dev user seeding.");
            return;
        }

        seedIfMissing("employee@incident.local", "Demo Employee", Role.EMPLOYEE);
        seedIfMissing("agent@incident.local", "Demo Support Agent", Role.SUPPORT_AGENT);
        seedIfMissing("admin@incident.local", "Demo Admin", Role.ADMIN);
        seedIfMissing("management@incident.local", "Demo Management", Role.MANAGEMENT);
    }

    private void seedIfMissing(String email, String fullName, Role role) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            user = new User();
            user.setEmail(email);
            user.setFullName(fullName);
            user.setPasswordHash(passwordEncoder.encode(devSeedPassword));
            user.setRole(role);
            user.setActive(true);
            userRepository.save(user);
            log.info("Seeded dev user {} with role {}", email, role);
            return;
        }
        if (!passwordEncoder.matches(devSeedPassword, user.getPasswordHash())) {
            user.setPasswordHash(passwordEncoder.encode(devSeedPassword));
            userRepository.save(user);
            log.info("Updated dev seed password for {}", email);
        }
    }
}
