package com.fooddelivery.service.impl;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.request.RestaurantRequest;
import com.fooddelivery.dto.request.RestaurantStatusRequest;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.location.IndianLocationDirectory;
import com.fooddelivery.location.IndianLocationDirectory.ResolvedLocation;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.service.RestaurantService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements restaurant CRUD with structured location persistence, strict JWT owner verification,
 * and paginated location-aware discovery search.
 */
@Service
public class RestaurantServiceImpl implements RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final MenuRepository menuRepository;
    private final FoodItemRepository foodItemRepository;

    public RestaurantServiceImpl(
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository
    ) {
        this.restaurantRepository = restaurantRepository;
        this.menuRepository = menuRepository;
        this.foodItemRepository = foodItemRepository;
    }

    @Override
    public RestaurantResponse createRestaurant(String ownerId, RestaurantRequest request) {
        boolean acceptingOrders = request.acceptingOrders() == null || request.acceptingOrders();
        Restaurant restaurant = Restaurant.create(
                ownerId,
                request.restaurantName(),
                request.description(),
                request.cuisineTypes(),
                request.address(),
                request.contactNumber(),
                request.email(),
                request.openingTime(),
                request.closingTime(),
                acceptingOrders
        );
        if (request.imageUrl() != null && !request.imageUrl().isBlank()) {
            restaurant.assignImageUrl(request.imageUrl());
        }
        applyResolvedLocation(restaurant, request);
        Restaurant saved = restaurantRepository.save(restaurant);
        return RestaurantResponse.from(saved);
    }

    @Override
    public PagedResponse<RestaurantResponse> getMyRestaurants(String ownerId, int page, int size) {
        Pageable pageable = PaginationValidator.toPageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RestaurantResponse> result = restaurantRepository.findByOwnerIdAndActiveTrue(ownerId, pageable)
                .map(RestaurantResponse::from);
        return PagedResponse.from(result);
    }

    @Override
    public RestaurantResponse getActiveRestaurantById(String restaurantId) {
        Restaurant restaurant = requireActiveRestaurant(restaurantId);
        if (restaurant.isAdminSuspended()) {
            throw new ResourceNotFoundException("Restaurant not found.");
        }
        return RestaurantResponse.from(restaurant);
    }

    @Override
    public RestaurantResponse updateRestaurant(String ownerId, String restaurantId, RestaurantRequest request) {
        Restaurant restaurant = requireOwnedActiveRestaurant(ownerId, restaurantId);
        if (restaurant.isAdminSuspended() && Boolean.TRUE.equals(request.acceptingOrders())) {
            throw new ForbiddenOperationException(
                    "Restaurant is suspended by platform administration and cannot accept orders until reinstated."
            );
        }
        boolean acceptingOrders = restaurant.isAdminSuspended()
                ? false
                : (request.acceptingOrders() != null ? request.acceptingOrders() : restaurant.isAcceptingOrders());
        restaurant.updateDetails(
                request.restaurantName(),
                request.description(),
                request.cuisineTypes(),
                request.address(),
                request.contactNumber(),
                request.email(),
                request.openingTime(),
                request.closingTime(),
                acceptingOrders
        );
        if (request.imageUrl() != null) {
            restaurant.assignImageUrl(request.imageUrl());
        }
        applyResolvedLocation(restaurant, request);
        Restaurant updated = restaurantRepository.save(restaurant);
        return RestaurantResponse.from(updated);
    }

    @Override
    public RestaurantResponse updateAcceptingOrders(
            String ownerId,
            String restaurantId,
            RestaurantStatusRequest request
    ) {
        Restaurant restaurant = requireOwnedActiveRestaurant(ownerId, restaurantId);
        if (restaurant.isAdminSuspended() && Boolean.TRUE.equals(request.acceptingOrders())) {
            throw new ForbiddenOperationException(
                    "Restaurant is suspended by platform administration and cannot accept orders until reinstated."
            );
        }
        restaurant.updateAcceptingOrders(request.acceptingOrders());
        Restaurant updated = restaurantRepository.save(restaurant);
        return RestaurantResponse.from(updated);
    }

    @Override
    public void deleteRestaurant(String ownerId, String restaurantId) {
        Restaurant restaurant = requireOwnedActiveRestaurant(ownerId, restaurantId);
        restaurant.deactivate();
        restaurantRepository.save(restaurant);

        List<Menu> activeMenus = menuRepository.findByRestaurantIdAndActiveTrue(restaurant.getId());
        if (!activeMenus.isEmpty()) {
            activeMenus.forEach(Menu::deactivate);
            menuRepository.saveAll(activeMenus);
        }

        List<FoodItem> items = foodItemRepository.findByRestaurantId(restaurant.getId());
        if (!items.isEmpty()) {
            items.forEach(item -> item.updateAvailability(false));
            foodItemRepository.saveAll(items);
        }
    }

    @Override
    public PagedResponse<RestaurantResponse> searchRestaurants(String keyword, int page, int size) {
        Pageable pageable = PaginationValidator.toPageable(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "averageRating").and(Sort.by("restaurantName"))
        );
        Page<RestaurantResponse> result = restaurantRepository.searchActiveRestaurants(keyword, pageable)
                .map(RestaurantResponse::from);
        return PagedResponse.from(result);
    }

    @Override
    public PagedResponse<RestaurantResponse> searchRestaurants(
            String keyword,
            String cuisine,
            Boolean openNow,
            String sort,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(page, size, resolveSort(sort));
        Page<RestaurantResponse> result = restaurantRepository
                .searchActiveRestaurants(keyword, cuisine, openNow, pageable)
                .map(RestaurantResponse::from);
        return PagedResponse.from(result);
    }

    @Override
    public PagedResponse<RestaurantResponse> searchRestaurants(
            String keyword,
            String city,
            String state,
            String locality,
            String cuisine,
            Boolean openNow,
            String sort,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(page, size, resolveSort(sort));
        Page<RestaurantResponse> result = restaurantRepository
                .searchActiveRestaurants(keyword, city, state, locality, cuisine, openNow, pageable)
                .map(RestaurantResponse::from);
        return PagedResponse.from(result);
    }

    private static Sort resolveSort(String sort) {
        return switch (sort != null ? sort.trim().toLowerCase() : "rating") {
            case "name", "name_asc" -> Sort.by(Sort.Direction.ASC, "restaurantName");
            case "open", "open_first" -> Sort.by(Sort.Direction.DESC, "acceptingOrders")
                    .and(Sort.by(Sort.Direction.DESC, "averageRating"))
                    .and(Sort.by("restaurantName"));
            default -> Sort.by(Sort.Direction.DESC, "averageRating").and(Sort.by("restaurantName"));
        };
    }

    private static void applyResolvedLocation(Restaurant restaurant, RestaurantRequest request) {
        ResolvedLocation resolved = IndianLocationDirectory.resolveForSave(
                request.address(),
                request.locality(),
                request.city(),
                request.state(),
                request.country(),
                request.postalCode(),
                request.latitude(),
                request.longitude()
        );
        restaurant.assignLocation(
                resolved.locality(),
                resolved.city(),
                resolved.state(),
                resolved.country(),
                resolved.postalCode(),
                resolved.latitude(),
                resolved.longitude()
        );
    }

    private Restaurant requireActiveRestaurant(String restaurantId) {
        ObjectIdValidator.validate(restaurantId, "restaurant");
        return restaurantRepository.findByIdAndActiveTrue(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
    }

    private Restaurant requireOwnedActiveRestaurant(String ownerId, String restaurantId) {
        Restaurant restaurant = requireActiveRestaurant(restaurantId);
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to manage this restaurant.");
        }
        return restaurant;
    }
}
