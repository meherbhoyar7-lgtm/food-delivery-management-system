package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.LoginRequest;
import com.fooddelivery.dto.request.RegistrationRequest;
import com.fooddelivery.dto.response.AuthResponse;
import com.fooddelivery.exception.DuplicateEmailException;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.security.JwtService;
import com.fooddelivery.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceImplTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private AuthenticationManager authenticationManager;
    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        authenticationManager = mock(AuthenticationManager.class);
        jwtService = mock(JwtService.class);
        authService = new AuthServiceImpl(userRepository, passwordEncoder, authenticationManager, jwtService);
    }

    @Test
    void registerHashesPasswordAssignsCustomerRoleAndReturnsJwt() {
        RegistrationRequest request = new RegistrationRequest(
                "Aarav Sharma",
                "  Aarav@Example.COM ",
                "StrongPass#2026",
                "+91 9876543210"
        );
        when(userRepository.existsByEmail("aarav@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", "u-101");
            return saved;
        });
        when(jwtService.generateToken(any(UserPrincipal.class))).thenReturn("signed.jwt.token");
        when(jwtService.getExpirationMs()).thenReturn(86400000L);

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User persistedUser = userCaptor.getValue();

        assertThat(persistedUser.getEmail()).isEqualTo("aarav@example.com");
        assertThat(persistedUser.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(persistedUser.isActive()).isTrue();
        assertThat(persistedUser.getPassword()).isNotEqualTo("StrongPass#2026");
        assertThat(passwordEncoder.matches("StrongPass#2026", persistedUser.getPassword())).isTrue();

        assertThat(response.token()).isEqualTo("signed.jwt.token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInMs()).isEqualTo(86400000L);
        assertThat(response.user().id()).isEqualTo("u-101");
        assertThat(response.user().role()).isEqualTo(Role.CUSTOMER);
        assertThat(response.user().email()).isEqualTo("aarav@example.com");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegistrationRequest request = new RegistrationRequest(
                "Aarav Sharma",
                "aarav@example.com",
                "StrongPass#2026",
                "+91 9876543210"
        );
        when(userRepository.existsByEmail("aarav@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerMapsMongoDuplicateKeyExceptionToDuplicateEmailException() {
        RegistrationRequest request = new RegistrationRequest(
                "Aarav Sharma",
                "aarav@example.com",
                "StrongPass#2026",
                "+91 9876543210"
        );
        when(userRepository.existsByEmail("aarav@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenThrow(new DuplicateKeyException("dup key"));

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void loginAuthenticatesAndReturnsSignedJwt() {
        User user = User.createCustomer(
                "Aarav Sharma",
                "aarav@example.com",
                passwordEncoder.encode("StrongPass#2026"),
                "+91 9876543210"
        );
        ReflectionTestUtils.setField(user, "id", "u-101");
        UserPrincipal principal = new UserPrincipal(user);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(jwtService.generateToken(principal)).thenReturn("login.jwt.token");
        when(jwtService.getExpirationMs()).thenReturn(86400000L);

        AuthResponse response = authService.login(new LoginRequest("AARAV@example.com", "StrongPass#2026"));

        assertThat(response.token()).isEqualTo("login.jwt.token");
        assertThat(response.user().email()).isEqualTo("aarav@example.com");
        assertThat(response.user().role()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void loginRejectsInvalidCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("aarav@example.com", "wrong-pass")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void loginRejectsInactiveAccount() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new DisabledException("Account is disabled"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("aarav@example.com", "StrongPass#2026")))
                .isInstanceOf(DisabledException.class);
    }
}
