package com.isoftstone.gateway.config;

import com.isoftstone.common.security.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

    @Bean
    public JwtUtils jwtUtils(@Value("${yard.auth.secret}") String secret,
                             @Value("${yard.auth.expiration-hours:8}") long expirationHours) {
        return new JwtUtils(secret, expirationHours * 60L * 60L * 1000L);
    }
}
