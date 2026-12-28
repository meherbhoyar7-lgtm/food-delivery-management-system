package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.model.Cart;
import com.fooddelivery.domain.model.CartItem;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.request.AddToCartRequest;
import com.fooddelivery.dto.request.UpdateCartItemRequest;
import com.fooddelivery.dto.response.CartResponse;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.CartRepository;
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

class CartServiceImplTest {

    private CartRepository cartRepository;
    private FoodItemRepository foodItemRepository;
    private MenuRepository menuRepository;
    private RestaurantRepository restaurantRepository;
    private CartServiceImpl cartService;

    private String customerA;
    private String customerB;
    private String restaurant1Id;
    private String restaurant2Id;
    private String menu1Id;
    private String menu2Id;
    private String biryaniId;
    private String naanId;
    private String pizzaId;

    @BeforeEach
    void setUp() {
        cartRepository = mock(CartRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        menuRepository = mock(MenuRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        cartService = new CartServiceImpl(cartRepository, foodItemRepository, menuRepository, restaurantRepository);

        customerA = new ObjectId().toHexString();
        customerB = new ObjectId().toHexString();
        restaurant1Id = new ObjectId().toHexString();
        restaurant2Id = new ObjectId().toHexString();
        menu1Id = new ObjectId().toHexString();
        menu2Id = new ObjectId().toHexString();
        biryaniId = new ObjectId().toHexString();
        naanId = new ObjectId().toHexString();
        pizzaId = new ObjectId().toHexString();

        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> {
            Cart c = inv.getArgument(0);
            if (c.getId() == null) {
                ReflectionTestUtils.setField(c, "id", new ObjectId().toHexString());
            }
            return c;
        });
    }

    @Test
    void addFirstAndDuplicateAndDifferentItemsCalculatesServerTotalsAccurately() {
        Restaurant rest1 = activeRestaurant(restaurant1Id, "Spice Garden", true, true);
        Menu menu1 = activeMenu(menu1Id, restaurant1Id);
        FoodItem biryani = foodItem(biryaniId, restaurant1Id, menu1Id, "Chicken Biryani", "299.00", true);
        FoodItem naan = foodItem(naanId, restaurant1Id, menu1Id, "Butter Naan", "59.50", true);

        Cart cart = Cart.createEmpty(customerA);
        ReflectionTestUtils.setField(cart, "id", new ObjectId().toHexString());

        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.of(cart));
        when(foodItemRepository.findById(biryaniId)).thenReturn(Optional.of(biryani));
        when(foodItemRepository.findById(naanId)).thenReturn(Optional.of(naan));
        when(menuRepository.findByIdAndActiveTrue(menu1Id)).thenReturn(Optional.of(menu1));
        when(restaurantRepository.findById(restaurant1Id)).thenReturn(Optional.of(rest1));

        // 1. Add first item (qty 2)
        CartResponse firstAdd = cartService.addItem(customerA, new AddToCartRequest(biryaniId, 2));
        assertThat(firstAdd.restaurantId()).isEqualTo(restaurant1Id);
        assertThat(firstAdd.items()).hasSize(1);
        assertThat(firstAdd.totalItemCount()).isEqualTo(2);
        assertThat(firstAdd.subtotal()).isEqualByComparingTo("598.00");
        assertThat(firstAdd.totalAmount()).isEqualByComparingTo("598.00");

        // 2. Add duplicate item (qty +1 -> 3 total) via CustomHashMap merge
        CartResponse duplicateAdd = cartService.addItem(customerA, new AddToCartRequest(biryaniId, 1));
        assertThat(duplicateAdd.items()).hasSize(1);
        assertThat(duplicateAdd.items().get(0).quantity()).isEqualTo(3);
        assertThat(duplicateAdd.items().get(0).lineSubtotal()).isEqualByComparingTo("897.00");
        assertThat(duplicateAdd.totalItemCount()).isEqualTo(3);

        // 3. Add second dish from same restaurant -> combines accurately
        CartResponse twoItems = cartService.addItem(customerA, new AddToCartRequest(naanId, 2));
        assertThat(twoItems.items()).hasSize(2);
        assertThat(twoItems.totalItemCount()).isEqualTo(5);
        assertThat(twoItems.subtotal()).isEqualByComparingTo("1016.00");

        // 4. Update quantity to 1
        CartResponse updated = cartService.updateItemQuantity(customerA, biryaniId, new UpdateCartItemRequest(1));
        assertThat(updated.totalItemCount()).isEqualTo(3);
        assertThat(updated.subtotal()).isEqualByComparingTo("418.00");

        // 5. Remove item & clear remaining
        CartResponse afterRemove = cartService.removeItem(customerA, biryaniId);
        assertThat(afterRemove.items()).hasSize(1);
        assertThat(afterRemove.subtotal()).isEqualByComparingTo("119.00");

        CartResponse cleared = cartService.clearCart(customerA);
        assertThat(cleared.items()).isEmpty();
        assertThat(cleared.restaurantId()).isNull();
        assertThat(cleared.subtotal()).isEqualByComparingTo("0.00");
    }

