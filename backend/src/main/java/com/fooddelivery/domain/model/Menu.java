package com.fooddelivery.domain.model;

import java.util.Objects;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent menu section belonging to a {@link Restaurant}.
 */
@Document(collection = "menus")
@CompoundIndex(name = "idx_menus_restaurant_active", def = "{'restaurantId': 1, 'active': 1}")
public class Menu extends BaseDocument {

    @Indexed
    private String restaurantId;

    private String menuName;

    private String description;

    private boolean active;

    protected Menu() {
    }

    private Menu(String restaurantId, String menuName, String description, boolean active) {
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId must not be null");
        this.menuName = Objects.requireNonNull(menuName, "menuName must not be null").trim();
        this.description = description != null ? description.trim() : "";
        this.active = active;
    }

    public static Menu create(String restaurantId, String menuName, String description) {
        return new Menu(restaurantId, menuName, description, true);
    }

    public void updateDetails(String menuName, String description, Boolean active) {
        this.menuName = Objects.requireNonNull(menuName, "menuName must not be null").trim();
        this.description = description != null ? description.trim() : "";
        if (active != null) {
            this.active = active;
        }
    }

    public void deactivate() {
        this.active = false;
    }

    public boolean belongsTo(String candidateRestaurantId) {
        return restaurantId != null && restaurantId.equals(candidateRestaurantId);
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public String getMenuName() {
        return menuName;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }
}
