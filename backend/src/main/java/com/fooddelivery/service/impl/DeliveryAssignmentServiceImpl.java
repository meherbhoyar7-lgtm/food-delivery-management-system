package com.fooddelivery.service.impl;

import com.fooddelivery.config.DeliveryProperties;
import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryEventType;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dsa.heap.CustomMinHeap;
import com.fooddelivery.dsa.map.CustomHashMap;
import com.fooddelivery.dto.request.ManualDeliveryAssignmentRequest;
import com.fooddelivery.dto.request.ReassignDeliveryRequest;
import com.fooddelivery.dto.request.RejectDeliveryAssignmentRequest;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.OrderDeliveryTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.event.DeliveryLifecycleEvent;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Coordinates delivery dispatch using {@link CustomMinHeap} least-recently-assigned partner ordering,
 * atomic MongoDB partner reservation, compensated rollback safety, strict pickup/delivery state machine
 * enforcement, and post-persistence lifecycle events.
 */
@Service
public class DeliveryAssignmentServiceImpl implements DeliveryAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryAssignmentServiceImpl.class);

    private final DeliveryAssignmentRepository assignmentRepository;
    private final DeliveryPartnerRepository partnerRepository;
    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;
    private final OrderService orderService;
    private final DeliveryProperties deliveryProperties;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectProvider<AdminAuditService> auditServiceProvider;

    public DeliveryAssignmentServiceImpl(
            DeliveryAssignmentRepository assignmentRepository,
            DeliveryPartnerRepository partnerRepository,
            OrderRepository orderRepository,
            RestaurantRepository restaurantRepository,
            UserRepository userRepository,
            OrderService orderService,
            DeliveryProperties deliveryProperties,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                assignmentRepository,
                partnerRepository,
                orderRepository,
                restaurantRepository,
                userRepository,
                orderService,
                deliveryProperties,
                eventPublisher,
                null
        );
    }

    @Autowired
    public DeliveryAssignmentServiceImpl(
            DeliveryAssignmentRepository assignmentRepository,
            DeliveryPartnerRepository partnerRepository,
            OrderRepository orderRepository,
            RestaurantRepository restaurantRepository,
            UserRepository userRepository,
            OrderService orderService,
            DeliveryProperties deliveryProperties,
            ApplicationEventPublisher eventPublisher,
            ObjectProvider<AdminAuditService> auditServiceProvider
    ) {
        this.assignmentRepository = assignmentRepository;
        this.partnerRepository = partnerRepository;
        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.userRepository = userRepository;
        this.orderService = orderService;
        this.deliveryProperties = deliveryProperties;
        this.eventPublisher = eventPublisher;
        this.auditServiceProvider = auditServiceProvider;
    }

    @Override
    public Optional<DeliveryAssignmentResponse> tryAutoAssignOnOrderReady(Order order) {
        if (order == null
                || order.getId() == null
                || order.getOrderStatus() != OrderStatus.READY_FOR_PICKUP
                || !deliveryProperties.isAutoAssignOnReady()) {
            return Optional.empty();
        }

        if (deliveryProperties.isRequirePrepayment() && !order.isPaidOrRefunded()) {
            log.info("Deferring auto-assignment for unpaid orderId={} due to prepayment policy", order.getId());
            return Optional.empty();
        }

        Optional<DeliveryAssignment> existingActive = assignmentRepository.findFirstByOrderIdAndActiveTrue(order.getId());
        if (existingActive.isPresent() && existingActive.get().getStatus() != DeliveryAssignmentStatus.PENDING_ASSIGNMENT) {
            return Optional.of(DeliveryAssignmentResponse.from(existingActive.get()));
        }

        Instant now = Instant.now();
        Optional<DeliveryPartner> reservedOpt = selectAndReserveLeastRecentlyAssigned(order.getId(), null, now);

        if (reservedOpt.isPresent()) {
            DeliveryPartner partner = reservedOpt.get();
            DeliveryAssignment target = existingActive.orElse(null);
            DeliveryAssignment saved;
            try {
                if (target != null) {
                    target.assignPartnerFromPendingOrReassign(
                            partner, "SYSTEM", Role.ADMIN, now, "Automatically assigned available delivery partner"
                    );
                    saved = assignmentRepository.save(target);
                } else {
                    saved = assignmentRepository.save(DeliveryAssignment.createAssigned(
                            order, partner, "SYSTEM", Role.ADMIN, now,
                            "Automatically assigned least-recently-assigned available partner"
                    ));
                }
            } catch (DuplicateKeyException ex) {
                releasePartnerQuietly(partner.getId(), order.getId(), now, false);
                return assignmentRepository.findFirstByOrderIdAndActiveTrue(order.getId())
                        .map(DeliveryAssignmentResponse::from);
            } catch (RuntimeException ex) {
                releasePartnerQuietly(partner.getId(), order.getId(), now, false);
                throw ex;
            }

            publishEvent(DeliveryEventType.PARTNER_ASSIGNED, saved, partner.getId(),
                    "Assigned partner " + partner.getId(), now);
            return Optional.of(DeliveryAssignmentResponse.from(saved));
        }

        // No eligible partner available: persist pending unassigned record cleanly while preserving READY_FOR_PICKUP
        if (existingActive.isEmpty()) {
            try {
                DeliveryAssignment pending = assignmentRepository.save(DeliveryAssignment.createPendingUnassigned(
                        order, "SYSTEM", Role.ADMIN, now, "No eligible delivery partner available; queued for retry"
                ));
                publishEvent(DeliveryEventType.NO_PARTNER_AVAILABLE, pending, null,
                        "No eligible delivery partner currently available", now);
                return Optional.of(DeliveryAssignmentResponse.from(pending));
            } catch (DuplicateKeyException ex) {
                return assignmentRepository.findFirstByOrderIdAndActiveTrue(order.getId())
                        .map(DeliveryAssignmentResponse::from);
            }
        }

        return existingActive.map(DeliveryAssignmentResponse::from);
    }

    @Override
    public int retryPendingAssignments() {
        List<DeliveryAssignment> pendingList =
                assignmentRepository.findByStatusOrderByCreatedAtAsc(DeliveryAssignmentStatus.PENDING_ASSIGNMENT);
        int assignedCount = 0;
        for (DeliveryAssignment pending : pendingList) {
            Optional<Order> maybeOrder = orderRepository.findById(pending.getOrderId());
            if (maybeOrder.isEmpty() || maybeOrder.get().getOrderStatus() != OrderStatus.READY_FOR_PICKUP) {
                continue;
            }
            Optional<DeliveryAssignmentResponse> result = tryAutoAssignOnOrderReady(maybeOrder.get());
            if (result.isPresent() && result.get().status() == DeliveryAssignmentStatus.ASSIGNED) {
                assignedCount++;
            }
        }
        return assignedCount;
    }

    @Override
    public DeliveryAssignmentResponse assignByAdmin(String adminUserId, ManualDeliveryAssignmentRequest request) {
        String targetOrderId = request != null && request.orderId() != null ? request.orderId().trim() : "";
        Map<String, String> auditMeta = new LinkedHashMap<>();
        auditMeta.put("orderId", targetOrderId);
        if (request != null && request.partnerId() != null && !request.partnerId().isBlank()) {
            auditMeta.put("requestedPartnerId", request.partnerId().trim());
        }
        try {
            DeliveryAssignmentResponse response = performAssignByAdmin(adminUserId, request);
            auditMeta.put("assignmentId", response.id());
            auditMeta.put("assignedPartnerId", response.deliveryPartnerId() != null ? response.deliveryPartnerId() : "");
            recordAudit(
                    adminUserId,
                    AdminAuditActionType.DELIVERY_PARTNER_ASSIGNED,
                    "ORDER",
                    response.orderId(),
                    true,
                    "Assigned delivery partner " + response.deliveryPartnerId() + " to order " + response.orderNumber(),
                    auditMeta
            );
            return response;
        } catch (RuntimeException ex) {
            recordAudit(
                    adminUserId,
                    AdminAuditActionType.DELIVERY_PARTNER_ASSIGNED,
                    "ORDER",
                    targetOrderId.isBlank() ? null : targetOrderId,
                    false,
                    "Manual delivery assignment failed: " + ex.getMessage(),
                    auditMeta
            );
            throw ex;
        }
    }

    private DeliveryAssignmentResponse performAssignByAdmin(String adminUserId, ManualDeliveryAssignmentRequest request) {
        ObjectIdValidator.validate(request.orderId(), "order");
        Order order = orderRepository.findById(request.orderId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));

        validateOrderEligibleForDispatch(order);

        Optional<DeliveryAssignment> existingActive =
                assignmentRepository.findFirstByOrderIdAndActiveTrue(order.getId());
        if (existingActive.isPresent()
                && existingActive.get().getStatus() != DeliveryAssignmentStatus.PENDING_ASSIGNMENT) {
            throw new ResourceConflictException("Order already has an active delivery assignment.");
        }

        Instant now = Instant.now();
        DeliveryPartner reservedPartner = reserveRequestedOrAutoPartner(
                order.getId(), request.partnerId(), null, now
        );

        String note = (request.note() != null && !request.note().isBlank())
                ? request.note().trim()
                : "Assigned by admin";

        DeliveryAssignment saved;
        try {
            if (existingActive.isPresent()) {
                DeliveryAssignment pending = existingActive.get();
                pending.assignPartnerFromPendingOrReassign(reservedPartner, adminUserId, Role.ADMIN, now, note);
                saved = assignmentRepository.save(pending);
            } else {
                saved = assignmentRepository.save(DeliveryAssignment.createAssigned(
                        order, reservedPartner, adminUserId, Role.ADMIN, now, note
                ));
            }
        } catch (DuplicateKeyException | OptimisticLockingFailureException ex) {
            releasePartnerQuietly(reservedPartner.getId(), order.getId(), now, false);
            throw new ResourceConflictException(
                    "Concurrent assignment conflict detected for this order or partner. Please retry."
            );
        } catch (RuntimeException ex) {
            releasePartnerQuietly(reservedPartner.getId(), order.getId(), now, false);
            throw ex;
        }

        publishEvent(DeliveryEventType.PARTNER_ASSIGNED, saved, reservedPartner.getId(), note, now);
        return DeliveryAssignmentResponse.from(saved);
    }

    @Override
    public DeliveryAssignmentResponse reassignByAdmin(
            String adminUserId,
            String assignmentId,
            ReassignDeliveryRequest request
    ) {
        String trimmedAssignmentId = assignmentId != null ? assignmentId.trim() : "";
        Map<String, String> auditMeta = new LinkedHashMap<>();
        auditMeta.put("assignmentId", trimmedAssignmentId);
        if (request != null && request.newPartnerId() != null && !request.newPartnerId().isBlank()) {
            auditMeta.put("requestedNewPartnerId", request.newPartnerId().trim());
        }
        try {
            DeliveryAssignmentResponse response = performReassignByAdmin(adminUserId, assignmentId, request);
            auditMeta.put("orderId", response.orderId());
            auditMeta.put("assignedPartnerId", response.deliveryPartnerId() != null ? response.deliveryPartnerId() : "");
            recordAudit(
                    adminUserId,
                    AdminAuditActionType.DELIVERY_PARTNER_REASSIGNED,
                    "DELIVERY_ASSIGNMENT",
                    response.id(),
                    true,
                    "Reassigned order " + response.orderNumber() + " to delivery partner " + response.deliveryPartnerId(),
                    auditMeta
            );
            return response;
        } catch (RuntimeException ex) {
            recordAudit(
                    adminUserId,
                    AdminAuditActionType.DELIVERY_PARTNER_REASSIGNED,
                    "DELIVERY_ASSIGNMENT",
                    trimmedAssignmentId.isBlank() ? null : trimmedAssignmentId,
                    false,
                    "Delivery reassignment failed: " + ex.getMessage(),
                    auditMeta
            );
            throw ex;
        }
    }

    private DeliveryAssignmentResponse performReassignByAdmin(
            String adminUserId,
            String assignmentId,
            ReassignDeliveryRequest request
    ) {
        ObjectIdValidator.validate(assignmentId, "delivery assignment");
        DeliveryAssignment assignment = assignmentRepository.findById(assignmentId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery assignment not found."));

        if (assignment.getStatus() == DeliveryAssignmentStatus.PICKED_UP
                || assignment.getStatus() == DeliveryAssignmentStatus.DELIVERED
                || assignment.getStatus() == DeliveryAssignmentStatus.CANCELLED) {
            throw new ResourceConflictException(
                    "Cannot reassign a delivery once it is " + assignment.getStatus() + "."
            );
        }

        if (!assignment.isActive()) {
            assignmentRepository.findFirstByOrderIdAndActiveTrue(assignment.getOrderId())
                    .ifPresent(other -> {
                        throw new ResourceConflictException("Order already has another active delivery assignment.");
                    });
        }

        Order order = orderRepository.findById(assignment.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated order not found."));
        validateOrderEligibleForDispatch(order);

        String previousPartnerId = assignment.getDeliveryPartnerId();
        if (previousPartnerId != null && request.newPartnerId() != null
                && !request.newPartnerId().isBlank()
                && previousPartnerId.equals(request.newPartnerId().trim())) {
            throw new InvalidRequestException("New delivery partner must differ from the current partner.");
        }

        Instant now = Instant.now();
        DeliveryPartner newPartner = reserveRequestedOrAutoPartner(
                order.getId(), request.newPartnerId(), previousPartnerId, now
        );

        String auditNote = "Reassigned: " + request.reason().trim();
        DeliveryAssignment saved;
        try {
            if (assignment.isActive()) {
                assignment.assignPartnerFromPendingOrReassign(newPartner, adminUserId, Role.ADMIN, now, auditNote);
                saved = assignmentRepository.save(assignment);
            } else {
                saved = assignmentRepository.save(DeliveryAssignment.createAssigned(
                        order, newPartner, adminUserId, Role.ADMIN, now,
                        "Reassigned from assignment " + assignment.getId() + ": " + request.reason().trim()
                ));
            }
        } catch (DuplicateKeyException | OptimisticLockingFailureException ex) {
            releasePartnerQuietly(newPartner.getId(), order.getId(), now, false);
            throw new ResourceConflictException("Concurrent reassignment conflict detected. Please retry.");
        } catch (RuntimeException ex) {
            releasePartnerQuietly(newPartner.getId(), order.getId(), now, false);
            throw ex;
        }

        if (previousPartnerId != null && !previousPartnerId.equals(newPartner.getId())) {
            releasePartnerQuietly(previousPartnerId, order.getId(), now, false);
            if (eventPublisher != null) {
                eventPublisher.publishEvent(new DeliveryLifecycleEvent(
                        DeliveryEventType.ASSIGNMENT_CANCELLED,
                        order.getId(),
                        order.getOrderNumber(),
                        saved.getId(),
                        previousPartnerId,
                        order.getRestaurantId(),
                        order.getCustomerId(),
                        "Order reassigned to another delivery partner",
                        now
                ));
            }
        }

        publishEvent(DeliveryEventType.PARTNER_REASSIGNED, saved, newPartner.getId(), auditNote, now);
        return DeliveryAssignmentResponse.from(saved);
    }

    @Override
    public PagedResponse<DeliveryAssignmentResponse> getRestaurantAssignments(
            String ownerId,
            String restaurantId,
            DeliveryAssignmentStatus status,
            int page,
            int size
    ) {
        List<String> targetRestaurantIds;
        if (restaurantId != null && !restaurantId.isBlank()) {
            ObjectIdValidator.validate(restaurantId, "restaurant");
            Restaurant restaurant = restaurantRepository.findById(restaurantId.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found."));
            if (!restaurant.isOwnedBy(ownerId)) {
                throw new ForbiddenOperationException(
                        "You do not have permission to view delivery assignments for this restaurant."
                );
            }
            targetRestaurantIds = List.of(restaurant.getId());
        } else {
            Pageable ownerPage = PaginationValidator.toPageable(0, 50, Sort.by("createdAt"));
            targetRestaurantIds = restaurantRepository.findByOwnerIdAndActiveTrue(ownerId, ownerPage)
                    .getContent().stream().map(Restaurant::getId).toList();
        }

        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        if (targetRestaurantIds.isEmpty()) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0, true);
        }

        Page<DeliveryAssignment> result = status != null
                ? assignmentRepository.findByRestaurantIdInAndStatusOrderByCreatedAtDesc(
                        targetRestaurantIds, status, pageable)
                : assignmentRepository.findByRestaurantIdInOrderByCreatedAtDesc(targetRestaurantIds, pageable);

        return PagedResponse.from(result.map(DeliveryAssignmentResponse::from));
    }

    @Override
    public PagedResponse<DeliveryAssignmentResponse> getPartnerAssignments(
            String partnerUserId,
            DeliveryAssignmentStatus status,
            int page,
            int size
    ) {
        DeliveryPartner partner = requirePartnerProfileByUserId(partnerUserId);
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<DeliveryAssignment> assignments = status != null
                ? assignmentRepository.findByDeliveryPartnerIdAndStatusOrderByCreatedAtDesc(
                        partner.getId(), status, pageable)
                : assignmentRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(partner.getId(), pageable);
        return PagedResponse.from(assignments.map(DeliveryAssignmentResponse::from));
    }

    @Override
    public DeliveryAssignmentResponse getActivePartnerAssignment(String partnerUserId) {
        DeliveryPartner partner = requirePartnerProfileByUserId(partnerUserId);
        DeliveryAssignment active = assignmentRepository.findFirstByDeliveryPartnerIdAndActiveTrue(partner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No active delivery assignment found."));
        return DeliveryAssignmentResponse.from(active);
    }

    @Override
    public DeliveryAssignmentResponse acceptAssignment(String partnerUserId, String assignmentId) {
        DeliveryPartner partner = requirePartnerProfileByUserId(partnerUserId);
        if (partner.getProfileStatus() != DeliveryPartnerProfileStatus.ACTIVE) {
            throw new ResourceConflictException("Suspended or pending-verification partners cannot accept assignments.");
        }
        DeliveryAssignment assignment = requireOwnedPartnerAssignment(partner, partnerUserId, assignmentId);

        Instant now = Instant.now();
        assignment.accept(partnerUserId, now);
        DeliveryAssignment saved = saveAssignmentWithConflictHandling(assignment);

        publishEvent(DeliveryEventType.ASSIGNMENT_ACCEPTED, saved, partner.getId(),
                "Partner accepted assignment", now);
        return DeliveryAssignmentResponse.from(saved);
    }

    @Override
    public DeliveryAssignmentResponse rejectAssignment(
            String partnerUserId,
            String assignmentId,
            RejectDeliveryAssignmentRequest request
    ) {
        DeliveryPartner partner = requirePartnerProfileByUserId(partnerUserId);
        DeliveryAssignment assignment = requireOwnedPartnerAssignment(partner, partnerUserId, assignmentId);

        Instant now = Instant.now();
        assignment.reject(partnerUserId, request.reason(), now);
        DeliveryAssignment saved = saveAssignmentWithConflictHandling(assignment);

        releasePartnerQuietly(partner.getId(), assignment.getOrderId(), now, false);

        publishEvent(DeliveryEventType.ASSIGNMENT_REJECTED, saved, partner.getId(), request.reason(), now);
        return DeliveryAssignmentResponse.from(saved);
    }

    @Override
    public DeliveryAssignmentResponse markPickedUp(String partnerUserId, String assignmentId) {
        DeliveryPartner partner = requirePartnerProfileByUserId(partnerUserId);
        DeliveryAssignment assignment = requireOwnedPartnerAssignment(partner, partnerUserId, assignmentId);

        Order order = orderRepository.findById(assignment.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated order not found."));
        if (order.getOrderStatus() != OrderStatus.READY_FOR_PICKUP) {
            throw new ResourceConflictException(
                    "Order cannot be picked up before restaurant preparation reaches READY_FOR_PICKUP (current: "
                            + order.getOrderStatus() + ")."
            );
        }

        Instant now = Instant.now();
        assignment.markPickedUp(partnerUserId, now);
        DeliveryAssignment saved = saveAssignmentWithConflictHandling(assignment);

        orderService.synchronizeDeliveryStatusTransition(
                order.getId(),
                OrderStatus.OUT_FOR_DELIVERY,
                partnerUserId,
                Role.DELIVERY_PARTNER,
                now,
                "Picked up from restaurant by delivery partner"
        );

        publishEvent(DeliveryEventType.ORDER_PICKED_UP, saved, partner.getId(), "Order picked up", now);
        return DeliveryAssignmentResponse.from(saved);
    }

    @Override
    public DeliveryAssignmentResponse markDelivered(String partnerUserId, String assignmentId) {
        DeliveryPartner partner = requirePartnerProfileByUserId(partnerUserId);
        DeliveryAssignment assignment = requireOwnedPartnerAssignment(partner, partnerUserId, assignmentId);

        Order order = orderRepository.findById(assignment.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated order not found."));
        if (order.getOrderStatus() != OrderStatus.OUT_FOR_DELIVERY) {
            throw new ResourceConflictException(
                    "Order must be OUT_FOR_DELIVERY before completing delivery (current: "
                            + order.getOrderStatus() + ")."
            );
        }

        Instant now = Instant.now();
        assignment.markDelivered(partnerUserId, now);
        DeliveryAssignment saved = saveAssignmentWithConflictHandling(assignment);

        orderService.synchronizeDeliveryStatusTransition(
                order.getId(),
                OrderStatus.DELIVERED,
                partnerUserId,
                Role.DELIVERY_PARTNER,
                now,
                "Delivered to customer by delivery partner"
        );

        releasePartnerQuietly(partner.getId(), order.getId(), now, true);

        publishEvent(DeliveryEventType.ORDER_DELIVERED, saved, partner.getId(), "Order delivered", now);
        return DeliveryAssignmentResponse.from(saved);
    }

    @Override
    public void cancelActiveAssignmentForOrder(String orderId, String actorUserId, Role actorRole, String note) {
        Optional<DeliveryAssignment> maybeActive = assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId);
        if (maybeActive.isEmpty()) {
            return;
        }
        DeliveryAssignment assignment = maybeActive.get();
        String partnerId = assignment.getDeliveryPartnerId();
        Instant now = Instant.now();
        assignment.cancel(actorUserId, actorRole, now, note);
        DeliveryAssignment saved = assignmentRepository.save(assignment);
        if (partnerId != null) {
            releasePartnerQuietly(partnerId, orderId, now, false);
        }
        publishEvent(DeliveryEventType.ASSIGNMENT_CANCELLED, saved, partnerId, note, now);
    }

    @Override
    public OrderDeliveryTrackingResponse getDeliveryTrackingForOrder(
            String callerUserId,
            Role callerRole,
            String orderId
    ) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));

        Optional<DeliveryAssignment> maybeAssignment =
                assignmentRepository.findFirstByOrderIdAndActiveTrue(order.getId())
                        .or(() -> assignmentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()));

        DeliveryAssignment assignment = maybeAssignment.orElse(null);

        switch (callerRole) {
            case CUSTOMER -> {
                if (!order.isOwnedByCustomer(callerUserId)) {
                    throw new ForbiddenOperationException("You do not have permission to view this order's delivery.");
                }
            }
            case RESTAURANT -> {
                Restaurant restaurant = restaurantRepository.findById(order.getRestaurantId())
                        .orElseThrow(() -> new ResourceNotFoundException("Associated restaurant not found."));
                if (!restaurant.isOwnedBy(callerUserId)) {
                    throw new ForbiddenOperationException(
                            "You do not have permission to view delivery details for another restaurant's order."
                    );
                }
            }
            case DELIVERY_PARTNER -> {
                if (assignment == null || !assignment.isAssignedToUser(callerUserId)) {
                    throw new ForbiddenOperationException(
                            "You do not have permission to view delivery details for an unassigned order."
                    );
                }
            }
            case ADMIN -> {
                // Platform governance access permitted
            }
        }

        DeliveryPartner partner = (assignment != null && assignment.getDeliveryPartnerId() != null)
                ? partnerRepository.findById(assignment.getDeliveryPartnerId()).orElse(null)
                : null;

        return OrderDeliveryTrackingResponse.from(order, assignment, partner);
    }

    @Override
    public Optional<DeliveryAssignmentResponse> findLatestAssignmentForOrder(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            return Optional.empty();
        }
        return assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId.trim())
                .or(() -> assignmentRepository.findFirstByOrderIdOrderByCreatedAtDesc(orderId.trim()))
                .map(DeliveryAssignmentResponse::from);
    }

    @Override
    public DeliveryAssignmentResponse getActiveAssignmentByPartnerIdForAdmin(String partnerId) {
        DeliveryPartner partner = requirePartnerById(partnerId);
        DeliveryAssignment active = assignmentRepository.findFirstByDeliveryPartnerIdAndActiveTrue(partner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No active delivery assignment found for this partner."));
        return DeliveryAssignmentResponse.from(active);
    }

    @Override
    public PagedResponse<DeliveryAssignmentResponse> getPartnerAssignmentsByPartnerIdForAdmin(
            String partnerId,
            DeliveryAssignmentStatus status,
            int page,
            int size
    ) {
        DeliveryPartner partner = requirePartnerById(partnerId);
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<DeliveryAssignment> assignments = status != null
                ? assignmentRepository.findByDeliveryPartnerIdAndStatusOrderByCreatedAtDesc(
                        partner.getId(), status, pageable)
                : assignmentRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(partner.getId(), pageable);
        return PagedResponse.from(assignments.map(DeliveryAssignmentResponse::from));
    }

    private DeliveryPartner requirePartnerById(String partnerId) {
        ObjectIdValidator.validate(partnerId, "delivery partner");
        return partnerRepository.findById(partnerId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found."));
    }

    private void recordAudit(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            boolean success,
            String summary,
            Map<String, String> metadata
    ) {
        if (auditServiceProvider == null) {
            return;
        }
        auditServiceProvider.ifAvailable(audit -> audit.recordAction(
                adminUserId, actionType, targetEntity, targetEntityId, success, summary, metadata
        ));
    }

    private void validateOrderEligibleForDispatch(Order order) {
        if (order.getOrderStatus() != OrderStatus.READY_FOR_PICKUP) {
            throw new ResourceConflictException(
                    "Order is not eligible for delivery assignment unless status is READY_FOR_PICKUP (current: "
                            + order.getOrderStatus() + ")."
            );
        }
        if (deliveryProperties.isRequirePrepayment() && !order.isPaidOrRefunded()) {
            throw new ResourceConflictException(
                    "Order must have confirmed payment before delivery partner assignment."
            );
        }
    }

    private DeliveryPartner reserveRequestedOrAutoPartner(
            String orderId,
            String requestedPartnerId,
            String excludedPartnerId,
            Instant now
    ) {
        if (requestedPartnerId != null && !requestedPartnerId.isBlank()) {
            ObjectIdValidator.validate(requestedPartnerId, "delivery partner");
            DeliveryPartner partner = partnerRepository.findById(requestedPartnerId.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found."));
            if (partner.getProfileStatus() != DeliveryPartnerProfileStatus.ACTIVE) {
                throw new ResourceConflictException(
                        "Delivery partner profile is not ACTIVE (status: " + partner.getProfileStatus() + ")."
                );
            }
            if (!isAccountActiveDeliveryPartner(partner.getUserId())) {
                throw new ResourceConflictException("Delivery partner user account is inactive or lacks required role.");
            }
            if (partner.hasActiveAssignment() || partner.getAvailabilityStatus() != DeliveryAvailabilityStatus.AVAILABLE) {
                throw new ResourceConflictException("Delivery partner is currently unavailable or busy.");
            }
            return partnerRepository.atomicallyReserveIfAvailable(partner.getId(), orderId, now)
                    .orElseThrow(() -> new ResourceConflictException(
                            "Delivery partner was reserved concurrently by another order. Please select another partner."
                    ));
        }

        return selectAndReserveLeastRecentlyAssigned(orderId, excludedPartnerId, now)
                .orElseThrow(() -> new ResourceConflictException(
                        "No eligible delivery partner is currently available."
                ));
    }

    private Optional<DeliveryPartner> selectAndReserveLeastRecentlyAssigned(
            String orderId,
            String excludedPartnerId,
            Instant now
    ) {
        List<DeliveryPartner> pool = partnerRepository
                .findByProfileStatusAndAvailabilityStatusAndCurrentAssignedOrderIdIsNull(
                        DeliveryPartnerProfileStatus.ACTIVE,
                        DeliveryAvailabilityStatus.AVAILABLE
                );
        if (pool == null || pool.isEmpty()) {
            return Optional.empty();
        }

        List<String> candidateUserIds = new ArrayList<>(pool.size());
        for (DeliveryPartner candidate : pool) {
            if (candidate != null && candidate.getUserId() != null && candidate.isEligibleForAssignment()) {
                candidateUserIds.add(candidate.getUserId());
            }
        }
        CustomHashMap<String, User> batchUserMap = batchLoadUsersById(candidateUserIds);

        List<DeliveryPartner> eligible = new ArrayList<>(pool.size());
        for (DeliveryPartner candidate : pool) {
            if (candidate == null || candidate.getId() == null) {
                continue;
            }
            if (excludedPartnerId != null && excludedPartnerId.equals(candidate.getId())) {
                continue;
            }
            if (candidate.isEligibleForAssignment()
                    && isActiveDeliveryPartnerUser(candidate.getUserId(), batchUserMap)) {
                eligible.add(candidate);
            }
        }
        if (eligible.isEmpty()) {
            return Optional.empty();
        }

        CustomMinHeap<DeliveryPartner> minHeap =
                CustomMinHeap.heapify(eligible, DeliveryPartner.LEAST_RECENTLY_ASSIGNED_ORDER);

        while (!minHeap.isEmpty()) {
            DeliveryPartner nextCandidate = minHeap.extractMin();
            Optional<DeliveryPartner> reserved =
                    partnerRepository.atomicallyReserveIfAvailable(nextCandidate.getId(), orderId, now);
            if (reserved.isPresent()) {
                return reserved;
            }
        }
        return Optional.empty();
    }

    private CustomHashMap<String, User> batchLoadUsersById(List<String> userIds) {
        CustomHashMap<String, User> map = new CustomHashMap<>(Math.max(16, userIds.size() * 2));
        if (userIds.isEmpty()) {
            return map;
        }
        Iterable<User> fetched = userRepository.findAllById(userIds);
        if (fetched != null) {
            for (User user : fetched) {
                if (user != null && user.getId() != null) {
                    map.put(user.getId(), user);
                }
            }
        }
        return map;
    }

    private boolean isActiveDeliveryPartnerUser(String userId, CustomHashMap<String, User> batchUserMap) {
        if (userId == null) {
            return false;
        }
        if (batchUserMap != null && !batchUserMap.isEmpty()) {
            User user = batchUserMap.get(userId);
            return user != null && user.isActive() && user.getRole() == Role.DELIVERY_PARTNER;
        }
        return isAccountActiveDeliveryPartner(userId);
    }

    private boolean isAccountActiveDeliveryPartner(String userId) {
        if (userId == null) {
            return false;
        }
        return userRepository.findById(userId)
                .map(u -> u.isActive() && u.getRole() == Role.DELIVERY_PARTNER)
                .orElse(false);
    }

    private DeliveryPartner requirePartnerProfileByUserId(String userId) {
        return partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Delivery partner profile not found for this user."
                ));
    }

    private DeliveryAssignment requireOwnedPartnerAssignment(
            DeliveryPartner partner,
            String partnerUserId,
            String assignmentId
    ) {
        ObjectIdValidator.validate(assignmentId, "delivery assignment");
        DeliveryAssignment assignment = assignmentRepository.findById(assignmentId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery assignment not found."));
        if (!assignment.isAssignedToUser(partnerUserId) || !assignment.isAssignedToPartner(partner.getId())) {
            throw new ForbiddenOperationException(
                    "You do not have permission to access or update another partner's assignment."
            );
        }
        return assignment;
    }

    private DeliveryAssignment saveAssignmentWithConflictHandling(DeliveryAssignment assignment) {
        try {
            return assignmentRepository.save(assignment);
        } catch (OptimisticLockingFailureException ex) {
            throw new ResourceConflictException(
                    "Delivery assignment was modified concurrently. Please refresh and retry."
            );
        }
    }

    private void releasePartnerQuietly(
            String partnerId,
            String orderId,
            Instant now,
            boolean incrementCompleted
    ) {
        if (partnerId == null) {
            return;
        }
        try {
            partnerRepository.atomicallyReleasePartner(partnerId, orderId, now, incrementCompleted);
        } catch (RuntimeException ex) {
            log.warn("Failed releasing delivery partner reservation partnerId={} orderId={}", partnerId, orderId);
        }
    }

    private void publishEvent(
            DeliveryEventType type,
            DeliveryAssignment assignment,
            String partnerId,
            String detail,
            Instant now
    ) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publishEvent(new DeliveryLifecycleEvent(
                type,
                assignment.getOrderId(),
                assignment.getOrderNumber(),
                assignment.getId(),
                partnerId,
                assignment.getRestaurantId(),
                assignment.getCustomerId(),
                detail,
                now
        ));
    }
}
