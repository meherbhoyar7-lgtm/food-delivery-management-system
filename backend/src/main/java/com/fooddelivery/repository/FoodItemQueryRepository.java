package com.fooddelivery.repository;

import com.fooddelivery.domain.model.FoodItem;
import java.math.BigDecimal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Custom dynamic MongoDB Atlas search and filtering operations for {@link FoodItem}.
 */
public interface FoodItemQueryRepository {

    Page<FoodItem> searchAvailableFoodItems(String keyword, Pageable pageable);

    Page<FoodItem> searchAvailableFoodItems(
            String keyword,
            String city,
            String state,
            String locality,
            Pageable pageable
    );

    Page<FoodItem> filterAvailableFoodItems(
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    Page<FoodItem> filterAvailableFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    Page<FoodItem> filterAvailableFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String city,
            String state,
            String locality,
            Pageable pageable
    );
}
