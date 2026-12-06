package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.Role;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent user account stored in the {@code users} MongoDB collection.
 * Passwords stored on this entity must always be BCrypt-hashed.
 */
@Document(collection = "users")
@CompoundIndex(name = "idx_users_role_active", def = "{'role': 1, 'active': 1}")
public class User extends BaseDocument {

    private String fullName;

    @Indexed(unique = true)
    private String email;

    private String password;

    private String phoneNumber;

    private Role role;

    private boolean active;

    /**
     * Required by Spring Data MongoDB object instantiation.
     */
    protected User() {
    }

    private User(
            String fullName,
            String email,
            String passwordHash,
            String phoneNumber,
            Role role,
            boolean active
    ) {
        this.fullName = Objects.requireNonNull(fullName, "fullName must not be null").trim();
        this.email = normalizeEmail(email);
        this.password = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        this.phoneNumber = Objects.requireNonNull(phoneNumber, "phoneNumber must not be null").trim();
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.active = active;
    }

    /**
     * Factory for creating a new active customer account with an already BCrypt-hashed password.
     */
    public static User createCustomer(
            String fullName,
            String email,
            String encodedPassword,
            String phoneNumber
    ) {
        return new User(fullName, email, encodedPassword, phoneNumber, Role.CUSTOMER, true);
    }

    /**
     * Package/domain factory for constructing an active or inactive user with a specific role.
     */
    public static User createWithRole(
            String fullName,
            String email,
            String encodedPassword,
            String phoneNumber,
            Role role,
            boolean active
    ) {
        return new User(fullName, email, encodedPassword, phoneNumber, role, active);
    }

    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            throw new IllegalArgumentException("email must not be null");
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "User{id='" + id + "', email='" + email + "', role=" + role + ", active=" + active + "}";
    }
}
