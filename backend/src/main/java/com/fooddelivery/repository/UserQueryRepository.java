package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Dynamic filtered administrative query contract for {@link User} accounts.
 */
public interface UserQueryRepository {

    Page<User> findUsersForAdmin(String keyword, Role role, Boolean active, Pageable pageable);
}
