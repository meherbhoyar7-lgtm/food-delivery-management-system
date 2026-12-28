package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.Restaurant;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

/**
 * Administrative projection of a {@link Restaurant} including activation and suspension governance status.
 */
@Schema(description = "Admin restaurant profile and governance status response")
public record AdminRestaurantResponse(
        String id,
        String ownerId,
        String restaurantName,
        String description,
        List<String> cuisineTypes,
        String address,
        String locality,
        String city,
        String state,
        String country,
        String postalCode,
        String contactNumber,
        String email,
        LocalTime openingTime,
        LocalTime closingTime,
        double averageRating,
        boolean active,
        boolean acceptingOrders,
        boolean adminSuspended,
        String suspensionReason,
        Instant suspendedAt,
        String suspendedByAdminId,
        Instant createdAt,
        Instant updatedAt
) {

    public static AdminRestaurantResponse from(Restaurant restaurant) {
        return new AdminRestaurantResponse(
                restaurant.getId(),
                restaurant.getOwnerId(),
                restaurant.getRestaurantName(),
                restaurant.getDescription(),
                restaurant.getCuisineTypes(),
                restaurant.getAddress(),
                restaurant.getLocality(),
                restaurant.getCity(),
                restaurant.getState(),
                restaurant.getCountry(),
                restaurant.getPostalCode(),
                restaurant.getContactNumber(),
                restaurant.getEmail(),
                restaurant.getOpeningTime(),
                restaurant.getClosingTime(),
                restaurant.getAverageRating(),
                restaurant.isActive(),
                restaurant.isAcceptingOrders(),
                restaurant.isAdminSuspended(),
                restaurant.getSuspensionReason(),
                restaurant.getSuspendedAt(),
                restaurant.getSuspendedByAdminId(),
                restaurant.getCreatedAt(),
                restaurant.getUpdatedAt()
        );
    }
}
