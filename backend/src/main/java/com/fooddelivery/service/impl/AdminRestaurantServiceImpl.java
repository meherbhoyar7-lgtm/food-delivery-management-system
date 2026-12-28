package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.request.AdminReinstateRestaurantRequest;
import com.fooddelivery.dto.request.AdminSuspendRestaurantRequest;
import com.fooddelivery.dto.request.AdminUpdateRestaurantStatusRequest;
import com.fooddelivery.dto.response.AdminRestaurantResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.AdminRestaurantService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements administrative restaurant search, activation/deactivation, suspension,
 * reinstatement, and mandatory audit trail logging.
 */
@Service
public class AdminRestaurantServiceImpl implements AdminRestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final ObjectProvider<AdminAuditService> auditServiceProvider;

    public AdminRestaurantServiceImpl(RestaurantRepository restaurantRepository) {
        this(restaurantRepository, null);
    }

    @Autowired
    public AdminRestaurantServiceImpl(
            RestaurantRepository restaurantRepository,
            ObjectProvider<AdminAuditService> auditServiceProvider
    ) {
        this.restaurantRepository = restaurantRepository;
        this.auditServiceProvider = auditServiceProvider;
    }

    @Override
    public PagedResponse<AdminRestaurantResponse> getRestaurants(
            String keyword,
            String city,
            Boolean active,
            Boolean acceptingOrders,
            Boolean suspended,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Restaurant> result = restaurantRepository.findRestaurantsForAdmin(
                keyword, city, active, acceptingOrders, suspended, pageable
        );
        return PagedResponse.from(result.map(AdminRestaurantResponse::from));
    }

    @Override
    public AdminRestaurantResponse getRestaurantById(String restaurantId) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        return AdminRestaurantResponse.from(restaurant);
    }

    @Override
    public AdminRestaurantResponse updateRestaurantStatus(
            String adminUserId,
            String restaurantId,
            AdminUpdateRestaurantStatusRequest request
    ) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        boolean previousActive = restaurant.isActive();
        boolean desiredActive = Boolean.TRUE.equals(request.active());

        if (desiredActive) {
            boolean acceptOrders = Boolean.TRUE.equals(request.acceptingOrders()) && !restaurant.isAdminSuspended();
            restaurant.activateByAdmin(acceptOrders);
        } else {
            restaurant.deactivate();
        }

        Restaurant saved = restaurantRepository.save(restaurant);
        String summary = (request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : (desiredActive ? "Restaurant activated by administrator" : "Restaurant deactivated by administrator");

        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("restaurantName", saved.getRestaurantName());
        metadata.put("previousActive", String.valueOf(previousActive));
        metadata.put("newActive", String.valueOf(saved.isActive()));
        metadata.put("acceptingOrders", String.valueOf(saved.isAcceptingOrders()));
        metadata.put("adminSuspended", String.valueOf(saved.isAdminSuspended()));
        recordAudit(adminUserId, AdminAuditActionType.RESTAURANT_STATUS_UPDATED, saved.getId(), true, summary, metadata);

        return AdminRestaurantResponse.from(saved);
    }

    @Override
    public AdminRestaurantResponse suspendRestaurant(
            String adminUserId,
            String restaurantId,
            AdminSuspendRestaurantRequest request
    ) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        if (restaurant.isAdminSuspended()) {
            throw new ResourceConflictException("Restaurant is already suspended by platform administration.");
        }

        String trimmedReason = request.reason().trim();
        restaurant.suspendByAdmin(adminUserId, trimmedReason, Instant.now());
        Restaurant saved = restaurantRepository.save(restaurant);

        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("restaurantName", saved.getRestaurantName());
        metadata.put("adminSuspended", "true");
        metadata.put("reason", trimmedReason);
        recordAudit(adminUserId, AdminAuditActionType.RESTAURANT_SUSPENDED, saved.getId(), true, trimmedReason, metadata);

        return AdminRestaurantResponse.from(saved);
    }

    @Override
    public AdminRestaurantResponse reinstateRestaurant(
            String adminUserId,
            String restaurantId,
            AdminReinstateRestaurantRequest request
    ) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        if (!restaurant.isAdminSuspended()) {
            throw new ResourceConflictException("Restaurant is not currently suspended.");
        }

        boolean acceptingOrders = request != null && Boolean.TRUE.equals(request.acceptingOrders());
        String summary = (request != null && request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Restaurant reinstated by administrator";

        restaurant.reinstateByAdmin(acceptingOrders);
        Restaurant saved = restaurantRepository.save(restaurant);

        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("restaurantName", saved.getRestaurantName());
        metadata.put("adminSuspended", "false");
        metadata.put("acceptingOrders", String.valueOf(saved.isAcceptingOrders()));
        recordAudit(adminUserId, AdminAuditActionType.RESTAURANT_REINSTATED, saved.getId(), true, summary, metadata);

        return AdminRestaurantResponse.from(saved);
    }

    private Restaurant requireRestaurant(String restaurantId) {
        ObjectIdValidator.validate(restaurantId, "restaurant");
        return restaurantRepository.findById(restaurantId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
    }

    private void recordAudit(
            String adminUserId,
            AdminAuditActionType actionType,
            String restaurantId,
            boolean success,
            String summary,
            Map<String, String> metadata
    ) {
        if (auditServiceProvider != null) {
            auditServiceProvider.ifAvailable(svc -> svc.recordAction(
                    adminUserId,
                    actionType,
                    "RESTAURANT",
                    restaurantId,
                    success,
                    summary,
                    metadata
            ));
        }
    }
}
