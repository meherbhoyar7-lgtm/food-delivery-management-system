package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed administrative search and filtering for {@link User} accounts.
 */
@Repository
public class UserQueryRepositoryImpl implements UserQueryRepository {

    private final MongoTemplate mongoTemplate;

    public UserQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<User> findUsersForAdmin(String keyword, Role role, Boolean active, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            String quoted = Pattern.quote(keyword.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("fullName").regex(quoted, "i"),
                    Criteria.where("email").regex(quoted, "i")
            ));
        }
        if (role != null) {
            filters.add(Criteria.where("role").is(role));
        }
        if (active != null) {
            filters.add(Criteria.where("active").is(active));
        }

        Query query = filters.isEmpty()
                ? new Query().with(pageable)
                : new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);

        List<User> users = mongoTemplate.find(query, User.class);
        return PageableExecutionUtils.getPage(
                users,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), User.class)
        );
    }
}
