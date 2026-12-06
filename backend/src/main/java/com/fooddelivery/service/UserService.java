package com.fooddelivery.service;

import com.fooddelivery.dto.response.UserResponse;

/**
 * Service contract for retrieving safe user profiles.
 */
public interface UserService {

    UserResponse getCurrentUser(String email);
}
