package com.fooddelivery.repository;

import com.fooddelivery.domain.model.FoodItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link FoodItem} documents.
 */
public interface FoodItemRepository extends MongoRepository<FoodItem, String>, FoodItemQueryRepository {

    Page<FoodItem> findByRestaurantIdAndMenuIdIn(
            String restaurantId,
            Collection<String> activeMenuIds,
            Pageable pageable
    );

    List<FoodItem> findByRestaurantId(String restaurantId);

    List<FoodItem> findByMenuId(String menuId);

    Optional<FoodItem> findBySeedKey(String seedKey);

    List<FoodItem> findBySeedKeyIsNotNull();

    long countBySeedKeyIsNull();
}
