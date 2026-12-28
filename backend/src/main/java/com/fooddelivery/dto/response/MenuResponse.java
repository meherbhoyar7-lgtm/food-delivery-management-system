package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.Menu;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Public-safe representation of a {@link Menu}.
 */
@Schema(description = "Menu section response")
public record MenuResponse(
        @Schema(description = "Menu ID")
        String id,
        @Schema(description = "Parent restaurant ID")
        String restaurantId,
        @Schema(description = "Menu section name", example = "Chef Specials")
        String menuName,
        @Schema(description = "Menu description")
        String description,
        @Schema(description = "Whether the menu is active", example = "true")
        boolean active,
        @Schema(description = "Creation timestamp (UTC)")
        Instant createdAt,
        @Schema(description = "Last update timestamp (UTC)")
        Instant updatedAt
) {

    public static MenuResponse from(Menu menu) {
        return new MenuResponse(
                menu.getId(),
                menu.getRestaurantId(),
                menu.getMenuName(),
                menu.getDescription(),
                menu.isActive(),
                menu.getCreatedAt(),
                menu.getUpdatedAt()
        );
    }
}
