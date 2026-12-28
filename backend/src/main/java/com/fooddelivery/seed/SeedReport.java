package com.fooddelivery.seed;

import java.util.List;

/**
 * Aggregated execution report for {@link DemoDataSeederService} without any sensitive credential data.
 */
public record SeedReport(
        int customersCreated,
        int customersSkipped,
        int ownersCreated,
        int ownersSkipped,
        int restaurantsCreated,
        int restaurantsSkipped,
        int restaurantsUpdated,
        int menusCreated,
        int menusSkipped,
        int menusUpdated,
        int foodItemsCreated,
        int foodItemsSkipped,
        int foodItemsUpdated,
        long preservedUsers,
        long preservedRestaurants,
        long preservedMenus,
        long preservedFoodItems,
        List<String> errors
) {
}