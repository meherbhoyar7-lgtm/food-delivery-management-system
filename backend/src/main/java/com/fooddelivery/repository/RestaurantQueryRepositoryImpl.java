package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.location.IndianLocationDirectory;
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
 * {@link MongoTemplate}-backed implementation of {@link RestaurantQueryRepository}
 * enforcing strict location boundaries prior to pagination.
 */
@Repository
public class RestaurantQueryRepositoryImpl implements RestaurantQueryRepository {

    private final MongoTemplate mongoTemplate;

    public RestaurantQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Restaurant> searchActiveRestaurants(String keyword, Pageable pageable) {
        return searchActiveRestaurants(keyword, null, null, null, null, null, pageable);
    }

    @Override
    public Page<Restaurant> searchActiveRestaurants(
            String keyword,
            String cuisine,
            Boolean openNow,
            Pageable pageable
    ) {
        return searchActiveRestaurants(keyword, null, null, null, cuisine, openNow, pageable);
    }

    @Override
    public Page<Restaurant> searchActiveRestaurants(
            String keyword,
            String city,
            String state,
            String locality,
            String cuisine,
            Boolean openNow,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("active").is(true));
        filters.add(Criteria.where("adminSuspended").ne(true));

        if (city != null && !city.isBlank()) {
            String normalizedCity = IndianLocationDirectory.normalizeCity(city);
            filters.add(Criteria.where("city").regex("^" + Pattern.quote(normalizedCity) + "$", "i"));
        }
        if (state != null && !state.isBlank()) {
            String normalizedState = IndianLocationDirectory.normalizeState(state, null);
            filters.add(Criteria.where("state").regex("^" + Pattern.quote(normalizedState) + "$", "i"));
        }
        if (locality != null && !locality.isBlank()) {
            filters.add(Criteria.where("locality").regex("^" + Pattern.quote(locality.trim()) + "$", "i"));
        }

        if (keyword != null && !keyword.isBlank()) {
            String quoted = Pattern.quote(keyword.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("restaurantName").regex(quoted, "i"),
                    Criteria.where("description").regex(quoted, "i"),
                    Criteria.where("cuisineTypes").regex(quoted, "i"),
                    Criteria.where("address").regex(quoted, "i"),
                    Criteria.where("locality").regex(quoted, "i")
            ));
        }
        if (cuisine != null && !cuisine.isBlank()) {
            String quotedCuisine = Pattern.quote(cuisine.trim());
            filters.add(Criteria.where("cuisineTypes").regex(quotedCuisine, "i"));
        }
        if (Boolean.TRUE.equals(openNow)) {
            filters.add(Criteria.where("acceptingOrders").is(true));
        }

        Criteria combined = new Criteria().andOperator(filters.toArray(new Criteria[0]));
        Query query = new Query(combined).with(pageable);
        List<Restaurant> results = mongoTemplate.find(query, Restaurant.class);
        return PageableExecutionUtils.getPage(
                results,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Restaurant.class)
        );
    }

    @Override
    public Page<Restaurant> findRestaurantsForAdmin(
            String keyword,
            String city,
            Boolean active,
            Boolean acceptingOrders,
            Boolean suspended,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String quoted = Pattern.quote(keyword.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("restaurantName").regex(quoted, "i"),
                    Criteria.where("email").regex(quoted, "i"),
                    Criteria.where("locality").regex(quoted, "i"),
                    Criteria.where("city").regex(quoted, "i")
            ));
        }
        if (city != null && !city.isBlank()) {
            String normalizedCity = IndianLocationDirectory.normalizeCity(city);
            filters.add(Criteria.where("city").regex("^" + Pattern.quote(normalizedCity) + "$", "i"));
        }
        if (active != null) {
            filters.add(Criteria.where("active").is(active));
        }
        if (acceptingOrders != null) {
            filters.add(Criteria.where("acceptingOrders").is(acceptingOrders));
        }
        if (Boolean.TRUE.equals(suspended)) {
            filters.add(Criteria.where("adminSuspended").is(true));
        } else if (Boolean.FALSE.equals(suspended)) {
            filters.add(Criteria.where("adminSuspended").ne(true));
        }

        Query query = filters.isEmpty()
                ? new Query().with(pageable)
                : new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);

        List<Restaurant> results = mongoTemplate.find(query, Restaurant.class);
        return PageableExecutionUtils.getPage(
                results,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Restaurant.class)
        );
    }
}
