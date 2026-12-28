package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.List;

/**
 * Request payload for creating or updating a restaurant profile.
 * {@code ownerId} is intentionally omitted and always derived from the authenticated JWT principal.
 */
@Schema(description = "Restaurant creation or update payload")
public record RestaurantRequest(
        @Schema(description = "Restaurant display name", example = "Spice Garden Kitchen")
        @NotBlank(message = "Restaurant name is required")
        @Size(min = 2, max = 120, message = "Restaurant name must be between 2 and 120 characters")
        String restaurantName,

        @Schema(description = "Short restaurant description", example = "Authentic Hyderabadi and North Indian cuisine")
        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @Schema(description = "Supported cuisine types", example = "[\"Indian\", \"Biryani\", \"Tandoor\"]")
        @NotEmpty(message = "At least one cuisine type is required")
        List<@NotBlank(message = "Cuisine type must not be blank") String> cuisineTypes,

        @Schema(description = "Street address", example = "42 MG Road, Indiranagar, Bengaluru")
        @NotBlank(message = "Address is required")
        @Size(max = 300, message = "Address must not exceed 300 characters")
        String address,

        @Schema(description = "Contact phone number", example = "+91 9876543210")
        @NotBlank(message = "Contact number is required")
        @Pattern(regexp = "^\\+?[0-9\\s-]{7,20}$", message = "Contact number format is invalid")
        String contactNumber,

        @Schema(description = "Business email address", example = "contact@spicegarden.example.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @Schema(description = "Daily opening time (HH:mm)", type = "string", example = "09:00")
        @NotNull(message = "Opening time is required")
        LocalTime openingTime,

        @Schema(description = "Daily closing time (HH:mm)", type = "string", example = "23:00")
        @NotNull(message = "Closing time is required")
        LocalTime closingTime,

        @Schema(description = "Whether the restaurant is currently accepting orders", example = "true")
        Boolean acceptingOrders,

        @Schema(description = "Optional cover image URL", example = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4")
        @Size(max = 500, message = "Image URL must not exceed 500 characters")
        String imageUrl,

        @Schema(description = "Area or neighborhood locality", example = "Bandra West")
        @Size(max = 120, message = "Locality must not exceed 120 characters")
        String locality,

        @Schema(description = "Normalized delivery city", example = "Mumbai")
        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @Schema(description = "State or union territory", example = "Maharashtra")
        @Size(max = 100, message = "State must not exceed 100 characters")
        String state,

        @Schema(description = "Country", example = "India")
        @Size(max = 80, message = "Country must not exceed 80 characters")
        String country,

        @Schema(description = "Postal / PIN code", example = "400050")
        @Size(max = 20, message = "Postal code must not exceed 20 characters")
        String postalCode,

        @Schema(description = "Latitude coordinate", example = "19.0596")
        @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
        Double latitude,

        @Schema(description = "Longitude coordinate", example = "72.8295")
        @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
        Double longitude
) {
    public RestaurantRequest(
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            Boolean acceptingOrders
    ) {
        this(
                restaurantName, description, cuisineTypes, address, contactNumber, email,
                openingTime, closingTime, acceptingOrders, null,
                null, null, null, null, null, null, null
        );
    }

    public RestaurantRequest(
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            Boolean acceptingOrders,
            String imageUrl
    ) {
        this(
                restaurantName, description, cuisineTypes, address, contactNumber, email,
                openingTime, closingTime, acceptingOrders, imageUrl,
                null, null, null, null, null, null, null
        );
    }
}
