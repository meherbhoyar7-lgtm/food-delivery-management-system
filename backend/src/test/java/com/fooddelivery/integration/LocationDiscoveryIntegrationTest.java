package com.fooddelivery.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fooddelivery.dto.response.FoodItemResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantResponse;
import com.fooddelivery.service.FoodItemService;
import com.fooddelivery.service.RestaurantService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * End-to-end location isolation verification against live MongoDB Atlas documents across all 12 cities.
 * Runs automatically when {@code MONGODB_URI} is present in the environment.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==",
        "app.jwt.expiration=3600000"
})
@EnabledIfEnvironmentVariable(named = "MONGODB_URI", matches = ".+")
class LocationDiscoveryIntegrationTest {

    private static final List<String> ALL_12_CITIES = List.of(
            "Mumbai", "Bengaluru", "Hyderabad", "Vijayawada", "Guntur", "Chennai",
            "Delhi", "Pune", "Kolkata", "Visakhapatnam", "Kochi", "Jaipur"
    );

    @Autowired
    private RestaurantService restaurantService;

    @Autowired
    private FoodItemService foodItemService;

    @Test
    void everyCityReturnsStrictlyScopedRestaurantsAndFoodItemsAcrossAll12Cities() {
        for (String city : ALL_12_CITIES) {
            PagedResponse<RestaurantResponse> restaurants = restaurantService.searchRestaurants(
                    "", city, null, null, null, null, "rating", 0, 50
            );
            assertThat(restaurants.content())
                    .as("Expected active restaurants in %s", city)
                    .isNotEmpty();
            assertThat(restaurants.content())
                    .allSatisfy(r -> assertThat(r.city()).isEqualToIgnoringCase(city));

            PagedResponse<FoodItemResponse> foods = foodItemService.searchFoodItems(
                    "", city, null, null, 0, 50
            );
            assertThat(foods.content())
                    .as("Expected available dishes in %s", city)
                    .isNotEmpty();
            assertThat(foods.content())
                    .allSatisfy(f -> assertThat(f.city()).isEqualToIgnoringCase(city));
        }
    }

    @Test
    void combinedLocationFiltersNeverLeakRecordsFromOtherCities() {
        // Scenario D: Mumbai + Desserts
        PagedResponse<RestaurantResponse> mumbaiDessertRest = restaurantService.searchRestaurants(
                "desserts", "Mumbai", "Maharashtra", null, null, null, "rating", 0, 20
        );
        assertThat(mumbaiDessertRest.content()).isNotEmpty();
        assertThat(mumbaiDessertRest.content())
                .allSatisfy(r -> {
                    assertThat(r.city()).isEqualTo("Mumbai");
                    assertThat(r.state()).isEqualTo("Maharashtra");
                });

        PagedResponse<FoodItemResponse> mumbaiDessertFoods = foodItemService.searchFoodItems(
                "desserts", "Mumbai", "Maharashtra", null, 0, 20
        );
        assertThat(mumbaiDessertFoods.content()).isNotEmpty();
        assertThat(mumbaiDessertFoods.content())
                .allSatisfy(f -> {
                    assertThat(f.city()).isEqualTo("Mumbai");
                    assertThat(f.state()).isEqualTo("Maharashtra");
                });

        // Scenario E: Mumbai + Vegetarian + Under ₹200
        PagedResponse<FoodItemResponse> mumbaiBudgetVeg = foodItemService.filterFoodItems(
                null, null, true, null, BigDecimal.valueOf(200), "price_asc", "Mumbai", "Maharashtra", null, 0, 50
        );
        assertThat(mumbaiBudgetVeg.content()).isNotEmpty();
        assertThat(mumbaiBudgetVeg.content())
                .allSatisfy(f -> {
                    assertThat(f.city()).isEqualTo("Mumbai");
                    assertThat(f.vegetarian()).isTrue();
                    assertThat(f.price()).isLessThanOrEqualTo(BigDecimal.valueOf(200));
                });

        // Scenario H: Unavailable location/keyword yields strictly zero cross-city fallback results
        PagedResponse<RestaurantResponse> unavailableCity = restaurantService.searchRestaurants(
                "desserts", "Panaji", null, null, null, null, "rating", 0, 10
        );
        assertThat(unavailableCity.totalElements()).isZero();
        assertThat(unavailableCity.content()).isEmpty();

        PagedResponse<FoodItemResponse> unavailableFoods = foodItemService.searchFoodItems(
                "desserts", "Panaji", null, null, 0, 10
        );
        assertThat(unavailableFoods.totalElements()).isZero();
        assertThat(unavailableFoods.content()).isEmpty();
    }
}
