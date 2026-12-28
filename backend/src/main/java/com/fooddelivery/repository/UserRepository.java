package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link User} documents.
 */
public interface UserRepository extends MongoRepository<User, String>, UserQueryRepository {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findBySeedKey(String seedKey);

    List<User> findByEmailIn(Collection<String> emails);

    List<User> findBySeedKeyIsNotNull();

    long countBySeedKeyIsNull();

    long countByRole(Role role);

    long countByActiveTrue();

    long countByRoleAndActiveTrue(Role role);

    List<User> findByRoleAndActiveTrue(Role role);
}
