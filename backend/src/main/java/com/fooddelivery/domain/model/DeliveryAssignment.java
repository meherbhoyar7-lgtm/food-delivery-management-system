package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.exception.ResourceConflictException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent delivery dispatch and lifecycle record in {@code delivery_assignments}.
 * Uses partial unique indexes to guarantee at most one active assignment per order and per partner.
 */
@Document(collection = "delivery_assignments")
@CompoundIndex(
        name = "uniq_active_assignment_per_order",
        def = "{'orderId': 1}",
        unique = true,
        partialFilter = "{'active': true}"
)
@CompoundIndex(
        name = "uniq_active_assignment_per_partner",
        def = "{'deliveryPartnerId': 1}",
        unique = true,
        partialFilter = "{'deliveryPartnerId': {'$type': 'string'}, 'active': true}"
)
@CompoundIndex(
        name = "idx_assignments_partner_status_created",
        def = "{'deliveryPartnerId': 1, 'status': 1, 'createdAt': -1}"
)
@CompoundIndex(
        name = "idx_assignments_restaurant_created",
        def = "{'restaurantId': 1, 'createdAt': -1}"
)
@CompoundIndex(
        name = "idx_assignments_status_created",
        def = "{'status': 1, 'createdAt': 1}"
)
public class DeliveryAssignment extends BaseDocument {

    private static final Map<DeliveryAssignmentStatus, Set<DeliveryAssignmentStatus>> ALLOWED_TRANSITIONS =
            buildTransitionTable();

    @Indexed
    private String orderId;

    private String orderNumber;

    @Indexed
    private String restaurantId;

    @Indexed
    private String customerId;

    @Indexed(sparse = true)
    private String deliveryPartnerId;

    @Indexed(sparse = true)
    private String deliveryPartnerUserId;

    private DeliveryAssignmentStatus status;

    private boolean active;

    private Instant assignedAt;

    private Instant acceptedAt;

    private Instant pickedUpAt;

    private Instant deliveredAt;

    private String rejectionReason;

    private List<DeliveryStatusHistoryEntry> assignmentHistory = new ArrayList<>();

    @Version
    private Long version;

    protected DeliveryAssignment() {
    }

