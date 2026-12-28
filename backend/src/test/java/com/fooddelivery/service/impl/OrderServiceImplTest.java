package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.config.OrderPricingProperties;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.Cart;
import com.fooddelivery.domain.model.CartItem;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.request.CancelOrderRequest;
import com.fooddelivery.dto.request.DeliveryAddressRequest;
import com.fooddelivery.dto.request.PlaceOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.repository.CartRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class OrderServiceImplTest {

    private OrderRepository orderRepository;
    private CartRepository cartRepository;
    private RestaurantRepository restaurantRepository;
    private MenuRepository menuRepository;
    private FoodItemRepository foodItemRepository;
    private OrderPricingProperties pricingProperties;
    private OrderNumberTrieIndex orderNumberTrieIndex;
    private OrderServiceImpl orderService;

    private String customerA;
    private String customerB;
    private String ownerA;
    private String ownerB;
    private String restaurantId;
    private String menuId;
    private String foodItemId;
    private String orderId;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        cartRepository = mock(CartRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        menuRepository = mock(MenuRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        pricingProperties = new OrderPricingProperties(); // INR, 40.00 fee < 499, 5% tax
        orderNumberTrieIndex = new OrderNumberTrieIndex();

        orderService = new OrderServiceImpl(
                orderRepository, cartRepository, restaurantRepository, menuRepository,
                foodItemRepository, pricingProperties, orderNumberTrieIndex
        );

        customerA = new ObjectId().toHexString();
        customerB = new ObjectId().toHexString();
        ownerA = new ObjectId().toHexString();
        ownerB = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        menuId = new ObjectId().toHexString();
        foodItemId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
    }

    @Test
    void successfulCheckoutRecalculatesBackendPricesDeliveryFeeTaxClearsCartAndIndexesTrie() {
        // Cart has stale unit price 100.00, DB actually has 200.00 -> backend MUST use DB price 200.00!
        Cart cart = cartWithSingleItem(customerA, restaurantId, foodItemId, new BigDecimal("100.00"), 2);
        Restaurant restaurant = restaurant(restaurantId, ownerA, true, true);
        Menu menu = activeMenu(menuId, restaurantId);
        FoodItem freshFood = foodItem(foodItemId, restaurantId, menuId, "Paneer Tikka", "200.00", true);

        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.of(cart));
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(restaurant));
        when(foodItemRepository.findByRestaurantId(restaurantId)).thenReturn(List.of(freshFood));
        when(menuRepository.findByRestaurantIdAndActiveTrue(restaurantId)).thenReturn(List.of(menu));
        when(orderRepository.findByOrderNumber(any())).thenReturn(Optional.empty());
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", orderId);
            return o;
        });
        when(cartRepository.save(cart)).thenReturn(cart);

        OrderResponse order = orderService.placeOrder(customerA, sampleCheckoutRequest("chk-1"));

        // itemTotal = 2 * 200.00 = 400.00 (< 499 threshold -> delivery = 40.00)
        // tax = 400.00 * 0.05 = 20.00; grandTotal = 460.00
        assertThat(order.id()).isEqualTo(orderId);
        assertThat(order.orderNumber()).startsWith("CR-");
        assertThat(order.itemTotal()).isEqualByComparingTo("400.00");
        assertThat(order.deliveryFee()).isEqualByComparingTo("40.00");
        assertThat(order.taxAmount()).isEqualByComparingTo("20.00");
        assertThat(order.grandTotal()).isEqualByComparingTo("460.00");
        assertThat(order.orderStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(order.paymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(order.items().get(0).unitPrice()).isEqualByComparingTo("200.00");
        assertThat(order.statusHistory()).hasSize(1);
        assertThat(cart.isEmpty()).isTrue();
        assertThat(cart.getRestaurantId()).isNull();
        assertThat(orderNumberTrieIndex.indexedCount()).isEqualTo(1);
    }

    @Test
    void freeDeliveryThresholdAppliesWhenItemTotalReachesMinimum() {
        Cart cart = cartWithSingleItem(customerA, restaurantId, foodItemId, new BigDecimal("250.00"), 2);
        Restaurant restaurant = restaurant(restaurantId, ownerA, true, true);
        Menu menu = activeMenu(menuId, restaurantId);
        FoodItem freshFood = foodItem(foodItemId, restaurantId, menuId, "Family Biryani", "500.00", true);

        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.of(cart));
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(restaurant));
        when(foodItemRepository.findByRestaurantId(restaurantId)).thenReturn(List.of(freshFood));
        when(menuRepository.findByRestaurantIdAndActiveTrue(restaurantId)).thenReturn(List.of(menu));
        when(orderRepository.findByOrderNumber(any())).thenReturn(Optional.empty());
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", orderId);
            return o;
        });
        when(cartRepository.save(cart)).thenReturn(cart);

        OrderResponse order = orderService.placeOrder(customerA, sampleCheckoutRequest(null));

        assertThat(order.itemTotal()).isEqualByComparingTo("1000.00");
        assertThat(order.deliveryFee()).isEqualByComparingTo("0.00");
        assertThat(order.taxAmount()).isEqualByComparingTo("50.00");
        assertThat(order.grandTotal()).isEqualByComparingTo("1050.00");
    }

    @Test
    void emptyCartUnavailableFoodInactiveRestaurantAndDuplicateKeyFailAndRetainCart() {
        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> orderService.placeOrder(customerA, sampleCheckoutRequest(null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("empty");

        // Unavailable food -> throws 409 and retains cart untouched!
        Cart cart = cartWithSingleItem(customerA, restaurantId, foodItemId, new BigDecimal("200.00"), 1);
        Restaurant restaurant = restaurant(restaurantId, ownerA, true, true);
        Menu menu = activeMenu(menuId, restaurantId);
        FoodItem soldOut = foodItem(foodItemId, restaurantId, menuId, "Special Thali", "200.00", false);

        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.of(cart));
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(restaurant));
        when(foodItemRepository.findByRestaurantId(restaurantId)).thenReturn(List.of(soldOut));
        when(menuRepository.findByRestaurantIdAndActiveTrue(restaurantId)).thenReturn(List.of(menu));

        assertThatThrownBy(() -> orderService.placeOrder(customerA, sampleCheckoutRequest(null)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("unavailable");
        assertThat(cart.isEmpty()).isFalse();
        verify(cartRepository, never()).save(any());

        // Inactive restaurant -> throws 409 and retains cart
        Restaurant inactive = restaurant(restaurantId, ownerA, false, false);
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> orderService.placeOrder(customerA, sampleCheckoutRequest(null)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("inactive");
        assertThat(cart.isEmpty()).isFalse();

        // Duplicate idempotency key -> throws 409
        when(orderRepository.findByCheckoutIdempotencyKey(customerA + ":dup-key"))
                .thenReturn(Optional.of(samplePlacedOrder()));
        assertThatThrownBy(() -> orderService.placeOrder(customerA, sampleCheckoutRequest("dup-key")))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("Duplicate checkout");
    }

    @Test
    void concurrentCartModificationDuringCheckoutCompensatesByRemovingDuplicateOrder() {
        Cart cart = cartWithSingleItem(customerA, restaurantId, foodItemId, new BigDecimal("200.00"), 1);
        Restaurant restaurant = restaurant(restaurantId, ownerA, true, true);
        Menu menu = activeMenu(menuId, restaurantId);
        FoodItem freshFood = foodItem(foodItemId, restaurantId, menuId, "Paneer Tikka", "200.00", true);

        when(cartRepository.findByCustomerId(customerA)).thenReturn(Optional.of(cart));
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(restaurant));
        when(foodItemRepository.findByRestaurantId(restaurantId)).thenReturn(List.of(freshFood));
        when(menuRepository.findByRestaurantIdAndActiveTrue(restaurantId)).thenReturn(List.of(menu));
        when(orderRepository.findByOrderNumber(any())).thenReturn(Optional.empty());
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", orderId);
            return o;
        });
        when(cartRepository.save(cart)).thenThrow(new OptimisticLockingFailureException("version mismatch"));

        assertThatThrownBy(() -> orderService.placeOrder(customerA, sampleCheckoutRequest(null)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("concurrently");

        verify(orderRepository).delete(any(Order.class));
        assertThat(orderNumberTrieIndex.indexedCount()).isZero();
    }

    @Test
    void lifecycleTransitionsCancellationRulesAndOwnershipEnforced() {
        Order order = samplePlacedOrder();
        Restaurant owned = restaurant(restaurantId, ownerA, true, true);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(owned));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Another customer cannot view, track, or cancel
        assertThatThrownBy(() -> orderService.getCustomerOrderById(customerB, orderId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> orderService.cancelOrder(customerB, orderId, new CancelOrderRequest("nope")))
                .isInstanceOf(ForbiddenOperationException.class);

        // Another restaurant owner cannot view or update status
        assertThatThrownBy(() -> orderService.getRestaurantOrderById(ownerB, orderId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerB, orderId, new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, "hi")))
                .isInstanceOf(ForbiddenOperationException.class);

        // Invalid transition PLACED -> DELIVERED rejected
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.DELIVERED, "skip")))
                .isInstanceOf(ResourceConflictException.class);

        // Valid restaurant preparation PLACED -> CONFIRMED -> PREPARING -> READY_FOR_PICKUP
        assertThat(orderService.updateOrderStatus(ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, "ok"))
                .orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(orderService.updateOrderStatus(ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.PREPARING, "cooking"))
                .orderStatus()).isEqualTo(OrderStatus.PREPARING);

        // Customer cannot cancel once PREPARING has begun
        assertThatThrownBy(() -> orderService.cancelOrder(customerA, orderId, new CancelOrderRequest("too late")))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("PREPARING");

        orderService.updateOrderStatus(ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.READY_FOR_PICKUP, "packed"));

        // Restaurant users cannot bypass delivery partners to mark OUT_FOR_DELIVERY or DELIVERED
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.OUT_FOR_DELIVERY, "rider")))
                .isInstanceOf(ForbiddenOperationException.class);

        String deliveryPartnerUserId = new ObjectId().toHexString();
        orderService.synchronizeDeliveryStatusTransition(
                orderId, OrderStatus.OUT_FOR_DELIVERY, deliveryPartnerUserId, Role.DELIVERY_PARTNER, Instant.now(), "rider"
        );
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.DELIVERED, "handed over")))
                .isInstanceOf(ForbiddenOperationException.class);

        OrderResponse delivered = orderService.synchronizeDeliveryStatusTransition(
                orderId, OrderStatus.DELIVERED, deliveryPartnerUserId, Role.DELIVERY_PARTNER, Instant.now(), "handed over"
        );
        assertThat(delivered.orderStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(delivered.statusHistory()).hasSize(6);

        // DELIVERED cannot transition back to PREPARING
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.PREPARING, "revert")))
                .isInstanceOf(ResourceConflictException.class);

        // Customer cancellation works on PLACED/CONFIRMED, then blocks transitions afterward
        Order freshPlaced = samplePlacedOrder();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(freshPlaced));
        OrderResponse cancelled = orderService.cancelOrder(customerA, orderId, new CancelOrderRequest("changed mind"));
        assertThat(cancelled.orderStatus()).isEqualTo(OrderStatus.CANCELLED);

        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, "too late")))
                .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void customerHistoryRestaurantListAndAdminOrderAccessWorkCorrectly() {
        Order order = samplePlacedOrder();
        Restaurant owned = restaurant(restaurantId, ownerA, true, true);

        when(orderRepository.findByCustomerIdOrderByCreatedAtDesc(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order)));
        when(restaurantRepository.findByOwnerIdAndActiveTrue(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(owned)));
        when(orderRepository.findOrdersForRestaurants(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order)));
        when(orderRepository.findOrdersForAdmin(any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order)));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        PagedResponse<OrderResponse> customerOrders = orderService.getCustomerOrders(customerA, null, 0, 10);
        assertThat(customerOrders.content()).hasSize(1);

        PagedResponse<OrderResponse> ownerOrders = orderService.getRestaurantOrders(ownerA, null, null, null, 0, 10);
        assertThat(ownerOrders.content()).hasSize(1);

        PagedResponse<OrderResponse> adminOrders = orderService.getAdminOrders(null, null, null, null, 0, 10);
        assertThat(adminOrders.content()).hasSize(1);
        assertThat(orderService.getAdminOrderById(orderId).id()).isEqualTo(orderId);
    }

    private Cart cartWithSingleItem(
            String customerId, String restId, String itemId, BigDecimal price, int qty
    ) {
        Cart c = Cart.createEmpty(customerId);
        ReflectionTestUtils.setField(c, "id", new ObjectId().toHexString());
        c.assignRestaurant(restId, "Spice Garden");
        c.replaceItemsAndRecalculate(List.of(CartItem.create(itemId, "Snapshot Dish", qty, price)));
        return c;
    }

    private Restaurant restaurant(String id, String ownerId, boolean active, boolean acceptingOrders) {
        Restaurant r = Restaurant.create(
                ownerId, "Spice Garden", "Authentic", List.of("Indian"),
                "Pali Hill, Mumbai", "+91 9876543210", "spice@test.com",
                LocalTime.of(9, 0), LocalTime.of(23, 0), acceptingOrders
        );
        ReflectionTestUtils.setField(r, "id", id);
        if (!active) {
            r.deactivate();
        }
        return r;
    }

    private Menu activeMenu(String id, String restaurantId) {
        Menu m = Menu.create(restaurantId, "Main", "Desc");
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }

    private FoodItem foodItem(
            String id, String restaurantId, String menuId, String name, String price, boolean available
    ) {
        FoodItem item = FoodItem.create(
                restaurantId, menuId, name, "Desc", "Main Course",
                new BigDecimal(price), null, true, available, 18
        );
        ReflectionTestUtils.setField(item, "id", id);
        return item;
    }

    private PlaceOrderRequest sampleCheckoutRequest(String idempotencyKey) {
        return new PlaceOrderRequest(
                new DeliveryAddressRequest(
                        "Aarav Sharma", "+91 9876543210", "Flat 402, Pali Hill",
                        "Near Zig Zag Road", "Bandra West", "Mumbai", "Maharashtra", "400050", "India"
                ),
                "Ring bell once",
                idempotencyKey
        );
    }

    private Order samplePlacedOrder() {
        OrderItem snap = OrderItem.snapshotFrom(
                foodItem(foodItemId, restaurantId, menuId, "Paneer Tikka", "200.00", true), 2
        );
        Order o = Order.place(
                "CR-20261220-ABCDEF",
                customerA,
                restaurantId,
                "Spice Garden",
                null,
                List.of(snap),
                new BigDecimal("400.00"),
                new BigDecimal("40.00"),
                new BigDecimal("20.00"),
                new BigDecimal("460.00"),
                "INR",
                DeliveryAddress.snapshot("Aarav", "+91 9876543210", "Flat 402", "", "Bandra West", "Mumbai", "Maharashtra", "400050", "India"),
                "Ring bell",
                Instant.now()
        );
        ReflectionTestUtils.setField(o, "id", orderId);
        return o;
    }
}
