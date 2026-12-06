package com.fooddelivery.service.impl;

import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.LoginRequest;
import com.fooddelivery.dto.request.RegistrationRequest;
import com.fooddelivery.dto.response.AuthResponse;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.exception.DuplicateEmailException;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.security.JwtService;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.AuthService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Handles customer registration (forcing {@code CUSTOMER} role) and Spring Security JWT login.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Override
    public AuthResponse register(RegistrationRequest request) {
        String normalizedEmail = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists.");
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        User newUser = User.createCustomer(
                request.fullName(),
                normalizedEmail,
                encodedPassword,
                request.phoneNumber()
        );

        User savedUser;
        try {
            savedUser = userRepository.save(newUser);
        } catch (DuplicateKeyException ex) {
            throw new DuplicateEmailException("An account with this email already exists.");
        }

        UserPrincipal principal = new UserPrincipal(savedUser);
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, TOKEN_TYPE, jwtService.getExpirationMs(), UserResponse.from(savedUser));
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = User.normalizeEmail(request.email());
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        if (!principal.isEnabled()) {
            throw new DisabledException("Account is inactive.");
        }

        String token = jwtService.generateToken(principal);
        return new AuthResponse(
                token,
                TOKEN_TYPE,
                jwtService.getExpirationMs(),
                UserResponse.from(principal.getUser())
        );
    }
}
