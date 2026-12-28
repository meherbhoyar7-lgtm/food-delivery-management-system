package com.fooddelivery.repository;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.location.IndianLocationDirectory;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.types.Decimal128;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed implementation of {@link FoodItemQueryRepository}.
 * Resolves parent restaurant locations and active menus in MongoDB prior to pagination so
 * customers never receive dishes from restaurants outside their selected city.
 */
@Repository
public class FoodItemQueryRepositoryImpl implements FoodItemQueryRepository {

    private final MongoTemplate mongoTemplate;

    public FoodItemQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<FoodItem> searchAvailableFoodItems(String keyword, Pageable pageable) {
        return searchAvailableFoodItems(keyword, null, null, null, pageable);
    }

    @Override
    public Page<FoodItem> searchAvailableFoodItems(
            String keyword,
            String city,
            String state,
            String locality,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("available").is(true));

        if (!applyValidatedRestaurantAndMenuScope(filters, city, state, locality)) {
            return Page.empty(pageable);
        }

        if (keyword != null && !keyword.isBlank()) {
            String quoted = Pattern.quote(keyword.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("name").regex(quoted, "i"),
                    Criteria.where("description").regex(quoted, "i"),
                    Criteria.where("category").regex(quoted, "i")
            ));
        }

        return executePagedQuery(filters, pageable);
    }

    @Override
    public Page<FoodItem> filterAvailableFoodItems(
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {
        return filterAvailableFoodItems(null, category, vegetarian, minPrice, maxPrice, null, null, null, pageable);
    }

    @Override
    public Page<FoodItem> filterAvailableFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {
        return filterAvailableFoodItems(keyword, category, vegetarian, minPrice, maxPrice, null, null, null, pageable);
    }

    @Override
    public Page<FoodItem> filterAvailableFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String city,
            String state,
            String locality,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("available").is(true));

        if (!applyValidatedRestaurantAndMenuScope(filters, city, state, locality)) {
            return Page.empty(pageable);
        }

        if (keyword != null && !keyword.isBlank()) {
            String quoted = Pattern.quote(keyword.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("name").regex(quoted, "i"),
                    Criteria.where("description").regex(quoted, "i"),
                    Criteria.where("category").regex(quoted, "i")
            ));
        }
        if (category != null && !category.isBlank()) {
            String exactCategoryRegex = "^" + Pattern.quote(category.trim()) + "$";
            filters.add(Criteria.where("category").regex(exactCategoryRegex, "i"));
        }
        if (vegetarian != null) {
            filters.add(Criteria.where("vegetarian").is(vegetarian));
        }
        if (minPrice != null && maxPrice != null) {
            filters.add(Criteria.where("price")
                    .gte(new Decimal128(minPrice))
                    .lte(new Decimal128(maxPrice)));
        } else if (minPrice != null) {
            filters.add(Criteria.where("price").gte(new Decimal128(minPrice)));
        } else if (maxPrice != null) {
            filters.add(Criteria.where("price").lte(new Decimal128(maxPrice)));
        }

        return executePagedQuery(filters, pageable);
    }

    /**
     * When location criteria are supplied (or active restaurant/menu scoping applies), verifies in MongoDB
     * that matching active restaurants and active menus exist before querying food_items.
     *
     * @return {@code false} if zero restaurants or zero active menus satisfy the location constraint
     */
    private boolean applyValidatedRestaurantAndMenuScope(
            List<Criteria> foodItemFilters,
            String city,
            String state,
            String locality
    ) {
        boolean hasLocation = isNotBlank(city) || isNotBlank(state) || isNotBlank(locality);

        List<Criteria> restaurantFilters = new ArrayList<>();
        restaurantFilters.add(Criteria.where("active").is(true));
        restaurantFilters.add(Criteria.where("adminSuspended").ne(true));
        if (isNotBlank(city)) {
            String normalizedCity = IndianLocationDirectory.normalizeCity(city);
            restaurantFilters.add(Criteria.where("city").regex("^" + Pattern.quote(normalizedCity) + "$", "i"));
        }
        if (isNotBlank(state)) {
            String normalizedState = IndianLocationDirectory.normalizeState(state, null);
            restaurantFilters.add(Criteria.where("state").regex("^" + Pattern.quote(normalizedState) + "$", "i"));
        }
        if (isNotBlank(locality)) {
            restaurantFilters.add(Criteria.where("locality").regex("^" + Pattern.quote(locality.trim()) + "$", "i"));
        }

        if (!hasLocation) {
            Query suspendedQuery = new Query(Criteria.where("adminSuspended").is(true));
            suspendedQuery.fields().include("_id");
            List<String> suspendedIds = mongoTemplate.find(suspendedQuery, Restaurant.class)
                    .stream()
                    .map(Restaurant::getId)
                    .toList();
            if (!suspendedIds.isEmpty()) {
                foodItemFilters.add(Criteria.where("restaurantId").nin(suspendedIds));
            }
            return true;
        }

        Query restaurantQuery = new Query(new Criteria().andOperator(restaurantFilters.toArray(new Criteria[0])));
        restaurantQuery.fields().include("_id");
        List<String> matchingRestaurantIds = mongoTemplate.find(restaurantQuery, Restaurant.class)
                .stream()
                .map(Restaurant::getId)
                .toList();

        if (matchingRestaurantIds.isEmpty()) {
            return false;
        }

        Query menuQuery = new Query(new Criteria().andOperator(
                Criteria.where("active").is(true),
                Criteria.where("restaurantId").in(matchingRestaurantIds)
        ));
        menuQuery.fields().include("_id");
        List<String> activeMenuIds = mongoTemplate.find(menuQuery, Menu.class)
                .stream()
                .map(Menu::getId)
                .toList();

        if (activeMenuIds.isEmpty()) {
            return false;
        }

        foodItemFilters.add(Criteria.where("restaurantId").in(matchingRestaurantIds));
        foodItemFilters.add(Criteria.where("menuId").in(activeMenuIds));
        return true;
    }

    private Page<FoodItem> executePagedQuery(List<Criteria> filters, Pageable pageable) {
        Criteria combined = new Criteria().andOperator(filters.toArray(new Criteria[0]));
        Query query = new Query(combined).with(pageable);
        List<FoodItem> results = mongoTemplate.find(query, FoodItem.class);
        return PageableExecutionUtils.getPage(
                results,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), FoodItem.class)
        );
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
