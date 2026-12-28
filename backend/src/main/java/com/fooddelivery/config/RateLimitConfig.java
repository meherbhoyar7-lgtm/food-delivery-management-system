package com.fooddelivery.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fooddelivery.security.InMemoryRateLimiter;
import com.fooddelivery.security.RateLimitingFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Registers {@link RateLimitingFilter} for servlet runtime traffic while keeping
 * {@code @WebMvcTest} controller slices focused unless explicitly imported.
 */
@Configuration
public class RateLimitConfig {

    @Bean
    public InMemoryRateLimiter inMemoryRateLimiter(RateLimitProperties properties) {
        return new InMemoryRateLimiter(Math.max(100, properties.getMaxTrackedBuckets()));
    }

    @Bean
    public FilterRegistrationBean<RateLimitingFilter> rateLimitingFilterRegistration(
            RateLimitProperties properties,
            InMemoryRateLimiter inMemoryRateLimiter,
            ObjectMapper objectMapper
    ) {
        FilterRegistrationBean<RateLimitingFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new RateLimitingFilter(properties, inMemoryRateLimiter, objectMapper));
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        return registration;
    }
}
