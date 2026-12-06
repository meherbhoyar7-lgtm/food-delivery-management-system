package com.fooddelivery.service;

import com.fooddelivery.dto.request.LoginRequest;
import com.fooddelivery.dto.request.RegistrationRequest;
import com.fooddelivery.dto.response.AuthResponse;

/**
 * Service contract for public customer registration and credential login.
 */
public interface AuthService {

    AuthResponse register(RegistrationRequest request);

    AuthResponse login(LoginRequest request);
}
