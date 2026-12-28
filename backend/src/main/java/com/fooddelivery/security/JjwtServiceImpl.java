package com.fooddelivery.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

/**
 * JJWT-based HMAC-SHA256 implementation of {@link JwtService}.
 * Signing key material and expiration are injected exclusively via environment variables.
 */
@Service
public class JjwtServiceImpl implements JwtService {

    private static final int MIN_HMAC_BYTES = 32;
    private static final int MAX_JWT_TOKEN_LENGTH = 4096;

    private final SecretKey signingKey;
    private final long expirationMs;

    public JjwtServiceImpl(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration:86400000}") long expirationMs
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET environment variable must be configured.");
        }
        if (expirationMs <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION must be a positive duration in milliseconds.");
        }
        this.signingKey = deriveSigningKey(secret.trim());
        this.expirationMs = expirationMs;
    }

    private static SecretKey deriveSigningKey(String trimmedSecret) {
        byte[] keyBytes;
        try {
            byte[] decoded = Decoders.BASE64.decode(trimmedSecret);
            keyBytes = decoded.length >= MIN_HMAC_BYTES
                    ? decoded
                    : trimmedSecret.getBytes(StandardCharsets.UTF_8);
        } catch (DecodingException | IllegalArgumentException ex) {
            keyBytes = trimmedSecret.getBytes(StandardCharsets.UTF_8);
        }

        if (keyBytes.length < MIN_HMAC_BYTES) {
            throw new IllegalStateException("JWT_SECRET must provide at least 256 bits (32 bytes) of key material.");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    @Override
    public String generateToken(UserPrincipal principal) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(expirationMs);

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(principal.getUsername())
                .claim("uid", principal.getId())
                .claim("role", principal.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();
    }

    @Override
    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    @Override
    public String extractRole(String token) {
        return extractAllClaims(token).get("role", String.class);
    }

    @Override
    public boolean isTokenValid(String token, UserDetails userDetails) {
        if (token == null || token.isBlank() || token.length() > MAX_JWT_TOKEN_LENGTH
                || userDetails == null || !userDetails.isEnabled()) {
            return false;
        }
        try {
            Claims claims = extractAllClaims(token);
            String subject = claims.getSubject();
            Date expiration = claims.getExpiration();
            if (subject == null || !subject.equalsIgnoreCase(userDetails.getUsername())
                    || expiration == null || !expiration.after(new Date())) {
                return false;
            }
            if (userDetails instanceof UserPrincipal principal) {
                String tokenUid = claims.get("uid", String.class);
                if (tokenUid != null && principal.getId() != null && !tokenUid.equals(principal.getId())) {
                    return false;
                }
                String tokenRole = claims.get("role", String.class);
                if (tokenRole != null && (principal.getRole() == null || !tokenRole.equals(principal.getRole().name()))) {
                    return false;
                }
            }
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public long getExpirationMs() {
        return expirationMs;
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
