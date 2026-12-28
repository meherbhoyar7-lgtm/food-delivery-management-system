package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.dto.request.ManualDeliveryAssignmentRequest;
import com.fooddelivery.dto.request.ReassignDeliveryRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerStatusRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.DeliveryPartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative endpoints for governing delivery partner profiles and dispatch assignments.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Delivery Management (Admin)", description = "Administrative delivery partner approval/suspension and assignment dispatch/reassignment APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminDeliveryController {

    private final DeliveryPartnerService deliveryPartnerService;
    private final DeliveryAssignmentService deliveryAssignmentService;
    private final ObjectProvider<AdminAuditService> auditServiceProvider;

    public AdminDeliveryController(
            DeliveryPartnerService deliveryPartnerService,
            DeliveryAssignmentService deliveryAssignmentService
    ) {
        this(deliveryPartnerService, deliveryAssignmentService, null);
    }

    @Autowired
    public AdminDeliveryController(
            DeliveryPartnerService deliveryPartnerService,
            DeliveryAssignmentService deliveryAssignmentService,
            ObjectProvider<AdminAuditService> auditServiceProvider
    ) {
        this.deliveryPartnerService = deliveryPartnerService;
        this.deliveryAssignmentService = deliveryAssignmentService;
        this.auditServiceProvider = auditServiceProvider;
    }

    @GetMapping("/delivery-partners")
    @Operation(summary = "List paginated delivery partners with optional keyword, governance, and availability filters")
    public ResponseEntity<PagedResponse<DeliveryPartnerResponse>> listPartners(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) DeliveryPartnerProfileStatus profileStatus,
            @RequestParam(required = false) DeliveryAvailabilityStatus availabilityStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        if (keyword == null || keyword.isBlank()) {
            return ResponseEntity.ok(
                    deliveryPartnerService.getAllPartners(profileStatus, availabilityStatus, page, size)
            );
        }
        return ResponseEntity.ok(
                deliveryPartnerService.getAllPartners(keyword, profileStatus, availabilityStatus, page, size)
        );
    }

    @GetMapping("/delivery-partners/{partnerId}")
    @Operation(summary = "View a delivery partner profile by ID")
    public ResponseEntity<DeliveryPartnerResponse> getPartner(
            @Parameter(description = "MongoDB ObjectId of the delivery partner profile") @PathVariable String partnerId
    ) {
        return ResponseEntity.ok(deliveryPartnerService.getPartnerById(partnerId));
    }

    @GetMapping("/delivery-partners/{partnerId}/active-assignment")
    @Operation(summary = "View current active delivery assignment for a delivery partner")
    public ResponseEntity<DeliveryAssignmentResponse> getPartnerActiveAssignment(
            @Parameter(description = "MongoDB ObjectId of the delivery partner profile") @PathVariable String partnerId
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.getActiveAssignmentByPartnerIdForAdmin(partnerId));
    }

    @GetMapping("/delivery-partners/{partnerId}/assignments")
    @Operation(summary = "List paginated delivery assignment history for a delivery partner")
    public ResponseEntity<PagedResponse<DeliveryAssignmentResponse>> getPartnerAssignments(
            @Parameter(description = "MongoDB ObjectId of the delivery partner profile") @PathVariable String partnerId,
            @RequestParam(required = false) DeliveryAssignmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(
                deliveryAssignmentService.getPartnerAssignmentsByPartnerIdForAdmin(partnerId, status, page, size)
        );
    }

    @PatchMapping("/delivery-partners/{partnerId}/status")
    @Operation(summary = "Activate, suspend, or return a delivery partner profile to verification pending")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Partner status updated",
                    content = @Content(schema = @Schema(implementation = DeliveryPartnerResponse.class))),
            @ApiResponse(responseCode = "409", description = "Partner currently holds an active delivery assignment",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DeliveryPartnerResponse> updatePartnerStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the delivery partner profile") @PathVariable String partnerId,
            @Valid @RequestBody UpdateDeliveryPartnerStatusRequest request
    ) {
        String adminUserId = principal != null ? principal.getId() : "SYSTEM";
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("targetProfileStatus", request.profileStatus().name());
        if (request.reason() != null && !request.reason().isBlank()) {
            metadata.put("reason", request.reason().trim());
        }
        try {
            DeliveryPartnerResponse updated = deliveryPartnerService.updatePartnerProfileStatus(partnerId, request);
            recordPartnerStatusAudit(
                    adminUserId,
                    partnerId,
                    true,
                    "Updated delivery partner profile status to " + updated.profileStatus(),
                    metadata
            );
            return ResponseEntity.ok(updated);
        } catch (RuntimeException ex) {
            recordPartnerStatusAudit(
                    adminUserId,
                    partnerId,
                    false,
                    "Failed updating delivery partner status: " + ex.getMessage(),
                    metadata
            );
            throw ex;
        }
    }

    private void recordPartnerStatusAudit(
            String adminUserId,
            String partnerId,
            boolean success,
            String summary,
            Map<String, String> metadata
    ) {
        if (auditServiceProvider == null) {
            return;
        }
        auditServiceProvider.ifAvailable(audit -> audit.recordAction(
                adminUserId,
                AdminAuditActionType.DELIVERY_PARTNER_STATUS_UPDATED,
                "DELIVERY_PARTNER",
                partnerId,
                success,
                summary,
                metadata
        ));
    }

    @PostMapping("/delivery-assignments")
    @Operation(
            summary = "Manually assign an eligible READY_FOR_PICKUP order to a delivery partner",
            description = "If partnerId is omitted, selects the least-recently-assigned AVAILABLE partner atomically via CustomMinHeap."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Delivery assigned",
                    content = @Content(schema = @Schema(implementation = DeliveryAssignmentResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order ineligible/already assigned or partner busy/unavailable/suspended",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DeliveryAssignmentResponse> assignOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ManualDeliveryAssignmentRequest request
    ) {
        DeliveryAssignmentResponse assigned = deliveryAssignmentService.assignByAdmin(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(assigned);
    }

    @PostMapping("/delivery-assignments/{assignmentId}/reassign")
    @Operation(
            summary = "Reassign an eligible unpicked order to another delivery partner",
            description = "Atomically reserves the new partner, preserves full audit history, and releases the old partner reservation."
    )
    public ResponseEntity<DeliveryAssignmentResponse> reassignOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the delivery assignment") @PathVariable String assignmentId,
            @Valid @RequestBody ReassignDeliveryRequest request
    ) {
        return ResponseEntity.ok(
                deliveryAssignmentService.reassignByAdmin(principal.getId(), assignmentId, request)
        );
    }

    @PostMapping("/delivery-assignments/retry-pending")
    @Operation(summary = "Retry automated dispatch for all orders awaiting delivery partners")
    public ResponseEntity<Map<String, Integer>> retryPendingAssignments() {
        int assigned = deliveryAssignmentService.retryPendingAssignments();
        return ResponseEntity.ok(Map.of("assignedCount", assigned));
    }
}
