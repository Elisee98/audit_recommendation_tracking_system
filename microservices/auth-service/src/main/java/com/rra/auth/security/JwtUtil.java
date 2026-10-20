package com.rra.auth.security;

import java.util.Base64;
import java.util.Date;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expirationMs;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expiration:86400}") long expiration) {
        this.key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.expirationMs = expiration * 1000;
    }

    /** Two-argument variant kept for callers without department context. */
    public String generateToken(String email, String role) {
        return generateToken(email, role, null);
    }

    /**
     * Mint a token carrying the role plus the department claim. Consumers
     * (report-service, evidence-service) use {@code department} to scope
     * department-restricted users; a null department means the claim is omitted
     * and consumers treat the user as not department-scoped (safe default: deny
     * cross-department data).
     */
    public String generateToken(String email, String role, String department) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        var builder = Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(expiry);
        if (department != null && !department.isBlank()) {
            builder.claim("department", department);
        }
        return builder.signWith(key).compact();
    }

    public String extractEmail(String token) {
        return getClaims(token).getSubject();
    }

    public boolean isValid(String token) {
        try {
            getClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
