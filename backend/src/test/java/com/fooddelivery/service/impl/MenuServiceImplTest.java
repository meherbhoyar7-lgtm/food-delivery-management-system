package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class MenuServiceImplTest {

    private MenuRepository menuRepository;
    private RestaurantRepository restaurantRepository;
    private FoodItemRepository foodItemRepository;
    private MenuServiceImpl menuService;

    private String ownerId;
    private String otherOwnerId;
    private String restaurantId;
    private String menuId;

    @BeforeEach
    void setUp() {
        menuRepository = mock(MenuRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        menuService = new MenuServiceImpl(menuRepository, restaurantRepository, foodItemRepository);

        ownerId = new ObjectId().toHexString();
        otherOwnerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        menuId = new ObjectId().toHexString();
    }

    @Test
    void createListUpdateAndDeleteMenuSucceedForOwner() {
        Restaurant restaurant = sampleRestaurant(ownerId);
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(restaurant));
        when(menuRepository.save(any(Menu.class))).thenAnswer(invocation -> {
            Menu m = invocation.getArgument(0);
            if (m.getId() == null) {
                ReflectionTestUtils.setField(m, "id", menuId);
            }
            return m;
        });

        MenuResponse created = menuService.createMenu(
                ownerId,
                restaurantId,
                new MenuRequest("Chef Specials", "Best sellers", true)
        );
        assertThat(created.id()).isEqualTo(menuId);
        assertThat(created.restaurantId()).isEqualTo(restaurantId);
        assertThat(created.menuName()).isEqualTo("Chef Specials");

        Menu persistedMenu = Menu.create(restaurantId, "Chef Specials", "Best sellers");
        ReflectionTestUtils.setField(persistedMenu, "id", menuId);
        when(menuRepository.findByRestaurantIdAndActiveTrueOrderByCreatedAtAsc(restaurantId))
                .thenReturn(List.of(persistedMenu));
        assertThat(menuService.getActiveMenusByRestaurant(restaurantId)).hasSize(1);

        when(menuRepository.findByIdAndActiveTrue(menuId)).thenReturn(Optional.of(persistedMenu));
        MenuResponse updated = menuService.updateMenu(
                ownerId,
                menuId,
                new MenuRequest("Dinner Specials", "Updated", true)
        );
        assertThat(updated.menuName()).isEqualTo("Dinner Specials");

        FoodItem item = FoodItem.create(
                restaurantId,
                menuId,
                "Biryani",
                "Rich rice",
                "Main",
                BigDecimal.valueOf(299),
                null,
                false,
                true,
                20
        );
        when(foodItemRepository.findByMenuId(menuId)).thenReturn(List.of(item));

        menuService.deleteMenu(ownerId, menuId);
        assertThat(persistedMenu.isActive()).isFalse();
        assertThat(item.isAvailable()).isFalse();
        verify(foodItemRepository).saveAll(anyList());
    }

    @Test
    void createMenuRejectsNonOwner() {
        Restaurant restaurant = sampleRestaurant(ownerId);
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(restaurant));

        assertThatThrownBy(() -> menuService.createMenu(
                otherOwnerId,
                restaurantId,
                new MenuRequest("Breakfast", "Morning", true)
        )).isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void createMenuRejectsMissingOrInactiveRestaurant() {
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> menuService.createMenu(
                ownerId,
                restaurantId,
                new MenuRequest("Breakfast", "Morning", true)
        )).isInstanceOf(ResourceNotFoundException.class);
    }

    private Restaurant sampleRestaurant(String owner) {
        Restaurant restaurant = Restaurant.create(
                owner,
                "Spice Garden",
                "Desc",
                List.of("Indian"),
                "Addr",
                "+91 9876543210",
                "a@b.com",
                LocalTime.of(9, 0),
                LocalTime.of(23, 0),
                true
        );
        ReflectionTestUtils.setField(restaurant, "id", restaurantId);
        return restaurant;
    }
}
