package com.fooddelivery.service;

import com.fooddelivery.dto.request.RestaurantRequest;
import com.fooddelivery.dto.request.RestaurantStatusRequest;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantResponse;

/**
 * Service contract for restaurant lifecycle management and location-aware discovery search.
 */
public interface RestaurantService {

    RestaurantResponse createRestaurant(String ownerId, RestaurantRequest request);

    PagedResponse<RestaurantResponse> getMyRestaurants(String ownerId, int page, int size);

    RestaurantResponse getActiveRestaurantById(String restaurantId);

    RestaurantResponse updateRestaurant(String ownerId, String restaurantId, RestaurantRequest request);

    RestaurantResponse updateAcceptingOrders(String ownerId, String restaurantId, RestaurantStatusRequest request);

    void deleteRestaurant(String ownerId, String restaurantId);

    PagedResponse<RestaurantResponse> searchRestaurants(String keyword, int page, int size);

    PagedResponse<RestaurantResponse> searchRestaurants(
            String keyword,
            String cuisine,
            Boolean openNow,
            String sort,
            int page,
            int size
    );

    PagedResponse<RestaurantResponse> searchRestaurants(
            String keyword,
            String city,
            String state,
            String locality,
            String cuisine,
            Boolean openNow,
            String sort,
            int page,
            int size
    );
}