    private DeliveryAssignment(
            String orderId,
            String orderNumber,
            String restaurantId,
            String customerId,
            String deliveryPartnerId,
            String deliveryPartnerUserId,
            DeliveryAssignmentStatus initialStatus,
            String actorUserId,
            Role actorRole,
            Instant now,
            String note
    ) {
        this.orderId = Objects.requireNonNull(orderId, "orderId must not be null");
        this.orderNumber = Objects.requireNonNull(orderNumber, "orderNumber must not be null");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId must not be null");
        this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
        this.deliveryPartnerId = deliveryPartnerId;
        this.deliveryPartnerUserId = deliveryPartnerUserId;
        this.status = Objects.requireNonNull(initialStatus, "initialStatus must not be null");
        this.active = initialStatus.isActiveOpenState();
        if (initialStatus == DeliveryAssignmentStatus.ASSIGNED) {
            this.assignedAt = now;
        }
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                null,
                initialStatus,
                actorUserId,
                actorRole,
                now,
                note
        ));
    }

    public static DeliveryAssignment createAssigned(
            Order order,
            DeliveryPartner partner,
            String actorUserId,
            Role actorRole,
            Instant now,
            String note
    ) {
        return new DeliveryAssignment(
                order.getId(),
                order.getOrderNumber(),
                order.getRestaurantId(),
                order.getCustomerId(),
                Objects.requireNonNull(partner.getId(), "partner.id must not be null"),
                Objects.requireNonNull(partner.getUserId(), "partner.userId must not be null"),
                DeliveryAssignmentStatus.ASSIGNED,
                actorUserId,
                actorRole,
                now,
                note
        );
    }

    public static DeliveryAssignment createPendingUnassigned(
            Order order,
            String actorUserId,
            Role actorRole,
            Instant now,
            String note
    ) {
        return new DeliveryAssignment(
                order.getId(),
                order.getOrderNumber(),
                order.getRestaurantId(),
                order.getCustomerId(),
                null,
                null,
                DeliveryAssignmentStatus.PENDING_ASSIGNMENT,
                actorUserId,
                actorRole,
                now,
                note
        );
    }

    public void assignPartnerFromPendingOrReassign(
            DeliveryPartner newPartner,
            String actorUserId,
            Role actorRole,
            Instant now,
            String note
    ) {
        assertTransitionAllowed(DeliveryAssignmentStatus.ASSIGNED);
        DeliveryAssignmentStatus prev = this.status;
        this.deliveryPartnerId = Objects.requireNonNull(newPartner.getId(), "newPartner.id must not be null");
        this.deliveryPartnerUserId = Objects.requireNonNull(newPartner.getUserId(), "newPartner.userId must not be null");
        this.status = DeliveryAssignmentStatus.ASSIGNED;
        this.active = true;
        this.assignedAt = now;
        this.acceptedAt = null;
        this.rejectionReason = null;
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                prev,
                DeliveryAssignmentStatus.ASSIGNED,
                actorUserId,
                actorRole,
                now,
                note
        ));
    }

    public void accept(String partnerUserId, Instant now) {
        assertTransitionAllowed(DeliveryAssignmentStatus.ACCEPTED);
        DeliveryAssignmentStatus prev = this.status;
        this.status = DeliveryAssignmentStatus.ACCEPTED;
        this.active = true;
        this.acceptedAt = now;
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                prev,
                DeliveryAssignmentStatus.ACCEPTED,
                partnerUserId,
                Role.DELIVERY_PARTNER,
                now,
                "Assignment accepted by delivery partner"
        ));
    }

    public void reject(String partnerUserId, String reason, Instant now) {
        assertTransitionAllowed(DeliveryAssignmentStatus.REJECTED);
        DeliveryAssignmentStatus prev = this.status;
        this.status = DeliveryAssignmentStatus.REJECTED;
        this.active = false;
        this.rejectionReason = reason != null ? reason.trim() : "Rejected by delivery partner";
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                prev,
                DeliveryAssignmentStatus.REJECTED,
                partnerUserId,
                Role.DELIVERY_PARTNER,
                now,
                this.rejectionReason
        ));
    }

    public void markPickedUp(String partnerUserId, Instant now) {
        assertTransitionAllowed(DeliveryAssignmentStatus.PICKED_UP);
        DeliveryAssignmentStatus prev = this.status;
        this.status = DeliveryAssignmentStatus.PICKED_UP;
        this.active = true;
        this.pickedUpAt = now;
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                prev,
                DeliveryAssignmentStatus.PICKED_UP,
                partnerUserId,
                Role.DELIVERY_PARTNER,
                now,
                "Order picked up from restaurant"
        ));
    }

    public void markDelivered(String partnerUserId, Instant now) {
        assertTransitionAllowed(DeliveryAssignmentStatus.DELIVERED);
        DeliveryAssignmentStatus prev = this.status;
        this.status = DeliveryAssignmentStatus.DELIVERED;
        this.active = false;
        this.deliveredAt = now;
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                prev,
                DeliveryAssignmentStatus.DELIVERED,
                partnerUserId,
                Role.DELIVERY_PARTNER,
                now,
                "Order delivered to customer"
        ));
    }

    public void cancel(String actorUserId, Role actorRole, Instant now, String note) {
        assertTransitionAllowed(DeliveryAssignmentStatus.CANCELLED);
        DeliveryAssignmentStatus prev = this.status;
        this.status = DeliveryAssignmentStatus.CANCELLED;
        this.active = false;
        this.assignmentHistory.add(DeliveryStatusHistoryEntry.of(
                prev,
                DeliveryAssignmentStatus.CANCELLED,
                actorUserId,
                actorRole,
                now,
                note
        ));
    }

    public boolean isAssignedToUser(String userId) {
        return deliveryPartnerUserId != null && deliveryPartnerUserId.equals(userId);
    }

    public boolean isAssignedToPartner(String partnerId) {
        return deliveryPartnerId != null && deliveryPartnerId.equals(partnerId);
    }

    private void assertTransitionAllowed(DeliveryAssignmentStatus target) {
        Set<DeliveryAssignmentStatus> allowed = ALLOWED_TRANSITIONS.get(this.status);
        if (allowed == null || !allowed.contains(target)) {
            throw new ResourceConflictException(
                    "Invalid delivery assignment transition from " + this.status + " to " + target + "."
            );
        }
    }

    private static Map<DeliveryAssignmentStatus, Set<DeliveryAssignmentStatus>> buildTransitionTable() {
        Map<DeliveryAssignmentStatus, Set<DeliveryAssignmentStatus>> table =
                new EnumMap<>(DeliveryAssignmentStatus.class);
        table.put(DeliveryAssignmentStatus.PENDING_ASSIGNMENT, EnumSet.of(
                DeliveryAssignmentStatus.ASSIGNED,
                DeliveryAssignmentStatus.CANCELLED,
                DeliveryAssignmentStatus.EXPIRED
        ));
        table.put(DeliveryAssignmentStatus.ASSIGNED, EnumSet.of(
                DeliveryAssignmentStatus.ACCEPTED,
                DeliveryAssignmentStatus.REJECTED,
                DeliveryAssignmentStatus.ASSIGNED,
                DeliveryAssignmentStatus.CANCELLED,
                DeliveryAssignmentStatus.EXPIRED
        ));
        table.put(DeliveryAssignmentStatus.ACCEPTED, EnumSet.of(
                DeliveryAssignmentStatus.PICKED_UP,
                DeliveryAssignmentStatus.REJECTED,
                DeliveryAssignmentStatus.ASSIGNED,
                DeliveryAssignmentStatus.CANCELLED,
                DeliveryAssignmentStatus.EXPIRED
        ));
        table.put(DeliveryAssignmentStatus.PICKED_UP, EnumSet.of(
                DeliveryAssignmentStatus.DELIVERED,
                DeliveryAssignmentStatus.CANCELLED
        ));
        table.put(DeliveryAssignmentStatus.REJECTED, EnumSet.noneOf(DeliveryAssignmentStatus.class));
        table.put(DeliveryAssignmentStatus.DELIVERED, EnumSet.noneOf(DeliveryAssignmentStatus.class));
        table.put(DeliveryAssignmentStatus.CANCELLED, EnumSet.noneOf(DeliveryAssignmentStatus.class));
        table.put(DeliveryAssignmentStatus.EXPIRED, EnumSet.noneOf(DeliveryAssignmentStatus.class));
        return table;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getDeliveryPartnerId() {
        return deliveryPartnerId;
    }

    public String getDeliveryPartnerUserId() {
        return deliveryPartnerUserId;
    }

    public DeliveryAssignmentStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public Instant getPickedUpAt() {
        return pickedUpAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public List<DeliveryStatusHistoryEntry> getAssignmentHistory() {
        return Collections.unmodifiableList(assignmentHistory);
    }

    public Long getVersion() {
        return version;
    }
}
