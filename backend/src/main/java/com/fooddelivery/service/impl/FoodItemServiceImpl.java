package com.fooddelivery.service.impl;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dsa.map.CustomHashMap;
import com.fooddelivery.dto.request.FoodItemAvailabilityRequest;
import com.fooddelivery.dto.request.FoodItemRequest;
import com.fooddelivery.dto.response.FoodItemResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.service.FoodItemService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements food item CRUD, menu/restaurant relationship validation, ownership enforcement,
 * and location-aware paginated search/filter operations.
 */
@Service
public class FoodItemServiceImpl implements FoodItemService {

    private final FoodItemRepository foodItemRepository;
    private final MenuRepository menuRepository;
    private final RestaurantRepository restaurantRepository;

    public FoodItemServiceImpl(
            FoodItemRepository foodItemRepository,
            MenuRepository menuRepository,
            RestaurantRepository restaurantRepository
    ) {
        this.foodItemRepository = foodItemRepository;
        this.menuRepository = menuRepository;
        this.restaurantRepository = restaurantRepository;
    }

    @Override
    public FoodItemResponse createFoodItem(String ownerId, String menuId, FoodItemRequest request) {
        ObjectIdValidator.validate(menuId, "menu");
        Menu menu = menuRepository.findByIdAndActiveTrue(menuId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu not found."));

        Restaurant restaurant = requireOwnedActiveRestaurant(ownerId, menu.getRestaurantId());
        boolean available = request.available() == null || request.available();

        FoodItem foodItem = FoodItem.create(
                restaurant.getId(),
                menu.getId(),
                request.name(),
                request.description(),
                request.category(),
                request.price(),
                request.imageUrl(),
                request.vegetarian(),
                available,
                request.preparationTimeMinutes()
        );
        FoodItem saved = foodItemRepository.save(foodItem);
        return FoodItemResponse.from(saved, restaurant);
    }

    @Override
    public PagedResponse<FoodItemResponse> getFoodItemsByRestaurant(String restaurantId, int page, int size) {
        ObjectIdValidator.validate(restaurantId, "restaurant");
        Restaurant restaurant = restaurantRepository.findByIdAndActiveTrue(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
        if (restaurant.isAdminSuspended()) {
            throw new ResourceNotFoundException("Restaurant not found.");
        }

        Pageable pageable = PaginationValidator.toPageable(page, size, Sort.by("category").and(Sort.by("name")));
        List<String> activeMenuIds = menuRepository.findByRestaurantIdAndActiveTrue(restaurantId)
                .stream()
                .map(Menu::getId)
                .toList();

        if (activeMenuIds.isEmpty()) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0, true);
        }

        Page<FoodItemResponse> result = foodItemRepository
                .findByRestaurantIdAndMenuIdIn(restaurantId, activeMenuIds, pageable)
                .map(item -> FoodItemResponse.from(item, restaurant));
        return PagedResponse.from(result);
    }

    @Override
    public FoodItemResponse getFoodItemById(String foodItemId) {
        ObjectIdValidator.validate(foodItemId, "food item");
        FoodItem item = foodItemRepository.findById(foodItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));

