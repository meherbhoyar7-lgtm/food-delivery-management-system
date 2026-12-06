package com.fooddelivery.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import io.jsonwebtoken.JwtException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JjwtServiceImplTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("junit-test-only-signing-secret-key-256-bits!".getBytes(StandardCharsets.UTF_8));

    private JjwtServiceImpl jwtService;
    private UserPrincipal activeCustomerPrincipal;

    @BeforeEach
    void setUp() {
        jwtService = new JjwtServiceImpl(TEST_SECRET, 3600000L);
        User user = User.createCustomer("Aarav Sharma", "aarav@example.com", "hashedPassword", "+91 9876543210");
        ReflectionTestUtils.setField(user, "id", "user-123");
        activeCustomerPrincipal = new UserPrincipal(user);
    }

    @Test
    void generateAndValidateTokenSucceedsForMatchingActiveUser() {
        String token = jwtService.generateToken(activeCustomerPrincipal);

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractUsername(token)).isEqualTo("aarav@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("CUSTOMER");
        assertThat(jwtService.isTokenValid(token, activeCustomerPrincipal)).isTrue();
    }

    @Test
    void isTokenValidReturnsFalseForDifferentUser() {
        String token = jwtService.generateToken(activeCustomerPrincipal);
        User otherUser = User.createCustomer("Other User", "other@example.com", "hashed", "+91 9000000000");
        UserPrincipal otherPrincipal = new UserPrincipal(otherUser);

        assertThat(jwtService.isTokenValid(token, otherPrincipal)).isFalse();
    }

    @Test
    void isTokenValidReturnsFalseForDisabledUser() {
        String token = jwtService.generateToken(activeCustomerPrincipal);
        User disabledUser = User.createWithRole(
                "Aarav Sharma",
                "aarav@example.com",
                "hashed",
                "+91 9876543210",
                Role.CUSTOMER,
                false
        );

        assertThat(jwtService.isTokenValid(token, new UserPrincipal(disabledUser))).isFalse();
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateToken(activeCustomerPrincipal);
        String tampered = token.substring(0, token.length() - 4) + "XXXX";

        assertThat(jwtService.isTokenValid(tampered, activeCustomerPrincipal)).isFalse();
        assertThatThrownBy(() -> jwtService.extractUsername(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JjwtServiceImpl shortLivedService = new JjwtServiceImpl(TEST_SECRET, 1L);
        String token = shortLivedService.generateToken(activeCustomerPrincipal);

        // Wait briefly for 1ms token to expire deterministically
        try {
            Thread.sleep(15L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        assertThat(shortLivedService.isTokenValid(token, activeCustomerPrincipal)).isFalse();
    }

    @Test
    void shortSecretIsRejectedAtInitializationWithoutExposingSecret() {
        assertThatThrownBy(() -> new JjwtServiceImpl("short-secret", 3600000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256 bits")
                .hasMessageNotContaining("short-secret");
    }
}
