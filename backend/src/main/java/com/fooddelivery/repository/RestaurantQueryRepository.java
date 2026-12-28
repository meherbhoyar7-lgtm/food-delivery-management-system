package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Restaurant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Custom dynamic MongoDB Atlas search operations for {@link Restaurant}.
 */
public interface RestaurantQueryRepository {

    Page<Restaurant> searchActiveRestaurants(String keyword, Pageable pageable);

    Page<Restaurant> searchActiveRestaurants(String keyword, String cuisine, Boolean openNow, Pageable pageable);

    Page<Restaurant> searchActiveRestaurants(
            String keyword,
            String city,
            String state,
            String locality,
            String cuisine,
            Boolean openNow,
            Pageable pageable
    );

    Page<Restaurant> findRestaurantsForAdmin(
            String keyword,
            String city,
            Boolean active,
            Boolean acceptingOrders,
            Boolean suspended,
            Pageable pageable
    );
}
