package com.fooddelivery.service;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.request.AdminUpdateUserStatusRequest;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UserResponse;

/**
 * Service contract for administrative user search, inspection, and safe activation/deactivation.
 */
public interface AdminUserService {

    PagedResponse<UserResponse> getUsers(String keyword, Role role, Boolean active, int page, int size);

    UserResponse getUserById(String userId);

    UserResponse updateUserActiveStatus(String adminUserId, String userId, AdminUpdateUserStatusRequest request);
}
