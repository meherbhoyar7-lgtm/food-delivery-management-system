package com.fooddelivery.service.impl;

import com.fooddelivery.domain.model.Cart;
import com.fooddelivery.domain.model.CartItem;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dsa.map.CustomHashMap;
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
import com.fooddelivery.service.CartService;
import com.fooddelivery.util.ObjectIdValidator;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * Implements single-customer, single-restaurant shopping cart management with authoritative backend
 * item validation, price recalculation, and {@link CustomHashMap}-backed line-item aggregation.
 */
@Service
public class CartServiceImpl implements CartService {

    private static final Logger log = LoggerFactory.getLogger(CartServiceImpl.class);
    private static final int MAX_ITEM_QUANTITY = 50;

    private final CartRepository cartRepository;
    private final FoodItemRepository foodItemRepository;
    private final MenuRepository menuRepository;
    private final RestaurantRepository restaurantRepository;

    public CartServiceImpl(
            CartRepository cartRepository,
            FoodItemRepository foodItemRepository,
            MenuRepository menuRepository,
            RestaurantRepository restaurantRepository
    ) {
        this.cartRepository = cartRepository;
        this.foodItemRepository = foodItemRepository;
        this.menuRepository = menuRepository;
        this.restaurantRepository = restaurantRepository;
    }

    @Override
    public CartResponse getCart(String customerId) {
        return cartRepository.findByCustomerId(customerId)
                .map(CartResponse::from)
                .orElseGet(() -> CartResponse.emptyForCustomer(customerId));
    }

    @Override
    public CartResponse addItem(String customerId, AddToCartRequest request) {
        ObjectIdValidator.validate(request.foodItemId(), "food item");
        int quantity = validateQuantity(request.quantity());

        FoodItem foodItem = foodItemRepository.findById(request.foodItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));
        Restaurant restaurant = validatePurchasableFoodItemChain(foodItem);

        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseGet(() -> Cart.createEmpty(customerId));

        if (!cart.isOwnedBy(customerId)) {
            throw new ResourceConflictException("Cart ownership mismatch.");
        }

        if (!cart.isEmpty()
                && cart.getRestaurantId() != null
                && !cart.getRestaurantId().equals(restaurant.getId())) {
            throw new ResourceConflictException(
                    "Your cart contains items from another restaurant. Clear your cart before switching restaurants."
            );
        }

        // Aggregate via CustomHashMap (O(N) time, O(N) space; O(1) average lookup by foodItemId)
        CustomHashMap<String, CartItem> itemMap = new CustomHashMap<>();
        List<String> orderKeys = new ArrayList<>();
        for (CartItem existing : cart.getItems()) {
            CartItem copy = CartItem.create(
                    existing.getFoodItemId(),
                    existing.getFoodItemName(),
                    existing.getQuantity(),
                    existing.getUnitPrice()
            );
            itemMap.put(existing.getFoodItemId(), copy);
            orderKeys.add(existing.getFoodItemId());
        }

        CartItem target = itemMap.get(foodItem.getId());
        if (target == null) {
            CartItem created = CartItem.create(
                    foodItem.getId(),
                    foodItem.getName(),
                    quantity,
                    foodItem.getPrice()
            );
            itemMap.put(foodItem.getId(), created);
            orderKeys.add(foodItem.getId());
        } else {
            int combinedQuantity = target.getQuantity() + quantity;
            if (combinedQuantity > MAX_ITEM_QUANTITY) {
                throw new InvalidRequestException(
                        "Quantity for a single item cannot exceed " + MAX_ITEM_QUANTITY + "."
                );
            }
            target.updateSnapshot(foodItem.getName(), combinedQuantity, foodItem.getPrice());
        }

        List<CartItem> rebuilt = new ArrayList<>(orderKeys.size());
        for (String key : orderKeys) {
            rebuilt.add(itemMap.get(key));
        }

        cart.assignRestaurant(restaurant.getId(), restaurant.getRestaurantName());
        cart.replaceItemsAndRecalculate(rebuilt);

