package com.fooddelivery.service;

import com.fooddelivery.dto.request.AdminReinstateRestaurantRequest;
import com.fooddelivery.dto.request.AdminSuspendRestaurantRequest;
import com.fooddelivery.dto.request.AdminUpdateRestaurantStatusRequest;
import com.fooddelivery.dto.response.AdminRestaurantResponse;
import com.fooddelivery.dto.response.PagedResponse;

/**
 * Service contract for administrative restaurant oversight, activation, and suspension governance.
 */
public interface AdminRestaurantService {

    PagedResponse<AdminRestaurantResponse> getRestaurants(
            String keyword,
            String city,
            Boolean active,
            Boolean acceptingOrders,
            Boolean suspended,
            int page,
            int size
    );

    AdminRestaurantResponse getRestaurantById(String restaurantId);

    AdminRestaurantResponse updateRestaurantStatus(
            String adminUserId,
            String restaurantId,
            AdminUpdateRestaurantStatusRequest request
    );

    AdminRestaurantResponse suspendRestaurant(
            String adminUserId,
            String restaurantId,
            AdminSuspendRestaurantRequest request
    );

    AdminRestaurantResponse reinstateRestaurant(
            String adminUserId,
            String restaurantId,
            AdminReinstateRestaurantRequest request
    );
}
