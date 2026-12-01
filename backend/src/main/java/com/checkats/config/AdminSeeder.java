package com.checkats.config;

import com.checkats.entity.User;
import com.checkats.entity.Role;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Creates the super admin on first start. An existing admin is never overwritten, so a changed password survives restarts.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.Admin admin = properties.admin();
        if (userRepository.existsByMobile(admin.mobile())) {
            return;
        }
        Role adminRole = roleRepository.findFirstBySystemTrue()
                .orElseThrow(() -> new IllegalStateException("The system ADMIN role is missing; check the Flyway migrations"));
        User user = new User();
        user.setFullName(admin.fullName());
        user.setMobile(admin.mobile());
        user.setPasswordHash(passwordEncoder.encode(admin.password()));
        user.setRole(adminRole);
        user.setActive(true);
        user.setJoiningDate(LocalDate.now());
        user.setMustChangePassword(false);
        user.setPasswordChangedAt(Instant.now().truncatedTo(ChronoUnit.MILLIS));
        userRepository.save(user);
        log.info("Created super admin with mobile {}", admin.mobile());
    }
}