        Cart saved = saveCartGuardingDuplicateCreation(cart);
        log.debug("Updated cart for customer={} restaurant={} items={}",
                customerId, restaurant.getId(), saved.getTotalItemCount());
        return CartResponse.from(saved);
    }

    @Override
    public CartResponse updateItemQuantity(
            String customerId,
            String foodItemId,
            UpdateCartItemRequest request
    ) {
        ObjectIdValidator.validate(foodItemId, "food item");
        int quantity = validateQuantity(request.quantity());

        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Active cart not found."));

        CartItem existingTarget = cart.getItems().stream()
                .filter(i -> i.getFoodItemId().equals(foodItemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found in cart."));

        FoodItem foodItem = foodItemRepository.findById(foodItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item is no longer available."));
        Restaurant restaurant = validatePurchasableFoodItemChain(foodItem);

        if (cart.getRestaurantId() != null && !cart.getRestaurantId().equals(restaurant.getId())) {
            throw new ResourceConflictException("Cart item restaurant ownership is inconsistent.");
        }

        List<CartItem> updatedList = new ArrayList<>(cart.getItems().size());
        for (CartItem current : cart.getItems()) {
            CartItem entry = CartItem.create(
                    current.getFoodItemId(),
                    current.getFoodItemName(),
                    current.getQuantity(),
                    current.getUnitPrice()
            );
            if (current.getFoodItemId().equals(existingTarget.getFoodItemId())) {
                entry.updateSnapshot(foodItem.getName(), quantity, foodItem.getPrice());
            }
            updatedList.add(entry);
        }

        cart.assignRestaurant(restaurant.getId(), restaurant.getRestaurantName());
        cart.replaceItemsAndRecalculate(updatedList);
        Cart saved = cartRepository.save(cart);
        return CartResponse.from(saved);
    }

    @Override
    public CartResponse removeItem(String customerId, String foodItemId) {
        ObjectIdValidator.validate(foodItemId, "food item");

        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Active cart not found."));

        boolean exists = cart.getItems().stream().anyMatch(i -> i.getFoodItemId().equals(foodItemId));
        if (!exists) {
            throw new ResourceNotFoundException("Food item not found in cart.");
        }

        List<CartItem> remaining = new ArrayList<>();
        for (CartItem current : cart.getItems()) {
            if (!current.getFoodItemId().equals(foodItemId)) {
                remaining.add(CartItem.create(
                        current.getFoodItemId(),
                        current.getFoodItemName(),
                        current.getQuantity(),
                        current.getUnitPrice()
                ));
            }
        }

        cart.replaceItemsAndRecalculate(remaining);
        Cart saved = cartRepository.save(cart);
        return CartResponse.from(saved);
    }

    @Override
    public CartResponse clearCart(String customerId) {
        return cartRepository.findByCustomerId(customerId)
                .map(cart -> {
                    cart.clear();
                    return CartResponse.from(cartRepository.save(cart));
                })
                .orElseGet(() -> CartResponse.emptyForCustomer(customerId));
    }

    private Restaurant validatePurchasableFoodItemChain(FoodItem foodItem) {
        if (!foodItem.isAvailable()) {
            throw new ResourceConflictException("This food item is currently unavailable.");
        }
        Menu menu = menuRepository.findByIdAndActiveTrue(foodItem.getMenuId())
                .orElseThrow(() -> new ResourceConflictException("Parent menu is inactive or removed."));
        if (!foodItem.belongsToRestaurant(menu.getRestaurantId())) {
            throw new InvalidRequestException("Food item and menu restaurant relationship is inconsistent.");
        }
        Restaurant restaurant = restaurantRepository.findById(foodItem.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent restaurant not found."));
        if (!restaurant.isActive()) {
            throw new ResourceConflictException("Cannot add items from an inactive restaurant.");
        }
        if (restaurant.isAdminSuspended()) {
            throw new ResourceConflictException("This restaurant is currently suspended and cannot accept orders.");
        }
        if (!restaurant.isAcceptingOrders()) {
            throw new ResourceConflictException("This restaurant is currently not accepting orders.");
        }
        return restaurant;
    }

    private int validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new InvalidRequestException("Quantity must be greater than zero.");
        }
        if (quantity > MAX_ITEM_QUANTITY) {
            throw new InvalidRequestException(
                    "Quantity per item cannot exceed " + MAX_ITEM_QUANTITY + "."
            );
        }
        return quantity;
    }

    private Cart saveCartGuardingDuplicateCreation(Cart cart) {
        try {
            return cartRepository.save(cart);
        } catch (DuplicateKeyException ex) {
            throw new ResourceConflictException(
                    "Cart was initialized concurrently in another request. Please retry."
            );
        }
    }
}
