package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Cart;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas repository for {@link Cart} documents.
 */
public interface CartRepository extends MongoRepository<Cart, String> {

    Optional<Cart> findByCustomerId(String customerId);
}
