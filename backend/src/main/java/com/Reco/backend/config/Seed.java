package com.Reco.backend.config;

import com.Reco.backend.model.Role;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class Seed implements CommandLineRunner {

    private static final String LEGACY_DEFAULT_PASSWORD = "123456789";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** ADMIN_PASSWORD takes precedence; RECO_ADMIN_PASSWORD is also accepted. */
    @Value("${ADMIN_PASSWORD:${app.seed.admin.password:}}")
    private String adminPassword;

    @Value("${app.seed.admin.email:admin@admin.com}")
    private String adminEmail;

    @Value("${app.seed.admin.username:Mr.Admin}")
    private String adminUsername;

    @Override
    public void run(String... args) {
        String email = StringUtils.hasText(adminEmail) ? adminEmail : "admin@admin.com";
        String username = StringUtils.hasText(adminUsername) ? adminUsername : "Mr.Admin";

        if (userRepository.count() == 0) {
            if (!StringUtils.hasText(adminPassword)) {
                log.warn("ADMIN_PASSWORD is not configured; skipping default admin account creation.");
                return;
            }
            User admin = User.builder()
                    .firstName("Admin")
                    .lastName("Man")
                    .username(username)
                    .email(email)
                    .passwordHash(passwordEncoder.encode(adminPassword))
                    .role(Role.ADMIN)
                    .build();
            userRepository.save(admin);
            return;
        }

        List<User> admins = userRepository.findAllByRole(Role.ADMIN);
        for (User admin : admins) {
            if (!admin.isEnabled()) {
                continue;
            }
            if (passwordEncoder.matches(LEGACY_DEFAULT_PASSWORD, admin.getPasswordHash())) {
                if (!StringUtils.hasText(adminPassword)) {
                    log.warn("Admin account {} still uses the legacy default password. "
                            + "Set ADMIN_PASSWORD to rotate it.", admin.getEmail());
                    continue;
                }
                admin.setPasswordHash(passwordEncoder.encode(adminPassword));
                userRepository.save(admin);
                log.info("Rotated legacy default password for admin account {}.", admin.getEmail());
            }
        }
    }
}
