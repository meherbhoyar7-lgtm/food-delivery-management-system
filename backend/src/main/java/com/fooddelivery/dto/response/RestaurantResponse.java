package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.Restaurant;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

/**
 * Public-safe representation of a {@link Restaurant}.
 */
@Schema(description = "Restaurant profile response")
public record RestaurantResponse(
        @Schema(description = "Restaurant ID")
        String id,
        @Schema(description = "Owner user ID derived from JWT")
        String ownerId,
        @Schema(description = "Restaurant display name", example = "Spice Garden Kitchen")
        String restaurantName,
        @Schema(description = "Description")
        String description,
        @Schema(description = "Supported cuisines")
        List<String> cuisineTypes,
        @Schema(description = "Street address")
        String address,
        @Schema(description = "Locality or neighborhood", example = "Bandra West")
        String locality,
        @Schema(description = "Normalized city", example = "Mumbai")
        String city,
        @Schema(description = "State", example = "Maharashtra")
        String state,
        @Schema(description = "Country", example = "India")
        String country,
        @Schema(description = "Postal PIN code", example = "400050")
        String postalCode,
        @Schema(description = "Latitude")
        Double latitude,
        @Schema(description = "Longitude")
        Double longitude,
        @Schema(description = "Contact number")
        String contactNumber,
        @Schema(description = "Contact email")
        String email,
        @Schema(description = "Opening time (HH:mm)", type = "string", example = "09:00")
        LocalTime openingTime,
        @Schema(description = "Closing time (HH:mm)", type = "string", example = "23:00")
        LocalTime closingTime,
        @Schema(description = "Average customer rating", example = "4.6")
        double averageRating,
        @Schema(description = "Whether the restaurant profile is active", example = "true")
        boolean active,
        @Schema(description = "Whether the restaurant is accepting orders", example = "true")
        boolean acceptingOrders,
        @Schema(description = "Restaurant cover image URL")
        String imageUrl,
        @Schema(description = "Creation timestamp (UTC)")
        Instant createdAt,
        @Schema(description = "Last update timestamp (UTC)")
        Instant updatedAt
) {

    public RestaurantResponse(
            String id,
            String ownerId,
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            double averageRating,
            boolean active,
            boolean acceptingOrders,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, ownerId, restaurantName, description, cuisineTypes, address,
                null, null, null, null, null, null, null,
                contactNumber, email, openingTime, closingTime, averageRating, active, acceptingOrders, null, createdAt, updatedAt
        );
    }

    public RestaurantResponse(
            String id,
            String ownerId,
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            double averageRating,
            boolean active,
            boolean acceptingOrders,
            String imageUrl,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, ownerId, restaurantName, description, cuisineTypes, address,
                null, null, null, null, null, null, null,
                contactNumber, email, openingTime, closingTime, averageRating, active, acceptingOrders, imageUrl, createdAt, updatedAt
        );
    }

    public static RestaurantResponse from(Restaurant restaurant) {
        return new RestaurantResponse(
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
                restaurant.getLatitude(),
                restaurant.getLongitude(),
                restaurant.getContactNumber(),
                restaurant.getEmail(),
                restaurant.getOpeningTime(),
                restaurant.getClosingTime(),
                restaurant.getAverageRating(),
                restaurant.isActive(),
                restaurant.isAcceptingOrders(),
                restaurant.getImageUrl(),
                restaurant.getCreatedAt(),
                restaurant.getUpdatedAt()
        );
    }
}
