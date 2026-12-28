package com.fooddelivery.service;

import com.fooddelivery.dto.request.AddToCartRequest;
import com.fooddelivery.dto.request.UpdateCartItemRequest;
import com.fooddelivery.dto.response.CartResponse;

/**
 * Service contract for authenticated customer cart operations.
 */
public interface CartService {

    CartResponse getCart(String customerId);

    CartResponse addItem(String customerId, AddToCartRequest request);

    CartResponse updateItemQuantity(String customerId, String foodItemId, UpdateCartItemRequest request);

    CartResponse removeItem(String customerId, String foodItemId);

    CartResponse clearCart(String customerId);
}
