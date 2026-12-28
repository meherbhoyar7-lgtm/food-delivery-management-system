package com.fooddelivery.service;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.dto.request.ManualDeliveryAssignmentRequest;
import com.fooddelivery.dto.request.ReassignDeliveryRequest;
import com.fooddelivery.dto.request.RejectDeliveryAssignmentRequest;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.OrderDeliveryTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import java.util.Optional;

/**
 * Service contract managing automated/manual delivery partner dispatch, partner pickup/delivery
 * lifecycle transitions, reassignment, scheduled retries, and role-authorized delivery tracking.
 */
public interface DeliveryAssignmentService {

    Optional<DeliveryAssignmentResponse> tryAutoAssignOnOrderReady(Order order);

    int retryPendingAssignments();

    DeliveryAssignmentResponse assignByAdmin(String adminUserId, ManualDeliveryAssignmentRequest request);

    DeliveryAssignmentResponse reassignByAdmin(
            String adminUserId,
            String assignmentId,
            ReassignDeliveryRequest request
    );

    PagedResponse<DeliveryAssignmentResponse> getRestaurantAssignments(
            String ownerId,
            String restaurantId,
            DeliveryAssignmentStatus status,
            int page,
            int size
    );

    PagedResponse<DeliveryAssignmentResponse> getPartnerAssignments(
            String partnerUserId,
            DeliveryAssignmentStatus status,
            int page,
            int size
    );

    DeliveryAssignmentResponse getActivePartnerAssignment(String partnerUserId);

    DeliveryAssignmentResponse acceptAssignment(String partnerUserId, String assignmentId);

    DeliveryAssignmentResponse rejectAssignment(
            String partnerUserId,
            String assignmentId,
            RejectDeliveryAssignmentRequest request
    );

    DeliveryAssignmentResponse markPickedUp(String partnerUserId, String assignmentId);

    DeliveryAssignmentResponse markDelivered(String partnerUserId, String assignmentId);

    void cancelActiveAssignmentForOrder(String orderId, String actorUserId, Role actorRole, String note);

    OrderDeliveryTrackingResponse getDeliveryTrackingForOrder(
            String callerUserId,
            Role callerRole,
            String orderId
    );

    Optional<DeliveryAssignmentResponse> findLatestAssignmentForOrder(String orderId);

    DeliveryAssignmentResponse getActiveAssignmentByPartnerIdForAdmin(String partnerId);

    PagedResponse<DeliveryAssignmentResponse> getPartnerAssignmentsByPartnerIdForAdmin(
            String partnerId,
            DeliveryAssignmentStatus status,
            int page,
            int size
    );
}