        Restaurant parentRestaurant = verifyParentChainActive(item);
        if (parentRestaurant.isAdminSuspended()) {
            throw new ResourceNotFoundException("Food item not found.");
        }
        return FoodItemResponse.from(item, parentRestaurant);
    }

    @Override
    public FoodItemResponse updateFoodItem(String ownerId, String foodItemId, FoodItemRequest request) {
        ObjectIdValidator.validate(foodItemId, "food item");
        FoodItem item = foodItemRepository.findById(foodItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));

        Restaurant restaurant = verifyParentChainActive(item);
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to manage this food item.");
        }

        boolean available = request.available() != null ? request.available() : item.isAvailable();
        item.updateDetails(
                request.name(),
                request.description(),
                request.category(),
                request.price(),
                request.imageUrl(),
                request.vegetarian(),
                available,
                request.preparationTimeMinutes()
        );
        FoodItem updated = foodItemRepository.save(item);
        return FoodItemResponse.from(updated, restaurant);
    }

    @Override
    public FoodItemResponse updateAvailability(
            String ownerId,
            String foodItemId,
            FoodItemAvailabilityRequest request
    ) {
        ObjectIdValidator.validate(foodItemId, "food item");
        FoodItem item = foodItemRepository.findById(foodItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));

        Restaurant restaurant = verifyParentChainActive(item);
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to manage this food item.");
        }

        item.updateAvailability(request.available());
        FoodItem updated = foodItemRepository.save(item);
        return FoodItemResponse.from(updated, restaurant);
    }

    @Override
    public void deleteFoodItem(String ownerId, String foodItemId) {
        ObjectIdValidator.validate(foodItemId, "food item");
        FoodItem item = foodItemRepository.findById(foodItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));

        Restaurant restaurant = restaurantRepository.findByIdAndActiveTrue(item.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent restaurant not found."));
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to delete this food item.");
        }

        foodItemRepository.delete(item);
    }

    @Override
    public PagedResponse<FoodItemResponse> searchFoodItems(String keyword, int page, int size) {
        Pageable pageable = PaginationValidator.toPageable(page, size, Sort.by("name"));
        Page<FoodItem> itemsPage = foodItemRepository.searchAvailableFoodItems(keyword, pageable);
        return toEnrichedPagedResponse(itemsPage);
    }

    @Override
    public PagedResponse<FoodItemResponse> searchFoodItems(
            String keyword,
            String city,
            String state,
            String locality,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(page, size, Sort.by("name"));
        Page<FoodItem> itemsPage = foodItemRepository.searchAvailableFoodItems(keyword, city, state, locality, pageable);
        return toEnrichedPagedResponse(itemsPage);
    }

    @Override
    public PagedResponse<FoodItemResponse> filterFoodItems(
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size
    ) {
        validatePriceRange(minPrice, maxPrice);
        Pageable pageable = PaginationValidator.toPageable(page, size, Sort.by("price").and(Sort.by("name")));
        Page<FoodItem> itemsPage = foodItemRepository
                .filterAvailableFoodItems(category, vegetarian, minPrice, maxPrice, pageable);
        return toEnrichedPagedResponse(itemsPage);
    }

    @Override
    public PagedResponse<FoodItemResponse> filterFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            int page,
            int size
    ) {
        validatePriceRange(minPrice, maxPrice);
        Pageable pageable = PaginationValidator.toPageable(page, size, resolveSort(sort));
        Page<FoodItem> itemsPage = foodItemRepository
                .filterAvailableFoodItems(keyword, category, vegetarian, minPrice, maxPrice, pageable);
        return toEnrichedPagedResponse(itemsPage);
    }

    @Override
    public PagedResponse<FoodItemResponse> filterFoodItems(
            String keyword,
            String category,
            Boolean vegetarian,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            String city,
            String state,
            String locality,
            int page,
            int size
    ) {
        validatePriceRange(minPrice, maxPrice);
        Pageable pageable = PaginationValidator.toPageable(page, size, resolveSort(sort));
        Page<FoodItem> itemsPage = foodItemRepository
                .filterAvailableFoodItems(keyword, category, vegetarian, minPrice, maxPrice, city, state, locality, pageable);
        return toEnrichedPagedResponse(itemsPage);
    }

    private PagedResponse<FoodItemResponse> toEnrichedPagedResponse(Page<FoodItem> itemsPage) {
        List<FoodItem> content = itemsPage.getContent();
        if (content.isEmpty()) {
            return PagedResponse.from(itemsPage.map(FoodItemResponse::from));
        }

        Set<String> restaurantIds = content.stream()
                .map(FoodItem::getRestaurantId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());

        CustomHashMap<String, Restaurant> restaurantById = new CustomHashMap<>(Math.max(16, restaurantIds.size() * 2));
        if (!restaurantIds.isEmpty()) {
            Iterable<Restaurant> parents = restaurantRepository.findAllById(restaurantIds);
            if (parents != null) {
                for (Restaurant restaurant : parents) {
                    if (restaurant != null && restaurant.getId() != null) {
                        restaurantById.put(restaurant.getId(), restaurant);
                    }
                }
            }
        }

        return PagedResponse.from(
                itemsPage.map(item -> FoodItemResponse.from(item, restaurantById.get(item.getRestaurantId())))
        );
    }

    private static Sort resolveSort(String sort) {
        return switch (sort != null ? sort.trim().toLowerCase() : "price_asc") {
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "price").and(Sort.by("name"));
            case "prep_time" -> Sort.by(Sort.Direction.ASC, "preparationTimeMinutes").and(Sort.by("name"));
            case "name" -> Sort.by(Sort.Direction.ASC, "name");
            default -> Sort.by("price").and(Sort.by("name"));
        };
    }

    private static void validatePriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidRequestException("Minimum price must not be negative.");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidRequestException("Maximum price must not be negative.");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new InvalidRequestException("Minimum price cannot exceed maximum price.");
        }
    }

    private Restaurant requireOwnedActiveRestaurant(String ownerId, String restaurantId) {
        ObjectIdValidator.validate(restaurantId, "restaurant");
        Restaurant restaurant = restaurantRepository.findByIdAndActiveTrue(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to manage items for this restaurant.");
        }
        return restaurant;
    }

    private Restaurant verifyParentChainActive(FoodItem item) {
        Menu menu = menuRepository.findByIdAndActiveTrue(item.getMenuId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent menu is missing or inactive."));
        if (!item.belongsToRestaurant(menu.getRestaurantId())) {
            throw new InvalidRequestException("Food item menu and restaurant relationship is inconsistent.");
        }
        return restaurantRepository.findByIdAndActiveTrue(item.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent restaurant is missing or inactive."));
    }
}
