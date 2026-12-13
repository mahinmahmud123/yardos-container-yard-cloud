package com.isoftstone.auth.config;

import com.isoftstone.auth.domain.YardUser;
import com.isoftstone.auth.mapper.YardUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Creates demo operators only when the user table is empty. Passwords are
 * BCrypt hashes - never stored or logged in clear text.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperatorSeeder implements CommandLineRunner {

    private final YardUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userMapper.selectCount(null) > 0) {
            return;
        }
        seed("operator", "yard123", "Duty Operator", "OPERATOR", "Ningbo Beilun Yard");
        seed("supervisor", "yard123", "Yard Supervisor", "SUPERVISOR", "Shanghai Yangshan Yard");
        seed("admin", "admin123", "System Administrator", "ADMIN", "Regional Control Tower");
        log.info("Seeded demo operators: operator/yard123, supervisor/yard123, admin/admin123");
    }

    private void seed(String username, String rawPassword, String displayName, String role, String depot) {
        LocalDateTime now = LocalDateTime.now();
        YardUser user = new YardUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setDepot(depot);
        user.setStatus("ACTIVE");
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);
    }
}
