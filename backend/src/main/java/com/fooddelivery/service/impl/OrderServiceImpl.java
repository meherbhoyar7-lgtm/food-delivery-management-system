package com.fooddelivery.service.impl;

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
import com.fooddelivery.dsa.map.CustomHashMap;
import com.fooddelivery.dto.request.AcceptOrderRequest;
import com.fooddelivery.dto.request.CancelOrderRequest;
import com.fooddelivery.dto.request.DeliveryAddressRequest;
import com.fooddelivery.dto.request.PlaceOrderRequest;
import com.fooddelivery.dto.request.RejectOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.OrderTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantOrderSummaryResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.CartRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.service.PaymentService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements checkout order creation with authoritative MongoDB item/pricing verification,
 * immutable snapshots, optimistic-lock compensation for concurrency, strict state-machine
 * validation, and DSA indexing.
 */
@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final String ORDER_NUMBER_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final DateTimeFormatter ORDER_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final int MIN_REJECTION_REASON_LENGTH = 5;
    private static final int MAX_REJECTION_REASON_LENGTH = 300;

    private static final Set<OrderStatus> CANCELLABLE_CUSTOMER_STATUSES =
            EnumSet.of(OrderStatus.PLACED, OrderStatus.CONFIRMED);

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_RESTAURANT_TRANSITIONS =
            buildRestaurantTransitionTable();
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_SYSTEM_DELIVERY_TRANSITIONS =
            buildSystemDeliveryTransitionTable();

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuRepository menuRepository;
    private final FoodItemRepository foodItemRepository;
    private final OrderPricingProperties pricingProperties;
    private final OrderNumberTrieIndex orderNumberTrieIndex;
    private final ObjectProvider<DeliveryAssignmentService> deliveryAssignmentServiceProvider;
    private final ObjectProvider<PaymentService> paymentServiceProvider;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository,
            OrderPricingProperties pricingProperties
    ) {
        this(
                orderRepository,
                cartRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                pricingProperties,
                new OrderNumberTrieIndex(),
                null,
                null
        );
    }

    public OrderServiceImpl(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository,
            OrderPricingProperties pricingProperties,
            OrderNumberTrieIndex orderNumberTrieIndex
    ) {
        this(
                orderRepository,
                cartRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                pricingProperties,
                orderNumberTrieIndex,
                null,
                null
        );
    }

    public OrderServiceImpl(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository,
            OrderPricingProperties pricingProperties,
            OrderNumberTrieIndex orderNumberTrieIndex,
            ObjectProvider<DeliveryAssignmentService> deliveryAssignmentServiceProvider
    ) {
        this(
                orderRepository,
                cartRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                pricingProperties,
                orderNumberTrieIndex,
                deliveryAssignmentServiceProvider,
                null
        );
    }

    @Autowired
    public OrderServiceImpl(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository,
            OrderPricingProperties pricingProperties,
            OrderNumberTrieIndex orderNumberTrieIndex,
            ObjectProvider<DeliveryAssignmentService> deliveryAssignmentServiceProvider,
            ObjectProvider<PaymentService> paymentServiceProvider
    ) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.restaurantRepository = restaurantRepository;
        this.menuRepository = menuRepository;
        this.foodItemRepository = foodItemRepository;
        this.pricingProperties = pricingProperties;
        this.orderNumberTrieIndex = orderNumberTrieIndex;
        this.deliveryAssignmentServiceProvider = deliveryAssignmentServiceProvider;
        this.paymentServiceProvider = paymentServiceProvider;
    }

    @Override
    public OrderResponse placeOrder(String customerId, PlaceOrderRequest request) {
        if (request == null || request.deliveryAddress() == null) {
            throw new InvalidRequestException("Delivery address is required to place an order.");
        }

        String compositeIdempotencyKey = buildScopedIdempotencyKey(customerId, request.idempotencyKey());
        if (compositeIdempotencyKey != null
                && orderRepository.findByCheckoutIdempotencyKey(compositeIdempotencyKey).isPresent()) {
            throw new ResourceConflictException("Duplicate checkout attempt detected for this idempotency key.");
        }

        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new InvalidRequestException("Cannot place an order because your cart is empty."));

        if (!cart.isOwnedBy(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to check out this cart.");
        }
        if (cart.isEmpty() || cart.getRestaurantId() == null) {
            throw new InvalidRequestException("Cannot place an order because your cart is empty.");
        }

        Restaurant restaurant = restaurantRepository.findById(cart.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant associated with this cart was not found."));
        if (!restaurant.isActive()) {
            throw new ResourceConflictException("Cannot place order because the restaurant is inactive.");
        }
        if (restaurant.isAdminSuspended()) {
            throw new ResourceConflictException("Cannot place order because the restaurant is currently suspended.");
        }
        if (!restaurant.isAcceptingOrders()) {
            throw new ResourceConflictException("Cannot place order because the restaurant is currently not accepting orders.");
        }

        List<FoodItem> freshFoodItems = foodItemRepository.findByRestaurantId(restaurant.getId());
        CustomHashMap<String, FoodItem> foodItemIndex = indexFoodItemsById(freshFoodItems);

        List<Menu> activeMenus = menuRepository.findByRestaurantIdAndActiveTrue(restaurant.getId());
        CustomHashMap<String, Menu> activeMenuIndex = indexMenusById(activeMenus);

        List<OrderItem> immutableItems = new ArrayList<>(cart.getItems().size());
        BigDecimal itemTotal = ZERO_AMOUNT;

        for (CartItem cartItem : cart.getItems()) {
            FoodItem freshItem = foodItemIndex.get(cartItem.getFoodItemId());
            if (freshItem == null) {
                throw new ResourceConflictException(
                        "One or more items in your cart are no longer offered by this restaurant."
                );
            }
            if (!freshItem.isAvailable()) {
                throw new ResourceConflictException(
                        "Food item '" + freshItem.getName() + "' is currently unavailable."
                );
            }
            Menu parentMenu = activeMenuIndex.get(freshItem.getMenuId());
            if (parentMenu == null || !freshItem.belongsToRestaurant(parentMenu.getRestaurantId())) {
                throw new ResourceConflictException(
                        "Food item '" + freshItem.getName() + "' belongs to an inactive or invalid menu."
                );
            }
            if (cartItem.getQuantity() <= 0) {
                throw new InvalidRequestException("Cart contains a non-positive item quantity.");
            }

            OrderItem snapshot = OrderItem.snapshotFrom(freshItem, cartItem.getQuantity());
            immutableItems.add(snapshot);
            itemTotal = itemTotal.add(snapshot.getItemSubtotal());
        }

        itemTotal = itemTotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal deliveryFee = computeDeliveryFee(itemTotal);
        BigDecimal taxAmount = computeTaxAmount(itemTotal);
        BigDecimal grandTotal = itemTotal.add(deliveryFee).add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        DeliveryAddress addressSnapshot = toAddressSnapshot(request.deliveryAddress());
        Instant now = Instant.now();
        String orderNumber = generateUniqueOrderNumber(now);

        Order newOrder = Order.place(
                orderNumber,
                customerId,
                restaurant.getId(),
                restaurant.getRestaurantName(),
                compositeIdempotencyKey,
                immutableItems,
                itemTotal,
                deliveryFee,
                taxAmount,
                grandTotal,
                pricingProperties.getCurrency(),
                addressSnapshot,
                request.customerNotes(),
                now
        );

        Order savedOrder;
        try {
            savedOrder = orderRepository.save(newOrder);
        } catch (DuplicateKeyException ex) {
            throw new ResourceConflictException(
                    "Duplicate checkout or order identifier conflict detected. Please retry."
            );
        }

        cart.clear();
        try {
            cartRepository.save(cart);
        } catch (OptimisticLockingFailureException ex) {
            compensateFailedCartClear(savedOrder);
            throw new ResourceConflictException(
                    "Cart was modified or checked out concurrently. Please refresh your cart and try again."
            );
        }

        orderNumberTrieIndex.indexOrder(savedOrder.getOrderNumber(), savedOrder.getId());
        log.info("Order created orderNumber={} customerId={} restaurantId={} grandTotal={}",
                savedOrder.getOrderNumber(), customerId, restaurant.getId(), savedOrder.getGrandTotal());
        return OrderResponse.from(savedOrder);
    }

    @Override
    public PagedResponse<OrderResponse> getCustomerOrders(
            String customerId,
            OrderStatus status,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Order> resultPage = status != null
                ? orderRepository.findByCustomerIdAndOrderStatusOrderByCreatedAtDesc(customerId, status, pageable)
                : orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
        return PagedResponse.from(resultPage.map(OrderResponse::from));
    }

    @Override
    public OrderResponse getCustomerOrderById(String customerId, String orderId) {
        Order order = requireCustomerOwnedOrder(customerId, orderId);
        return OrderResponse.from(order);
    }

    @Override
    public OrderResponse cancelOrder(String customerId, String orderId, CancelOrderRequest request) {
        Order order = requireCustomerOwnedOrder(customerId, orderId);
        if (!CANCELLABLE_CUSTOMER_STATUSES.contains(order.getOrderStatus())) {
            throw new ResourceConflictException(
                    "Order cannot be cancelled once it has reached status " + order.getOrderStatus() + "."
            );
        }

        String note = (request != null && request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Cancelled by customer";

        order.applyStatusTransition(OrderStatus.CANCELLED, customerId, Role.CUSTOMER, Instant.now(), note);
        Order updated = saveOrderWithConflictHandling(order);
        if (deliveryAssignmentServiceProvider != null) {
            deliveryAssignmentServiceProvider.ifAvailable(
                    svc -> svc.cancelActiveAssignmentForOrder(updated.getId(), customerId, Role.CUSTOMER, note)
            );
        }
        return OrderResponse.from(updated);
    }

    @Override
    public OrderTrackingResponse trackCustomerOrder(String customerId, String orderId) {
        Order order = requireCustomerOwnedOrder(customerId, orderId);
        return OrderTrackingResponse.from(order);
    }

    @Override
    public PagedResponse<OrderResponse> getRestaurantOrders(
            String ownerId,
            String restaurantId,
            OrderStatus status,
            String orderNumberPrefix,
            int page,
            int size
    ) {
        return getRestaurantOrders(ownerId, restaurantId, status, null, orderNumberPrefix, page, size);
    }

    @Override
    public PagedResponse<OrderResponse> getRestaurantOrders(
            String ownerId,
            String restaurantId,
            OrderStatus status,
            String group,
            String orderNumberPrefix,
            int page,
            int size
    ) {
        List<String> targetRestaurantIds = resolveOwnedRestaurantIds(ownerId, restaurantId);
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        if (targetRestaurantIds.isEmpty()) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0, true);
        }

        List<String> trieMatches = resolveOrderNumberPrefixIds(orderNumberPrefix);
        Collection<OrderStatus> resolvedGroupStatuses = resolveRestaurantFilterGroup(group);

        Page<Order> result = (status == null && resolvedGroupStatuses != null)
                ? orderRepository.findOrdersForRestaurantsByStatuses(
                        targetRestaurantIds, resolvedGroupStatuses, orderNumberPrefix, trieMatches, pageable
                )
                : orderRepository.findOrdersForRestaurants(
                        targetRestaurantIds, status, orderNumberPrefix, trieMatches, pageable
                );
        return PagedResponse.from(result.map(OrderResponse::from));
    }

    @Override
    public RestaurantOrderSummaryResponse getRestaurantOrderSummary(String ownerId, String restaurantId) {
        String normalizedRestaurantId = (restaurantId != null && !restaurantId.isBlank())
                ? restaurantId.trim()
                : null;
        List<String> targetRestaurantIds = resolveOwnedRestaurantIds(ownerId, normalizedRestaurantId);
        if (targetRestaurantIds.isEmpty()) {
            return new RestaurantOrderSummaryResponse(
                    normalizedRestaurantId, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ZERO_AMOUNT, pricingProperties.getCurrency()
            );
        }

        List<Order> summaries = orderRepository.findOrderSummariesForRestaurants(targetRestaurantIds);
        long total = 0;
        long incoming = 0;
        long accepted = 0;
        long preparing = 0;
        long ready = 0;
        long outForDelivery = 0;
        long delivered = 0;
        long rejected = 0;
        long cancelled = 0;
        BigDecimal completedRevenue = ZERO_AMOUNT;

        for (Order entry : summaries) {
            if (entry == null || entry.getOrderStatus() == null) {
                continue;
            }
            total++;
            switch (entry.getOrderStatus()) {
                case PLACED -> incoming++;
                case CONFIRMED -> accepted++;
                case PREPARING -> preparing++;
                case READY_FOR_PICKUP -> ready++;
                case OUT_FOR_DELIVERY -> outForDelivery++;
                case DELIVERED -> {
                    delivered++;
                    BigDecimal orderTotal = entry.getGrandTotal() != null ? entry.getGrandTotal() : ZERO_AMOUNT;
                    BigDecimal refunded = entry.getRefundedAmount() != null ? entry.getRefundedAmount() : ZERO_AMOUNT;
                    BigDecimal netOrderRevenue = orderTotal.subtract(refunded).max(ZERO_AMOUNT);
                    completedRevenue = completedRevenue.add(netOrderRevenue);
                }
                case REJECTED -> rejected++;
                case CANCELLED -> cancelled++;
            }
        }

        long activeCount = incoming + accepted + preparing + ready + outForDelivery;
        return new RestaurantOrderSummaryResponse(
                normalizedRestaurantId,
                total,
                incoming,
                accepted,
                preparing,
                ready,
                outForDelivery,
                activeCount,
                delivered,
                rejected,
                cancelled,
                completedRevenue.setScale(2, RoundingMode.HALF_UP),
                pricingProperties.getCurrency()
        );
    }

    @Override
    public OrderResponse getRestaurantOrderById(String ownerId, String orderId) {
        Order order = requireRestaurantOwnedOrder(ownerId, orderId);
        return OrderResponse.from(order);
    }

    @Override
    public OrderResponse acceptOrder(String ownerId, String orderId, AcceptOrderRequest request) {
        Order order = requireRestaurantOwnedOrder(ownerId, orderId);
        OrderStatus currentStatus = order.getOrderStatus();
        if (currentStatus == OrderStatus.CONFIRMED) {
            throw new ResourceConflictException("Order has already been accepted.");
        }
        if (!isRestaurantTransitionAllowed(currentStatus, OrderStatus.CONFIRMED)) {
            throw new ResourceConflictException(
                    "Invalid order status transition from " + currentStatus + " to CONFIRMED."
            );
        }

        String note = (request != null && request.note() != null && !request.note().isBlank())
                ? request.note().trim()
                : "Accepted by restaurant";

        order.applyStatusTransition(OrderStatus.CONFIRMED, ownerId, Role.RESTAURANT, Instant.now(), note);
        Order updated = saveOrderWithConflictHandling(order);
        return OrderResponse.from(updated);
    }

    @Override
    public OrderResponse rejectOrder(String ownerId, String orderId, RejectOrderRequest request) {
        String reason = validateMeaningfulRejectionReason(request != null ? request.reason() : null);
        Order order = requireRestaurantOwnedOrder(ownerId, orderId);
        OrderStatus currentStatus = order.getOrderStatus();

        if (currentStatus == OrderStatus.REJECTED) {
            throw new ResourceConflictException("Order has already been rejected.");
        }
        if (!isRestaurantTransitionAllowed(currentStatus, OrderStatus.REJECTED)) {
            throw new ResourceConflictException(
                    "Invalid order status transition from " + currentStatus + " to REJECTED."
            );
        }

        if (order.isPaidOrRefunded()
                && order.getPaymentStatus() != PaymentStatus.REFUNDED
                && paymentServiceProvider != null) {
            paymentServiceProvider.ifAvailable(
                    svc -> svc.initiateOrderRejectionRefund(ownerId, order.getId(), reason)
            );
        }

        Order freshOrder = requireRestaurantOwnedOrder(ownerId, orderId);
        if (!isRestaurantTransitionAllowed(freshOrder.getOrderStatus(), OrderStatus.REJECTED)) {
            throw new ResourceConflictException(
                    "Invalid order status transition from " + freshOrder.getOrderStatus() + " to REJECTED."
            );
        }

        freshOrder.applyStatusTransition(OrderStatus.REJECTED, ownerId, Role.RESTAURANT, Instant.now(), reason);
        Order updated = saveOrderWithConflictHandling(freshOrder);

        if (deliveryAssignmentServiceProvider != null) {
            deliveryAssignmentServiceProvider.ifAvailable(
                    svc -> svc.cancelActiveAssignmentForOrder(updated.getId(), ownerId, Role.RESTAURANT, reason)
            );
        }
        return OrderResponse.from(updated);
    }

    @Override
    public OrderResponse updateOrderStatus(String ownerId, String orderId, UpdateOrderStatusRequest request) {
        if (request == null || request.status() == null) {
            throw new InvalidRequestException("Target order status is required.");
        }

        OrderStatus targetStatus = request.status();
        if (targetStatus == OrderStatus.REJECTED) {
            return rejectOrder(ownerId, orderId, new RejectOrderRequest(request.note()));
        }

        Order order = requireRestaurantOwnedOrder(ownerId, orderId);
        OrderStatus currentStatus = order.getOrderStatus();

        if (targetStatus == OrderStatus.OUT_FOR_DELIVERY || targetStatus == OrderStatus.DELIVERED) {
            if (isSystemDeliveryTransitionAllowed(currentStatus, targetStatus)) {
                throw new ForbiddenOperationException(
                        "Restaurant owners cannot mark orders as " + targetStatus
                                + "; assigned delivery partners update pickup and delivery stages."
                );
            }
            throw new ResourceConflictException(
                    "Invalid order status transition from " + currentStatus + " to " + targetStatus + "."
            );
        }

        if (currentStatus == targetStatus) {
            throw new ResourceConflictException("Order is already in status " + currentStatus + ".");
        }

        if (!isRestaurantTransitionAllowed(currentStatus, targetStatus)) {
            throw new ResourceConflictException(
                    "Invalid order status transition from " + currentStatus + " to " + targetStatus + "."
            );
        }

        String note = (request.note() != null && !request.note().isBlank())
                ? request.note().trim()
                : "Updated to " + targetStatus + " by restaurant";

        order.applyStatusTransition(targetStatus, ownerId, Role.RESTAURANT, Instant.now(), note);
        Order updated = saveOrderWithConflictHandling(order);
        if (deliveryAssignmentServiceProvider != null && targetStatus == OrderStatus.READY_FOR_PICKUP) {
            deliveryAssignmentServiceProvider.ifAvailable(svc -> svc.tryAutoAssignOnOrderReady(updated));
        }
        return OrderResponse.from(updated);
    }

    @Override
    public OrderResponse synchronizeDeliveryStatusTransition(
            String orderId,
            OrderStatus targetStatus,
            String changedByUserId,
            Role changedByRole,
            Instant timestamp,
            String note
    ) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        if (!isSystemDeliveryTransitionAllowed(order.getOrderStatus(), targetStatus)) {
            throw new ResourceConflictException(
                    "Invalid order status transition from " + order.getOrderStatus() + " to " + targetStatus + "."
            );
        }
        order.applyStatusTransition(targetStatus, changedByUserId, changedByRole, timestamp, note);
        Order updated = saveOrderWithConflictHandling(order);
        return OrderResponse.from(updated);
    }

    @Override
    public PagedResponse<OrderResponse> getAdminOrders(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderNumberPrefix,
            int page,
            int size
    ) {
        if (restaurantId != null && !restaurantId.isBlank()) {
            ObjectIdValidator.validate(restaurantId, "restaurant");
        }
        if (customerId != null && !customerId.isBlank()) {
            ObjectIdValidator.validate(customerId, "customer");
        }

        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        List<String> trieMatches = resolveOrderNumberPrefixIds(orderNumberPrefix);
        Page<Order> result = orderRepository.findOrdersForAdmin(
                status, restaurantId, customerId, orderNumberPrefix, trieMatches, pageable
        );
        return PagedResponse.from(result.map(OrderResponse::from));
    }

    @Override
    public OrderResponse getAdminOrderById(String orderId) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        return OrderResponse.from(order);
    }

    private Order requireCustomerOwnedOrder(String customerId, String orderId) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        if (!order.isOwnedByCustomer(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to access this order.");
        }
        return order;
    }

    private Order requireRestaurantOwnedOrder(String ownerId, String orderId) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        Restaurant restaurant = restaurantRepository.findById(order.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant associated with this order was not found."));
        if (!restaurant.isOwnedBy(ownerId)) {
            throw new ForbiddenOperationException("You do not have permission to manage orders for this restaurant.");
        }
        return order;
    }

    private BigDecimal computeDeliveryFee(BigDecimal itemTotal) {
        if (itemTotal.compareTo(pricingProperties.getFreeDeliveryThreshold()) >= 0) {
            return ZERO_AMOUNT;
        }
        return pricingProperties.getDeliveryFee().setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal computeTaxAmount(BigDecimal itemTotal) {
        return itemTotal.multiply(pricingProperties.getTaxRate()).setScale(2, RoundingMode.HALF_UP);
    }

    private List<String> resolveOrderNumberPrefixIds(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return List.of();
        }
        return orderNumberTrieIndex.searchOrderIdsByPrefix(prefix.trim(), 200, orderRepository);
    }

    private void compensateFailedCartClear(Order savedOrder) {
        try {
            if (savedOrder.getId() != null) {
                orderNumberTrieIndex.removeOrder(savedOrder.getId());
            }
            orderRepository.delete(savedOrder);
        } catch (RuntimeException cleanupEx) {
            log.warn("Failed compensating cleanup for order={}", savedOrder.getOrderNumber());
        }
    }

    private Order saveOrderWithConflictHandling(Order order) {
        try {
            return orderRepository.save(order);
        } catch (OptimisticLockingFailureException ex) {
            throw new ResourceConflictException(
                    "Order was modified concurrently by another request. Please refresh and retry."
            );
        }
    }

    private String generateUniqueOrderNumber(Instant timestamp) {
        String datePart = ORDER_DATE_FORMATTER.format(timestamp);
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder suffix = new StringBuilder(6);
            for (int i = 0; i < 6; i++) {
                suffix.append(ORDER_NUMBER_ALPHABET.charAt(SECURE_RANDOM.nextInt(ORDER_NUMBER_ALPHABET.length())));
            }
            String candidate = "CR-" + datePart + "-" + suffix;
            if (orderRepository.findByOrderNumber(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "CR-" + datePart + "-" + Long.toUnsignedString(SECURE_RANDOM.nextLong(), 36).toUpperCase();
    }

    private static DeliveryAddress toAddressSnapshot(DeliveryAddressRequest dto) {
        return DeliveryAddress.snapshot(
                dto.recipientName(),
                dto.contactPhone(),
                dto.addressLine1(),
                dto.addressLine2(),
                dto.locality(),
                dto.city(),
                dto.state(),
                dto.postalCode(),
                dto.country()
        );
    }

    private static String buildScopedIdempotencyKey(String customerId, String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        return customerId + ":" + rawKey.trim();
    }

    private static CustomHashMap<String, FoodItem> indexFoodItemsById(List<FoodItem> items) {
        CustomHashMap<String, FoodItem> index = new CustomHashMap<>(Math.max(16, items.size() * 2));
        for (FoodItem item : items) {
            if (item != null && item.getId() != null) {
                index.put(item.getId(), item);
            }
        }
        return index;
    }

    private static CustomHashMap<String, Menu> indexMenusById(List<Menu> menus) {
        CustomHashMap<String, Menu> index = new CustomHashMap<>(Math.max(8, menus.size() * 2));
        for (Menu menu : menus) {
            if (menu != null && menu.getId() != null) {
                index.put(menu.getId(), menu);
            }
        }
        return index;
    }

    private List<String> resolveOwnedRestaurantIds(String ownerId, String restaurantId) {
        if (restaurantId != null && !restaurantId.isBlank()) {
            ObjectIdValidator.validate(restaurantId, "restaurant");
            Restaurant restaurant = restaurantRepository.findById(restaurantId.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
            if (!restaurant.isOwnedBy(ownerId)) {
                throw new ForbiddenOperationException("You do not have permission to view orders for this restaurant.");
            }
            return List.of(restaurant.getId());
        }
        Pageable ownerPage = PaginationValidator.toPageable(0, 50, Sort.by("createdAt"));
        return restaurantRepository.findByOwnerIdAndActiveTrue(ownerId, ownerPage)
                .getContent()
                .stream()
                .map(Restaurant::getId)
                .toList();
    }

    private static Collection<OrderStatus> resolveRestaurantFilterGroup(String group) {
        if (group == null || group.isBlank()) {
            return null;
        }
        return switch (group.trim().toUpperCase(Locale.ROOT)) {
            case "ALL" -> null;
            case "INCOMING" -> EnumSet.of(OrderStatus.PLACED);
            case "ACTIVE" -> EnumSet.of(
                    OrderStatus.PLACED,
                    OrderStatus.CONFIRMED,
                    OrderStatus.PREPARING,
                    OrderStatus.READY_FOR_PICKUP,
                    OrderStatus.OUT_FOR_DELIVERY
            );
            case "COMPLETED" -> EnumSet.of(OrderStatus.DELIVERED);
            case "REJECTED" -> EnumSet.of(OrderStatus.REJECTED);
            case "CANCELLED" -> EnumSet.of(OrderStatus.CANCELLED);
            default -> throw new InvalidRequestException(
                    "Unsupported order filter group '" + group.trim()
                            + "'. Allowed values: ALL, INCOMING, ACTIVE, COMPLETED, REJECTED, CANCELLED."
            );
        };
    }

    private static String validateMeaningfulRejectionReason(String rawReason) {
        if (rawReason == null || rawReason.isBlank()) {
            throw new InvalidRequestException("A meaningful rejection reason is required.");
        }
        String trimmed = rawReason.trim();
        if (trimmed.length() < MIN_REJECTION_REASON_LENGTH || trimmed.length() > MAX_REJECTION_REASON_LENGTH) {
            throw new InvalidRequestException(
                    "Rejection reason must be between " + MIN_REJECTION_REASON_LENGTH
                            + " and " + MAX_REJECTION_REASON_LENGTH + " characters."
            );
        }
        return trimmed;
    }

    public static boolean isTransitionAllowed(OrderStatus current, OrderStatus target) {
        return isRestaurantTransitionAllowed(current, target)
                || isSystemDeliveryTransitionAllowed(current, target);
    }

    public static boolean isRestaurantTransitionAllowed(OrderStatus current, OrderStatus target) {
        if (current == null || target == null) {
            return false;
        }
        Set<OrderStatus> allowed = ALLOWED_RESTAURANT_TRANSITIONS.get(current);
        return allowed != null && allowed.contains(target);
    }

    public static boolean isSystemDeliveryTransitionAllowed(OrderStatus current, OrderStatus target) {
        if (current == null || target == null) {
            return false;
        }
        Set<OrderStatus> allowed = ALLOWED_SYSTEM_DELIVERY_TRANSITIONS.get(current);
        return allowed != null && allowed.contains(target);
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildRestaurantTransitionTable() {
        Map<OrderStatus, Set<OrderStatus>> table = new EnumMap<>(OrderStatus.class);
        table.put(OrderStatus.PLACED, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.REJECTED));
        table.put(OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.PREPARING, OrderStatus.REJECTED));
        table.put(OrderStatus.PREPARING, EnumSet.of(OrderStatus.READY_FOR_PICKUP));
        table.put(OrderStatus.READY_FOR_PICKUP, EnumSet.noneOf(OrderStatus.class));
        table.put(OrderStatus.OUT_FOR_DELIVERY, EnumSet.noneOf(OrderStatus.class));
        table.put(OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class));
        table.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        table.put(OrderStatus.REJECTED, EnumSet.noneOf(OrderStatus.class));
        return table;
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildSystemDeliveryTransitionTable() {
        Map<OrderStatus, Set<OrderStatus>> table = new EnumMap<>(OrderStatus.class);
        table.put(OrderStatus.READY_FOR_PICKUP, EnumSet.of(OrderStatus.OUT_FOR_DELIVERY));
        table.put(OrderStatus.OUT_FOR_DELIVERY, EnumSet.of(OrderStatus.DELIVERED));
        return table;
    }
}
