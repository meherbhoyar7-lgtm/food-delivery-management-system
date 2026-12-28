package com.fooddelivery.service;

import com.fooddelivery.dto.request.FoodItemAvailabilityRequest;
import com.fooddelivery.dto.request.FoodItemRequest;
import com.fooddelivery.dto.response.FoodItemResponse;
import com.fooddelivery.dto.response.PagedResponse;
import java.math.BigDecimal;

/**
 * Service contract for food item management, search, and location-aware multi-criteria filtering.
 */
public interface FoodItemService {

    FoodItemResponse createFoodItem(String ownerId, String menuId, FoodItemRequest request);

    PagedResponse<FoodItemResponse> getFoodItemsByRestaurant(String restaurantId, int page, int size);

    FoodItemResponse getFoodItemById(String foodItemId);

    FoodItemResponse updateFoodItem(String ownerId, String foodItemId, FoodItemRequest request);

    FoodItemResponse updateAvailability(String ownerId, String foodItemId, FoodItemAvailabilityRequest request);

    void deleteFoodItem(String ownerId, String foodItemId);

    PagedResponse<FoodItemResponse> searchFoodItems(String keyword, int page, int size);

    PagedResponse<FoodItemResponse> searchFoodItems(
            String keyword,
            String city,
            String state,
            String locality,
            int page,
            int size
    );

    PagedResponse<FoodItemResponse> filterFoodItems(
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size
    );

    PagedResponse<FoodItemResponse> filterFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            int page,
            int size
    );

    PagedResponse<FoodItemResponse> filterFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            String city,
            String state,
            String locality,
            int page,
            int size
    );
}
