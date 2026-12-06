package com.fooddelivery.security;

import org.springframework.security.core.userdetails.UserDetails;

/**
 * Contract for generating, parsing, and validating signed JWT tokens.
 */
public interface JwtService {

    String generateToken(UserPrincipal principal);

    String extractUsername(String token);

    String extractRole(String token);

    boolean isTokenValid(String token, UserDetails userDetails);

    long getExpirationMs();
}
