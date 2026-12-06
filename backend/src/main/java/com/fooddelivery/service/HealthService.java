package com.fooddelivery.service;

import com.fooddelivery.dto.response.HealthResponse;

/**
 * Contract for checking application and backing MongoDB Atlas health.
 */
public interface HealthService {

    /**
     * Executes a live database ping and returns overall health status.
     *
     * @return current health snapshot
     */
    HealthResponse checkHealth();
}
