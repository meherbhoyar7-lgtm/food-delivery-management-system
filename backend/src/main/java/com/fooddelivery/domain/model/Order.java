package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Persistent food delivery order stored in the {@code orders} MongoDB collection.
 * Preserves immutable snapshots of items, prices, fees, delivery address, and status audit history.
 */
@Document(collection = "orders")
@CompoundIndex(name = "idx_orders_customer_created", def = "{'customerId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_orders_customer_status_created", def = "{'customerId': 1, 'orderStatus': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_orders_restaurant_status_created", def = "{'restaurantId': 1, 'orderStatus': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_orders_status_created", def = "{'orderStatus': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_orders_created", def = "{'createdAt': -1}")
public class Order extends BaseDocument {

    @Indexed(unique = true)
    private String orderNumber;

    @Indexed
    private String customerId;

    @Indexed
    private String restaurantId;

    private String restaurantName;

    @Indexed(unique = true, sparse = true)
    private String checkoutIdempotencyKey;

    private List<OrderItem> items = new ArrayList<>();

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal itemTotal;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal deliveryFee;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal taxAmount;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal grandTotal;

    private String currency;

    private DeliveryAddress deliveryAddress;

    private String customerNotes;

    private PaymentStatus paymentStatus;

    private String activePaymentId;

    private String razorpayPaymentId;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal refundedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private Instant lastPaymentUpdatedAt;

    private OrderStatus orderStatus;

    private List<OrderStatusHistoryEntry> statusHistory = new ArrayList<>();

    @Version
    private Long version;

    protected Order() {
    }

    private Order(
            String orderNumber,
            String customerId,
            String restaurantId,
            String restaurantName,
            String checkoutIdempotencyKey,
            List<OrderItem> items,
            BigDecimal itemTotal,
            BigDecimal deliveryFee,
            BigDecimal taxAmount,
            BigDecimal grandTotal,
            String currency,
            DeliveryAddress deliveryAddress,
            String customerNotes,
            PaymentStatus paymentStatus,
            Instant placedAt
    ) {
        this.orderNumber = Objects.requireNonNull(orderNumber, "orderNumber must not be null");
        this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId must not be null");
        this.restaurantName = Objects.requireNonNull(restaurantName, "restaurantName must not be null").trim();
        this.checkoutIdempotencyKey = (checkoutIdempotencyKey != null && !checkoutIdempotencyKey.isBlank())
                ? checkoutIdempotencyKey.trim()
                : null;
        this.items = new ArrayList<>(Objects.requireNonNull(items, "items must not be null"));
        this.itemTotal = Objects.requireNonNull(itemTotal, "itemTotal must not be null").setScale(2, RoundingMode.HALF_UP);
        this.deliveryFee = Objects.requireNonNull(deliveryFee, "deliveryFee must not be null").setScale(2, RoundingMode.HALF_UP);
        this.taxAmount = Objects.requireNonNull(taxAmount, "taxAmount must not be null").setScale(2, RoundingMode.HALF_UP);
        this.grandTotal = Objects.requireNonNull(grandTotal, "grandTotal must not be null").setScale(2, RoundingMode.HALF_UP);
        this.currency = Objects.requireNonNull(currency, "currency must not be null");
        this.deliveryAddress = Objects.requireNonNull(deliveryAddress, "deliveryAddress must not be null");
        this.customerNotes = customerNotes != null ? customerNotes.trim() : "";
        this.paymentStatus = Objects.requireNonNull(paymentStatus, "paymentStatus must not be null");
        this.refundedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.orderStatus = OrderStatus.PLACED;
        this.statusHistory = new ArrayList<>();
        this.statusHistory.add(OrderStatusHistoryEntry.of(
                null,
                OrderStatus.PLACED,
                customerId,
                Role.CUSTOMER,
                Objects.requireNonNull(placedAt, "placedAt must not be null"),
                "Order placed"
        ));
    }

    public static Order place(
            String orderNumber,
            String customerId,
            String restaurantId,
            String restaurantName,
            String checkoutIdempotencyKey,
            List<OrderItem> items,
            BigDecimal itemTotal,
            BigDecimal deliveryFee,
            BigDecimal taxAmount,
            BigDecimal grandTotal,
            String currency,
            DeliveryAddress deliveryAddress,
            String customerNotes,
            Instant placedAt
    ) {
        return new Order(
                orderNumber,
                customerId,
                restaurantId,
                restaurantName,
                checkoutIdempotencyKey,
                items,
                itemTotal,
                deliveryFee,
                taxAmount,
                grandTotal,
                currency,
                deliveryAddress,
                customerNotes,
                PaymentStatus.PENDING,
                placedAt
        );
    }

