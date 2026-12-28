package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Restaurant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link Restaurant} documents.
 */
public interface RestaurantRepository extends MongoRepository<Restaurant, String>, RestaurantQueryRepository {

    Page<Restaurant> findByOwnerIdAndActiveTrue(String ownerId, Pageable pageable);

    Optional<Restaurant> findByIdAndActiveTrue(String id);

    Optional<Restaurant> findBySeedKey(String seedKey);

    List<Restaurant> findBySeedKeyIsNotNull();

    long countBySeedKeyIsNull();
}
