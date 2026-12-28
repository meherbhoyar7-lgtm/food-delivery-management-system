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
import com.fooddelivery.dto.request.RestaurantRequest;
import com.fooddelivery.dto.request.RestaurantStatusRequest;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantResponse;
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

class RestaurantServiceImplTest {

    private RestaurantRepository restaurantRepository;
    private MenuRepository menuRepository;
    private FoodItemRepository foodItemRepository;
    private RestaurantServiceImpl restaurantService;

    private String ownerId;
    private String otherOwnerId;
    private String restaurantId;

    @BeforeEach
    void setUp() {
        restaurantRepository = mock(RestaurantRepository.class);
        menuRepository = mock(MenuRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        restaurantService = new RestaurantServiceImpl(restaurantRepository, menuRepository, foodItemRepository);

        ownerId = new ObjectId().toHexString();
        otherOwnerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
    }

    @Test
    void createRestaurantDerivesOwnerIdAndPersistsActiveRestaurant() {
        RestaurantRequest request = sampleRequest();
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> {
            Restaurant saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", restaurantId);
            return saved;
        });

        RestaurantResponse response = restaurantService.createRestaurant(ownerId, request);

        assertThat(response.id()).isEqualTo(restaurantId);
        assertThat(response.ownerId()).isEqualTo(ownerId);
        assertThat(response.restaurantName()).isEqualTo("Spice Garden");
        assertThat(response.cuisineTypes()).containsExactly("indian", "biryani");
        assertThat(response.active()).isTrue();
        assertThat(response.acceptingOrders()).isTrue();
        assertThat(response.averageRating()).isEqualTo(0.0);
        // Ambiguous address "42 MG Road" must NOT be guessed into a city
        assertThat(response.city()).isNull();
    }

    @Test
    void createRestaurantWithExplicitMumbaiLocationNormalizesAndPersistsStructuredFields() {
        RestaurantRequest request = new RestaurantRequest(
                "Bandra Pizza Co.",
                "Wood-fired sourdough pizzas",
                List.of("Pizza", "Italian"),
                "Pali Hill Road, Bandra West, Mumbai",
                "+91 22 40001234",
                "bandra@pizza.com",
                LocalTime.of(11, 0),
                LocalTime.of(23, 30),
                true,
                null,
                "Bandra West",
                "Mumbai",
                null,
                null,
                null,
                null,
                null
        );
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> {
            Restaurant saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", restaurantId);
            return saved;
        });

        RestaurantResponse response = restaurantService.createRestaurant(ownerId, request);

        assertThat(response.city()).isEqualTo("Mumbai");
        assertThat(response.state()).isEqualTo("Maharashtra");
        assertThat(response.locality()).isEqualTo("Bandra West");
        assertThat(response.country()).isEqualTo("India");
        assertThat(response.postalCode()).isEqualTo("400050");
    }

    @Test
    void updateRestaurantEnforcesOwnership() {
        Restaurant existing = sampleRestaurant(ownerId);
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> restaurantService.updateRestaurant(otherOwnerId, restaurantId, sampleRequest()))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void updateRestaurantAndStatusSucceedForOwner() {
        Restaurant existing = sampleRestaurant(ownerId);
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(existing));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantRequest updatedReq = new RestaurantRequest(
                "Spice Garden Express",
                "Updated description",
                List.of("North Indian"),
                "99 Residency Rd",
                "+91 9999988888",
                "express@spice.com",
                LocalTime.of(10, 0),
                LocalTime.of(22, 0),
                true
        );

        RestaurantResponse updated = restaurantService.updateRestaurant(ownerId, restaurantId, updatedReq);
        assertThat(updated.restaurantName()).isEqualTo("Spice Garden Express");

        RestaurantResponse statusUpdated = restaurantService.updateAcceptingOrders(
                ownerId,
                restaurantId,
                new RestaurantStatusRequest(false)
        );
        assertThat(statusUpdated.acceptingOrders()).isFalse();
    }

    @Test
    void deleteRestaurantSoftDeactivatesRestaurantMenusAndFoodItems() {
        Restaurant existing = sampleRestaurant(ownerId);
        Menu menu = Menu.create(restaurantId, "Lunch", "Lunch menu");
        FoodItem item = FoodItem.create(
                restaurantId,
                new ObjectId().toHexString(),
                "Paneer Tikka",
                "Grilled paneer",
                "Starters",
                BigDecimal.valueOf(240),
                null,
                true,
                true,
                15
        );

        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(existing));
        when(menuRepository.findByRestaurantIdAndActiveTrue(restaurantId)).thenReturn(List.of(menu));
        when(foodItemRepository.findByRestaurantId(restaurantId)).thenReturn(List.of(item));

        restaurantService.deleteRestaurant(ownerId, restaurantId);

        assertThat(existing.isActive()).isFalse();
        assertThat(existing.isAcceptingOrders()).isFalse();
        assertThat(menu.isActive()).isFalse();
        assertThat(item.isAvailable()).isFalse();
        verify(restaurantRepository).save(existing);
        verify(menuRepository).saveAll(anyList());
        verify(foodItemRepository).saveAll(anyList());
    }

    @Test
    void invalidObjectIdThrowsInvalidRequestException() {
        assertThatThrownBy(() -> restaurantService.getActiveRestaurantById("not-an-object-id"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void missingRestaurantThrowsResourceNotFound() {
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> restaurantService.getActiveRestaurantById(restaurantId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void searchRestaurantsReturnsPagedResults() {
        Restaurant existing = sampleRestaurant(ownerId);
        when(restaurantRepository.searchActiveRestaurants(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(existing)));

        PagedResponse<RestaurantResponse> page = restaurantService.searchRestaurants("Spice", 0, 10);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).restaurantName()).isEqualTo("Spice Garden");
    }

    private Restaurant sampleRestaurant(String owner) {
        Restaurant restaurant = Restaurant.create(
                owner,
                "Spice Garden",
                "Authentic food",
                List.of("Indian", "Biryani"),
                "42 MG Road",
                "+91 9876543210",
                "contact@spice.com",
                LocalTime.of(9, 0),
                LocalTime.of(23, 0),
                true
        );
        ReflectionTestUtils.setField(restaurant, "id", restaurantId);
        return restaurant;
    }

    private RestaurantRequest sampleRequest() {
        return new RestaurantRequest(
                "Spice Garden",
                "Authentic food",
                List.of("Indian", "Biryani"),
                "42 MG Road",
                "+91 9876543210",
                "contact@spice.com",
                LocalTime.of(9, 0),
                LocalTime.of(23, 0),
                true
        );
    }
}
