package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Validated checkout delivery address snapshot supplied by the customer.
 */
@Schema(description = "Validated delivery address payload for checkout")
public record DeliveryAddressRequest(
        @Schema(description = "Recipient full name", example = "Aarav Sharma")
        @NotBlank(message = "Recipient name is required")
        @Size(min = 2, max = 100, message = "Recipient name must be between 2 and 100 characters")
        String recipientName,

        @Schema(description = "Recipient contact phone number", example = "+91 9876543210")
        @NotBlank(message = "Contact phone is required")
        @Pattern(regexp = "^\\+?[0-9\\s-]{7,20}$", message = "Contact phone format is invalid")
        String contactPhone,

        @Schema(description = "Street address, building, flat or house number", example = "Flat 402, Sea Breeze Apartments, Pali Hill")
        @NotBlank(message = "Address line 1 is required")
        @Size(min = 4, max = 200, message = "Address line 1 must be between 4 and 200 characters")
        String addressLine1,

        @Schema(description = "Landmark or secondary address details", example = "Near Zig Zag Road")
        @Size(max = 150, message = "Address line 2 must not exceed 150 characters")
        String addressLine2,

        @Schema(description = "Neighborhood or locality", example = "Bandra West")
        @Size(max = 120, message = "Locality must not exceed 120 characters")
        String locality,

        @Schema(description = "Delivery city", example = "Mumbai")
        @NotBlank(message = "City is required")
        @Size(min = 2, max = 100, message = "City must be between 2 and 100 characters")
        String city,

        @Schema(description = "State or union territory", example = "Maharashtra")
        @NotBlank(message = "State is required")
        @Size(min = 2, max = 100, message = "State must be between 2 and 100 characters")
        String state,

        @Schema(description = "Postal / PIN code", example = "400050")
        @NotBlank(message = "Postal code is required")
        @Pattern(regexp = "^[0-9A-Za-z\\s-]{4,12}$", message = "Postal code format is invalid")
        String postalCode,

        @Schema(description = "Country (defaults to India if omitted)", example = "India")
        @Size(max = 80, message = "Country must not exceed 80 characters")
        String country
) {
}
