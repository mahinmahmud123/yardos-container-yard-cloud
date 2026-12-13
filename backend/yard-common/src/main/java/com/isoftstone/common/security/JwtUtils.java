package com.isoftstone.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * Stateless HS256 JWT utility shared by the auth service and the gateway.
 * The gateway only parses the token; issuing is owned by yard-auth-service.
 */
public class JwtUtils {

    private final SecretKey signingKey;
    private final long expirationMillis;

    public JwtUtils(String secret, long expirationMillis) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMillis = expirationMillis;
    }

    public String generate(AuthUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(user.getUsername())
                .claim("name", user.getDisplayName())
                .claim("role", user.getRole())
                .claim("depot", user.getDepot())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusMillis(expirationMillis)))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public AuthUser parse(String token) throws JwtException {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
        return AuthUser.builder()
                .username(claims.getSubject())
                .displayName(claims.get("name", String.class))
                .role(claims.get("role", String.class))
                .depot(claims.get("depot", String.class))
                .build();
    }

    public long getExpirationMillis() {
        return expirationMillis;
    }
}