    @Test
    void rejectsZeroOrNegativeQuantityAndUnavailableItemAndInactiveRestaurant() {
        Restaurant activeRest = activeRestaurant(restaurant1Id, "Spice Garden", true, true);
        Restaurant inactiveRest = activeRestaurant(restaurant2Id, "Closed Cafe", false, false);
        Menu menu1 = activeMenu(menu1Id, restaurant1Id);
        Menu menu2 = activeMenu(menu2Id, restaurant2Id);
        FoodItem unavailable = foodItem(biryaniId, restaurant1Id, menu1Id, "Sold Out Biryani", "299.00", false);
        FoodItem fromInactiveRest = foodItem(pizzaId, restaurant2Id, menu2Id, "Margherita", "249.00", true);

        assertThatThrownBy(() -> cartService.addItem(customerA, new AddToCartRequest(biryaniId, 0)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> cartService.addItem(customerA, new AddToCartRequest(biryaniId, -3)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> cartService.updateItemQuantity(customerA, biryaniId, new UpdateCartItemRequest(0)))
                .isInstanceOf(InvalidRequestException.class);

        when(foodItemRepository.findById(biryaniId)).thenReturn(Optional.of(unavailable));
        assertThatThrownBy(() -> cartService.addItem(customerA, new AddToCartRequest(biryaniId, 1)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("unavailable");

        when(foodItemRepository.findById(pizzaId)).thenReturn(Optional.of(fromInactiveRest));
        when(menuRepository.findByIdAndActiveTrue(menu2Id)).thenReturn(Optional.of(menu2));
        when(restaurantRepository.findById(restaurant2Id)).thenReturn(Optional.of(inactiveRest));
        assertThatThrownBy(() -> cartService.addItem(customerA, new AddToCartRequest(pizzaId, 1)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("inactive");

        // Verify different restaurant conflict
        Cart cartA = Cart.createEmpty(customerA);
        cartA.assignRestaurant(restaurant1Id, activeRest.getRestaurantName());
        cartA.replaceItemsAndRecalculate(List.of(
                CartItem.create(biryaniId, "Biryani", 1, new BigDecimal("299.00"))
        ));
        Restaurant activeRest2 = activeRestaurant(restaurant2Id, "Oven Story", true, true);
        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.of(cartA));
        when(restaurantRepository.findById(restaurant2Id)).thenReturn(Optional.of(activeRest2));
        when(menuRepository.findByIdAndActiveTrue(menu1Id)).thenReturn(Optional.of(menu1));

        assertThatThrownBy(() -> cartService.addItem(customerA, new AddToCartRequest(pizzaId, 1)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("another restaurant");
    }

    @Test
    void isolatesCartByAuthenticatedCustomerAndReturnsEmptyCartForFreshCustomer() {
        when(cartRepository.findByCustomerId(customerB)).thenReturn(Optional.empty());
        CartResponse customerBCart = cartService.getCart(customerB);

        assertThat(customerBCart.customerId()).isEqualTo(customerB);
        assertThat(customerBCart.items()).isEmpty();
        assertThat(customerBCart.totalAmount()).isEqualByComparingTo("0.00");

        // Attempting to add into a mismatched repository result must be rejected
        Cart customerACart = Cart.createEmpty(customerA);
        Restaurant rest1 = activeRestaurant(restaurant1Id, "Spice Garden", true, true);
        Menu menu1 = activeMenu(menu1Id, restaurant1Id);
        FoodItem biryani = foodItem(biryaniId, restaurant1Id, menu1Id, "Chicken Biryani", "299.00", true);
        when(cartRepository.findByCustomerId(customerB)).thenReturn(Optional.of(customerACart));
        when(foodItemRepository.findById(biryaniId)).thenReturn(Optional.of(biryani));
        when(menuRepository.findByIdAndActiveTrue(menu1Id)).thenReturn(Optional.of(menu1));
        when(restaurantRepository.findById(restaurant1Id)).thenReturn(Optional.of(rest1));

        assertThatThrownBy(() -> cartService.addItem(customerB, new AddToCartRequest(biryaniId, 1)))
                .isInstanceOf(ResourceConflictException.class);

        // Removing missing item raises 404 ResourceNotFoundException
        Cart emptyB = Cart.createEmpty(customerB);
        when(cartRepository.findByCustomerId(customerB)).thenReturn(Optional.of(emptyB));
        assertThatThrownBy(() -> cartService.removeItem(customerB, biryaniId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(cartRepository, times(3)).findByCustomerId(customerB);
    }

    private Restaurant activeRestaurant(String id, String name, boolean active, boolean acceptingOrders) {
        Restaurant r = Restaurant.create(
                new ObjectId().toHexString(), name, "Desc", List.of("Indian"),
                "Street, Mumbai", "+91 9876543210", "kitchen@test.com",
                LocalTime.of(9, 0), LocalTime.of(23, 0), acceptingOrders
        );
        ReflectionTestUtils.setField(r, "id", id);
        if (!active) {
            r.deactivate();
        }
        return r;
    }

    private Menu activeMenu(String id, String restaurantId) {
        Menu m = Menu.create(restaurantId, "Main Menu", "Desc");
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }

    private FoodItem foodItem(
            String id, String restaurantId, String menuId, String name, String price, boolean available
    ) {
        FoodItem item = FoodItem.create(
                restaurantId, menuId, name, "Desc", "Main Course",
                new BigDecimal(price), "https://cdn.example.com/item.jpg", false, available, 20
        );
        ReflectionTestUtils.setField(item, "id", id);
        return item;
    }
}
