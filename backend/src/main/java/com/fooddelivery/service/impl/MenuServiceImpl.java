package com.fooddelivery.service.impl;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.request.MenuRequest;
import com.fooddelivery.dto.response.MenuResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.util.ObjectIdValidator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Implements menu CRUD operations enforcing parent restaurant validity and ownership.
 */
@Service
public class MenuServiceImpl implements MenuService {

    private final MenuRepository menuRepository;
    private final RestaurantRepository restaurantRepository;
    private final FoodItemRepository foodItemRepository;

    public MenuServiceImpl(
            MenuRepository menuRepository,
            RestaurantRepository restaurantRepository,
            FoodItemRepository foodItemRepository
    ) {
        this.menuRepository = menuRepository;
        this.restaurantRepository = restaurantRepository;
        this.foodItemRepository = foodItemRepository;
    }

    @Override
    public MenuResponse createMenu(String ownerId, String restaurantId, MenuRequest request) {
        Restaurant restaurant = requireOwnedActiveRestaurant(ownerId, restaurantId);
        Menu menu = Menu.create(restaurant.getId(), request.menuName(), request.description());
        if (Boolean.FALSE.equals(request.active())) {
            menu.deactivate();
        }
        Menu saved = menuRepository.save(menu);
        return MenuResponse.from(saved);
    }

    @Override
    public List<MenuResponse> getActiveMenusByRestaurant(String restaurantId) {
        ObjectIdValidator.validate(restaurantId, "restaurant");
        Restaurant restaurant = restaurantRepository.findByIdAndActiveTrue(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
        if (restaurant.isAdminSuspended()) {
            throw new ResourceNotFoundException("Restaurant not found.");
        }

        return menuRepository.findByRestaurantIdAndActiveTrueOrderByCreatedAtAsc(restaurantId)
                .stream()
                .map(MenuResponse::from)
                .toList();
    }

    @Override
    public MenuResponse updateMenu(String ownerId, String menuId, MenuRequest request) {
        ObjectIdValidator.validate(menuId, "menu");
        Menu menu = menuRepository.findByIdAndActiveTrue(menuId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu not found."));

        requireOwnedActiveRestaurant(ownerId, menu.getRestaurantId());
        menu.updateDetails(request.menuName(), request.description(), request.active());
        Menu updated = menuRepository.save(menu);

        if (!updated.isActive()) {
            markMenuItemsUnavailable(updated.getId());
        }
        return MenuResponse.from(updated);
    }

    @Override
    public void deleteMenu(String ownerId, String menuId) {
        ObjectIdValidator.validate(menuId, "menu");
        Menu menu = menuRepository.findByIdAndActiveTrue(menuId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu not found."));

        requireOwnedActiveRestaurant(ownerId, menu.getRestaurantId());
        menu.deactivate();
        menuRepository.save(menu);
        markMenuItemsUnavailable(menu.getId());
    }

    private Restaurant requireOwnedActiveRestaurant(String ownerId, String restaurantId) {
        ObjectIdValidator.validate(restaurantId, "restaurant");
        Restaurant restaurant = restaurantRepository.findByIdAndActiveTrue(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to manage menus for this restaurant.");
        }
        return restaurant;
    }

    private void markMenuItemsUnavailable(String menuId) {
        List<FoodItem> items = foodItemRepository.findByMenuId(menuId);
        if (!items.isEmpty()) {
            items.forEach(item -> item.updateAvailability(false));
            foodItemRepository.saveAll(items);
        }
    }
}
