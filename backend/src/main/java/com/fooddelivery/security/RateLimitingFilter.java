package com.fooddelivery.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fooddelivery.config.RateLimitProperties;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.security.InMemoryRateLimiter.RateLimitDecision;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Protects authentication, checkout, payment, webhook, and API endpoints from request bursts
 * using {@link InMemoryRateLimiter} backed by {@code CustomHashMap}.
 */
public class RateLimitingFilter extends OncePerRequestFilter {

    private final RateLimitProperties properties;
    private final InMemoryRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    public RateLimitingFilter(
            RateLimitProperties properties,
            InMemoryRateLimiter rateLimiter,
            ObjectMapper objectMapper
    ) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return true;
        }
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/")) {
            return true;
        }
        return "/api/health".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        TierLimit tier = resolveTier(path, request.getMethod());
        String clientKey = resolveClientAddress(request);
        String bucketKey = tier.name + ":" + clientKey;

        long windowMillis = Math.max(1L, properties.getWindowSeconds()) * 1000L;
        RateLimitDecision decision = rateLimiter.tryAcquire(bucketKey, tier.limit, windowMillis);

        response.setHeader("X-RateLimit-Limit", String.valueOf(decision.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));

        if (!decision.allowed()) {
            long retryAfter = decision.retryAfterSeconds();
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            ApiErrorResponse error = new ApiErrorResponse(
                    Instant.now(),
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                    "Too many requests. Please wait " + retryAfter + " seconds before retrying.",
                    path,
                    null
            );
            objectMapper.writeValue(response.getWriter(), error);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private TierLimit resolveTier(String path, String method) {
        if (path.startsWith("/api/auth/")) {
            return new TierLimit("auth", Math.max(1, properties.getAuthMaxRequests()));
        }
        if ("/api/payments/webhook".equals(path)) {
            return new TierLimit("webhook", Math.max(1, properties.getWebhookMaxRequests()));
        }
        if (HttpMethod.POST.matches(method)
                && ("/api/orders".equals(path)
                || "/api/payments/create-order".equals(path)
                || "/api/payments/verify".equals(path))) {
            return new TierLimit("checkout_pay", Math.max(1, properties.getCheckoutPaymentMaxRequests()));
        }
        return new TierLimit("api", Math.max(1, properties.getGeneralMaxRequests()));
    }

    private String resolveClientAddress(HttpServletRequest request) {
        if (properties.isTrustProxyHeaders()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                int commaIdx = forwarded.indexOf(',');
                return (commaIdx >= 0 ? forwarded.substring(0, commaIdx) : forwarded).trim();
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr.trim() : "unknown";
    }

    private record TierLimit(String name, int limit) {
    }
}
