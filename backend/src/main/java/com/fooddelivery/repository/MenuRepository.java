package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Menu;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link Menu} documents.
 */
public interface MenuRepository extends MongoRepository<Menu, String> {

    List<Menu> findByRestaurantIdAndActiveTrueOrderByCreatedAtAsc(String restaurantId);

    List<Menu> findByRestaurantIdAndActiveTrue(String restaurantId);

    Optional<Menu> findByIdAndActiveTrue(String id);

    Optional<Menu> findBySeedKey(String seedKey);

    List<Menu> findBySeedKeyIsNotNull();

    long countBySeedKeyIsNull();
}
