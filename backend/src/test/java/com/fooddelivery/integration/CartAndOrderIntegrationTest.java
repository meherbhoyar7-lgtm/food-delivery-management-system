package com.fooddelivery.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.AddToCartRequest;
import com.fooddelivery.dto.request.DeliveryAddressRequest;
import com.fooddelivery.dto.request.PlaceOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.CartResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.repository.CartRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.CartService;
import com.fooddelivery.service.OrderService;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.TestPropertySource;

/**
 * End-to-end persistence and index verification for {@code carts} and {@code orders} against MongoDB Atlas.
 * Executes only when {@code MONGODB_URI} is exported in the environment.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.secret=${JWT_SECRET:dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==}",
        "app.jwt.expiration=${JWT_EXPIRATION:3600000}"
})
@EnabledIfEnvironmentVariable(named = "MONGODB_URI", matches = ".+")
class CartAndOrderIntegrationTest {

    @Autowired
    private CartService cartService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private MenuRepository menuRepository;

    @Autowired
    private FoodItemRepository foodItemRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void persistsCartCheckoutOrderLifecycleAndIndexesAgainstMongoAtlas() {
        String runTag = UUID.randomUUID().toString().substring(0, 8);
        User customer = null;
        User owner = null;
        Restaurant restaurant = null;
        Menu menu = null;
        FoodItem foodItem = null;
        CartResponse createdCart = null;
        OrderResponse createdOrder = null;

        try {
            customer = userRepository.save(User.createCustomer(
                    "Phase4 Test Customer",
                    "p4cust-" + runTag + "@test.local",
                    "$2a$10$hashhashhashhashhashhashhashhashhashhashhashhash",
                    "+91 9800000001"
            ));
            owner = userRepository.save(User.createWithRole(
                    "Phase4 Test Owner",
                    "p4owner-" + runTag + "@test.local",
                    "$2a$10$hashhashhashhashhashhashhashhashhashhashhashhash",
                    "+91 9800000002",
                    Role.RESTAURANT,
                    true
            ));

            restaurant = Restaurant.create(
                    owner.getId(),
                    "Phase4 Kitchen " + runTag,
                    "Integration test kitchen",
                    List.of("North Indian"),
                    "Pali Hill Road, Bandra West, Mumbai",
                    "+91 22 40009999",
                    "kitchen-" + runTag + "@test.local",
                    LocalTime.of(9, 0),
                    LocalTime.of(23, 0),
                    true
            );
            restaurant.assignLocation("Bandra West", "Mumbai", "Maharashtra", "India", "400050", 19.0596, 72.8295);
            restaurant = restaurantRepository.save(restaurant);

            menu = menuRepository.save(Menu.create(restaurant.getId(), "Specials", "Test menu"));
            foodItem = foodItemRepository.save(FoodItem.create(
                    restaurant.getId(),
                    menu.getId(),
                    "Phase4 Paneer Masala",
                    "Slow cooked gravy",
                    "North Indian",
                    new BigDecimal("250.00"),
                    null,
                    true,
                    true,
                    20
            ));

            // 1. Add item to cart and verify totals persisted in MongoDB
            createdCart = cartService.addItem(customer.getId(), new AddToCartRequest(foodItem.getId(), 1));
            assertThat(createdCart.subtotal()).isEqualByComparingTo("250.00");

            // 2. Checkout and verify price + delivery fee + tax + cart cleared
            String idempKey = "p4-it-" + runTag;
            PlaceOrderRequest checkoutReq = new PlaceOrderRequest(
                    new DeliveryAddressRequest(
                            "Test Buyer", "+91 9800000001", "Flat 101, Pali Hill", null,
                            "Bandra West", "Mumbai", "Maharashtra", "400050", "India"
                    ),
                    "Integration test note",
                    idempKey
            );
            createdOrder = orderService.placeOrder(customer.getId(), checkoutReq);
            assertThat(createdOrder.itemTotal()).isEqualByComparingTo("250.00");
            assertThat(createdOrder.deliveryFee()).isEqualByComparingTo("40.00");
            assertThat(createdOrder.taxAmount()).isEqualByComparingTo("12.50");
            assertThat(createdOrder.grandTotal()).isEqualByComparingTo("302.50");
            assertThat(createdOrder.orderStatus()).isEqualTo(OrderStatus.PLACED);

            CartResponse clearedCart = cartService.getCart(customer.getId());
            assertThat(clearedCart.items()).isEmpty();
            assertThat(clearedCart.restaurantId()).isNull();

            // 3. Duplicate checkout idempotency protection
            final String finalCustomerId = customer.getId();
            final String finalFoodItemId = foodItem.getId();
            assertThatThrownBy(() -> {
                cartService.addItem(finalCustomerId, new AddToCartRequest(finalFoodItemId, 1));
                orderService.placeOrder(finalCustomerId, checkoutReq);
            }).isInstanceOf(ResourceConflictException.class);

            // Clean temporary item added before duplicate idempotency check
            cartService.clearCart(customer.getId());

            // 4. Trie-backed prefix lookup for restaurant owner
            String prefix = createdOrder.orderNumber().substring(0, 12);
            PagedResponse<OrderResponse> prefixMatches = orderService.getRestaurantOrders(
                    owner.getId(), restaurant.getId(), null, prefix, 0, 10
            );
            String targetOrderId = createdOrder.id();
            assertThat(prefixMatches.content()).anyMatch(o -> o.id().equals(targetOrderId));

            // 5. Status transition persisted
            OrderResponse confirmed = orderService.updateOrderStatus(
                    owner.getId(), targetOrderId, new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, "Accepted")
            );
            assertThat(confirmed.orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
            assertThat(confirmed.statusHistory()).hasSize(2);

            // 6. Verify MongoDB indexes exist on carts and orders collections
            List<IndexInfo> cartIndexes = mongoTemplate.indexOps("carts").getIndexInfo();
            List<IndexInfo> orderIndexes = mongoTemplate.indexOps("orders").getIndexInfo();
            assertThat(cartIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "customerId".equals(f.getKey()));
            });
            assertThat(orderIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "orderNumber".equals(f.getKey()));
            });
            assertThat(orderIndexes).anySatisfy(idx ->
                    assertThat(idx.getName()).isEqualTo("idx_orders_customer_created"));
        } finally {
            if (createdOrder != null && createdOrder.id() != null) {
                orderRepository.deleteById(createdOrder.id());
            }
            if (createdCart != null && createdCart.id() != null) {
                cartRepository.deleteById(createdCart.id());
            } else if (customer != null && customer.getId() != null) {
                cartRepository.findByCustomerId(customer.getId()).ifPresent(cartRepository::delete);
            }
            if (foodItem != null && foodItem.getId() != null) {
                foodItemRepository.deleteById(foodItem.getId());
            }
            if (menu != null && menu.getId() != null) {
                menuRepository.deleteById(menu.getId());
            }
            if (restaurant != null && restaurant.getId() != null) {
                restaurantRepository.deleteById(restaurant.getId());
            }
            if (owner != null && owner.getId() != null) {
                userRepository.deleteById(owner.getId());
            }
            if (customer != null && customer.getId() != null) {
                userRepository.deleteById(customer.getId());
            }
        }
    }
}
