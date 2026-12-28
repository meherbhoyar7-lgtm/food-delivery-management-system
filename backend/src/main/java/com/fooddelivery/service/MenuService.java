package com.fooddelivery.service;

import com.fooddelivery.dto.request.MenuRequest;
import com.fooddelivery.dto.response.MenuResponse;
import java.util.List;

/**
 * Service contract for managing menus under a restaurant.
 */
public interface MenuService {

    MenuResponse createMenu(String ownerId, String restaurantId, MenuRequest request);

    List<MenuResponse> getActiveMenusByRestaurant(String restaurantId);

    MenuResponse updateMenu(String ownerId, String menuId, MenuRequest request);

    void deleteMenu(String ownerId, String menuId);
}