    public void applyStatusTransition(
            OrderStatus nextStatus,
            String changedByUserId,
            Role changedByRole,
            Instant changedAt,
            String note
    ) {
        OrderStatus previous = this.orderStatus;
        this.orderStatus = Objects.requireNonNull(nextStatus, "nextStatus must not be null");
        this.statusHistory.add(OrderStatusHistoryEntry.of(
                previous,
                nextStatus,
                changedByUserId,
                changedByRole,
                changedAt,
                note
        ));
    }

    public boolean isOwnedByCustomer(String candidateCustomerId) {
        return customerId != null && customerId.equals(candidateCustomerId);
    }

    public boolean isPaidOrRefunded() {
        return paymentStatus == PaymentStatus.PAID
                || paymentStatus == PaymentStatus.PARTIALLY_REFUNDED
                || paymentStatus == PaymentStatus.REFUNDED;
    }

    public boolean isEligibleForPayment() {
        return orderStatus != OrderStatus.CANCELLED
                && orderStatus != OrderStatus.REJECTED
                && orderStatus != OrderStatus.DELIVERED
                && !isPaidOrRefunded();
    }

    public void recordPaymentCapture(String paymentId, String razorpayPaymentId, Instant at) {
        this.activePaymentId = paymentId;
        this.razorpayPaymentId = razorpayPaymentId;
        if (this.paymentStatus != PaymentStatus.PARTIALLY_REFUNDED
                && this.paymentStatus != PaymentStatus.REFUNDED) {
            this.paymentStatus = PaymentStatus.PAID;
        }
        this.lastPaymentUpdatedAt = Objects.requireNonNull(at, "timestamp must not be null");
    }

    public void recordPaymentFailure(String paymentId, Instant at) {
        if (!isPaidOrRefunded()) {
            this.activePaymentId = paymentId;
            this.paymentStatus = PaymentStatus.FAILED;
            this.lastPaymentUpdatedAt = Objects.requireNonNull(at, "timestamp must not be null");
        }
    }

    public void recordRefundSummary(BigDecimal confirmedRefundedAmount, Instant at) {
        BigDecimal normalized = (confirmedRefundedAmount != null ? confirmedRefundedAmount : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) < 0 || normalized.compareTo(this.grandTotal) > 0) {
            throw new IllegalArgumentException("Confirmed refunded amount is out of valid bounds");
        }
        this.refundedAmount = normalized;
        if (normalized.compareTo(this.grandTotal) >= 0) {
            this.paymentStatus = PaymentStatus.REFUNDED;
        } else if (normalized.compareTo(BigDecimal.ZERO) > 0) {
            this.paymentStatus = PaymentStatus.PARTIALLY_REFUNDED;
        } else if (this.paymentStatus == PaymentStatus.PARTIALLY_REFUNDED
                || this.paymentStatus == PaymentStatus.REFUNDED) {
            this.paymentStatus = PaymentStatus.PAID;
        }
        this.lastPaymentUpdatedAt = Objects.requireNonNull(at, "timestamp must not be null");
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getCheckoutIdempotencyKey() {
        return checkoutIdempotencyKey;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getItemTotal() {
        return itemTotal;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
    }

    public String getCurrency() {
        return currency;
    }

    public DeliveryAddress getDeliveryAddress() {
        return deliveryAddress;
    }

    public String getCustomerNotes() {
        return customerNotes;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public String getActivePaymentId() {
        return activePaymentId;
    }

    public String getRazorpayPaymentId() {
        return razorpayPaymentId;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount != null ? refundedAmount : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public Instant getLastPaymentUpdatedAt() {
        return lastPaymentUpdatedAt;
    }

    public OrderStatus getOrderStatus() {
        return orderStatus;
    }

    public List<OrderStatusHistoryEntry> getStatusHistory() {
        return Collections.unmodifiableList(statusHistory);
    }

    public Long getVersion() {
        return version;
    }
}
