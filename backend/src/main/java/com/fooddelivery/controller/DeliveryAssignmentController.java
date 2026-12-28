package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.dto.request.RejectDeliveryAssignmentRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.DeliveryAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints enabling authenticated {@code DELIVERY_PARTNER} users to view and advance
 * delivery assignments along the lifecycle {@code ASSIGNED -> ACCEPTED -> PICKED_UP -> DELIVERED}.
 */
@RestController
@RequestMapping("/api/delivery/assignments")
@PreAuthorize("hasRole('DELIVERY_PARTNER')")
@Tag(name = "Delivery Partner Assignments", description = "Delivery partner assignment viewing, acceptance, rejection, pickup, and delivery completion APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class DeliveryAssignmentController {

    private final DeliveryAssignmentService deliveryAssignmentService;

    public DeliveryAssignmentController(DeliveryAssignmentService deliveryAssignmentService) {
        this.deliveryAssignmentService = deliveryAssignmentService;
    }

    @GetMapping
    @Operation(summary = "View paginated delivery assignments belonging to the authenticated partner")
    public ResponseEntity<PagedResponse<DeliveryAssignmentResponse>> getOwnAssignments(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Optional status filter") @RequestParam(required = false) DeliveryAssignmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(
                deliveryAssignmentService.getPartnerAssignments(principal.getId(), status, page, size)
        );
    }

    @GetMapping("/active")
    @Operation(summary = "View current active assignment for the authenticated delivery partner")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Active assignment retrieved",
                    content = @Content(schema = @Schema(implementation = DeliveryAssignmentResponse.class))),
            @ApiResponse(responseCode = "404", description = "No active assignment found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DeliveryAssignmentResponse> getActiveAssignment(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.getActivePartnerAssignment(principal.getId()));
    }

    @PostMapping("/{assignmentId}/accept")
    @Operation(summary = "Accept an assigned delivery (ASSIGNED -> ACCEPTED)")
    public ResponseEntity<DeliveryAssignmentResponse> acceptAssignment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the assignment") @PathVariable String assignmentId
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.acceptAssignment(principal.getId(), assignmentId));
    }

    @PostMapping("/{assignmentId}/reject")
    @Operation(
            summary = "Reject an assigned delivery with reason and release partner availability",
            description = "Transitions ASSIGNED/ACCEPTED -> REJECTED, releases partner back to AVAILABLE, and preserves order READY_FOR_PICKUP."
    )
    public ResponseEntity<DeliveryAssignmentResponse> rejectAssignment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the assignment") @PathVariable String assignmentId,
            @Valid @RequestBody RejectDeliveryAssignmentRequest request
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.rejectAssignment(principal.getId(), assignmentId, request));
    }

    @PostMapping("/{assignmentId}/pickup")
    @Operation(
            summary = "Mark accepted assignment as picked up from restaurant (ACCEPTED -> PICKED_UP)",
            description = "Requires restaurant order status READY_FOR_PICKUP and atomically transitions Order to OUT_FOR_DELIVERY."
    )
    public ResponseEntity<DeliveryAssignmentResponse> markPickedUp(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the assignment") @PathVariable String assignmentId
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.markPickedUp(principal.getId(), assignmentId));
    }

    @PostMapping("/{assignmentId}/deliver")
    @Operation(
            summary = "Complete delivery (PICKED_UP -> DELIVERED)",
            description = "Marks Order DELIVERED, increments completed delivery counter, and releases partner availability."
    )
    public ResponseEntity<DeliveryAssignmentResponse> markDelivered(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the assignment") @PathVariable String assignmentId
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.markDelivered(principal.getId(), assignmentId));
    }
}
