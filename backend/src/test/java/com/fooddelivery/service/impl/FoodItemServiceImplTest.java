package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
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
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class FoodItemServiceImplTest {

    private FoodItemRepository foodItemRepository;
    private MenuRepository menuRepository;
    private RestaurantRepository restaurantRepository;
    private FoodItemServiceImpl foodItemService;

    private String ownerId;
    private String otherOwnerId;
    private String restaurantId;
    private String otherRestaurantId;
    private String menuId;
    private String foodItemId;

    @BeforeEach
    void setUp() {
        foodItemRepository = mock(FoodItemRepository.class);
        menuRepository = mock(MenuRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        foodItemService = new FoodItemServiceImpl(foodItemRepository, menuRepository, restaurantRepository);

        ownerId = new ObjectId().toHexString();
        otherOwnerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        otherRestaurantId = new ObjectId().toHexString();
        menuId = new ObjectId().toHexString();
        foodItemId = new ObjectId().toHexString();
    }

    @Test
    void createGetUpdateToggleAndDeleteFoodItemSucceed() {
        Restaurant restaurant = sampleRestaurant(ownerId);
        Menu menu = sampleMenu(restaurantId);
        when(menuRepository.findByIdAndActiveTrue(menuId)).thenReturn(Optional.of(menu));
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(restaurant));
        when(foodItemRepository.save(any(FoodItem.class))).thenAnswer(invocation -> {
            FoodItem item = invocation.getArgument(0);
            if (item.getId() == null) {
                ReflectionTestUtils.setField(item, "id", foodItemId);
            }
            return item;
        });

        FoodItemResponse created = foodItemService.createFoodItem(ownerId, menuId, sampleRequest());
        assertThat(created.id()).isEqualTo(foodItemId);
        assertThat(created.restaurantId()).isEqualTo(restaurantId);
        assertThat(created.menuId()).isEqualTo(menuId);
        assertThat(created.price()).isEqualByComparingTo("299.00");

        FoodItem existing = sampleFoodItem(restaurantId, menuId);
        when(foodItemRepository.findById(foodItemId)).thenReturn(Optional.of(existing));

        assertThat(foodItemService.getFoodItemById(foodItemId).name()).isEqualTo("Chicken Biryani");

        FoodItemResponse toggled = foodItemService.updateAvailability(
                ownerId,
                foodItemId,
                new FoodItemAvailabilityRequest(false)
        );
        assertThat(toggled.available()).isFalse();

        foodItemService.deleteFoodItem(ownerId, foodItemId);
        verify(foodItemRepository).delete(existing);
    }

    @Test
    void rejectInconsistentMenuAndRestaurantRelationship() {
        Menu menuBelongingToOtherRestaurant = sampleMenu(otherRestaurantId);
        FoodItem corruptedItem = sampleFoodItem(restaurantId, menuId);

        when(foodItemRepository.findById(foodItemId)).thenReturn(Optional.of(corruptedItem));
        when(menuRepository.findByIdAndActiveTrue(menuId)).thenReturn(Optional.of(menuBelongingToOtherRestaurant));

        assertThatThrownBy(() -> foodItemService.getFoodItemById(foodItemId))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rejectInactiveParentMenuWhenCreatingFoodItem() {
        when(menuRepository.findByIdAndActiveTrue(menuId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> foodItemService.createFoodItem(ownerId, menuId, sampleRequest()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectNonOwnerModifyingFoodItem() {
        Restaurant restaurant = sampleRestaurant(ownerId);
        Menu menu = sampleMenu(restaurantId);
        FoodItem existing = sampleFoodItem(restaurantId, menuId);

        when(foodItemRepository.findById(foodItemId)).thenReturn(Optional.of(existing));
        when(menuRepository.findByIdAndActiveTrue(menuId)).thenReturn(Optional.of(menu));
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(restaurant));

        assertThatThrownBy(() -> foodItemService.updateFoodItem(otherOwnerId, foodItemId, sampleRequest()))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void filterRejectsInvalidPriceRangesAndReturnsPagedResults() {
        assertThatThrownBy(() -> foodItemService.filterFoodItems(
                "Main Course",
                true,
                BigDecimal.valueOf(500),
                BigDecimal.valueOf(100),
                0,
                10
        )).isInstanceOf(InvalidRequestException.class);

        assertThatThrownBy(() -> foodItemService.filterFoodItems(
                null,
                null,
                BigDecimal.valueOf(-5),
                null,
                0,
                10
        )).isInstanceOf(InvalidRequestException.class);

        FoodItem existing = sampleFoodItem(restaurantId, menuId);
        when(foodItemRepository.filterAvailableFoodItems(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(existing)));

        PagedResponse<FoodItemResponse> filtered = foodItemService.filterFoodItems(
                "Main Course",
                false,
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(400),
                0,
                10
        );
        assertThat(filtered.content()).hasSize(1);
    }

    private Restaurant sampleRestaurant(String owner) {
        Restaurant r = Restaurant.create(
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
        ReflectionTestUtils.setField(r, "id", restaurantId);
        return r;
    }

    private Menu sampleMenu(String parentRestId) {
        Menu m = Menu.create(parentRestId, "Main Menu", "Desc");
        ReflectionTestUtils.setField(m, "id", menuId);
        return m;
    }

    private FoodItem sampleFoodItem(String restId, String parentMenuId) {
        FoodItem item = FoodItem.create(
                restId,
                parentMenuId,
                "Chicken Biryani",
                "Aromatic basmati rice",
                "Main Course",
                new BigDecimal("299.00"),
                "https://cdn.example.com/biryani.jpg",
                false,
                true,
                25
        );
        ReflectionTestUtils.setField(item, "id", foodItemId);
        return item;
    }

    private FoodItemRequest sampleRequest() {
        return new FoodItemRequest(
                "Chicken Biryani",
                "Aromatic basmati rice",
                "Main Course",
                new BigDecimal("299.00"),
                "https://cdn.example.com/biryani.jpg",
                false,
                true,
                25
        );
    }
}
