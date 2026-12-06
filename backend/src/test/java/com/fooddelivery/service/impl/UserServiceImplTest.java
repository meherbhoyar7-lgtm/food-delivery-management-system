package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class UserServiceImplTest {

    private UserRepository userRepository;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userService = new UserServiceImpl(userRepository);
    }

    @Test
    void getCurrentUserReturnsSafeProfileWithoutPassword() {
        User user = User.createCustomer("Aarav Sharma", "aarav@example.com", "$2a$10$secretHash", "+91 9876543210");
        ReflectionTestUtils.setField(user, "id", "u-101");
        when(userRepository.findByEmail("aarav@example.com")).thenReturn(Optional.of(user));

        UserResponse response = userService.getCurrentUser("  AARAV@example.com ");

        assertThat(response.id()).isEqualTo("u-101");
        assertThat(response.fullName()).isEqualTo("Aarav Sharma");
        assertThat(response.email()).isEqualTo("aarav@example.com");
        assertThat(response.role()).isEqualTo(Role.CUSTOMER);
        assertThat(response.active()).isTrue();
    }

    @Test
    void getCurrentUserThrowsWhenNotFound() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getCurrentUser("missing@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
