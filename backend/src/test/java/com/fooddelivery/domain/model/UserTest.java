package com.fooddelivery.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fooddelivery.domain.enums.Role;
import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void createCustomerNormalizesEmailAssignsCustomerRoleAndProtectsToString() {
        String encodedSecret = "$2a$10$verySensitiveBcryptHashValue";
        User user = User.createCustomer("  Aarav Sharma  ", "  AARAV@Example.COM ", encodedSecret, " +91 9876543210 ");

        assertThat(user.getFullName()).isEqualTo("Aarav Sharma");
        assertThat(user.getEmail()).isEqualTo("aarav@example.com");
        assertThat(user.getPhoneNumber()).isEqualTo("+91 9876543210");
        assertThat(user.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(user.isActive()).isTrue();
        assertThat(user.toString()).doesNotContain(encodedSecret);

        user.deactivate();
        assertThat(user.isActive()).isFalse();
        user.activate();
        assertThat(user.isActive()).isTrue();
    }
}
