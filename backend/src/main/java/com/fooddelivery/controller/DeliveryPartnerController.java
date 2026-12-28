package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.request.CreateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryAvailabilityRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.DeliveryPartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Self-service endpoints for authenticated {@code DELIVERY_PARTNER} users to register,
 * maintain their profile, and toggle dispatch availability.
 */
@RestController
@RequestMapping("/api/delivery")
@PreAuthorize("hasRole('DELIVERY_PARTNER')")
@Tag(name = "Delivery Partner Profile", description = "Self-service delivery partner onboarding, profile, and availability APIs (requires DELIVERY_PARTNER role)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class DeliveryPartnerController {

    private final DeliveryPartnerService deliveryPartnerService;

    public DeliveryPartnerController(DeliveryPartnerService deliveryPartnerService) {
        this.deliveryPartnerService = deliveryPartnerService;
    }

    @PostMapping("/profile")
    @Operation(
            summary = "Create delivery partner profile for authenticated DELIVERY_PARTNER user",
            description = "Creates a profile in PENDING_VERIFICATION and OFFLINE state awaiting ADMIN activation."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Profile created",
                    content = @Content(schema = @Schema(implementation = DeliveryPartnerResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires DELIVERY_PARTNER role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Profile already exists",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DeliveryPartnerResponse> createProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateDeliveryPartnerProfileRequest request
    ) {
        DeliveryPartnerResponse created = deliveryPartnerService.createProfile(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/profile")
    @Operation(summary = "Retrieve authenticated delivery partner's own profile")
    public ResponseEntity<DeliveryPartnerResponse> getOwnProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(deliveryPartnerService.getOwnProfile(principal.getId()));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update permitted delivery partner profile fields")
    public ResponseEntity<DeliveryPartnerResponse> updateOwnProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateDeliveryPartnerProfileRequest request
    ) {
        return ResponseEntity.ok(deliveryPartnerService.updateOwnProfile(principal.getId(), request));
    }

    @PatchMapping("/availability")
    @Operation(
            summary = "Toggle delivery availability between AVAILABLE and OFFLINE",
            description = "Rejected while partner profile is PENDING_VERIFICATION or SUSPENDED, or while busy with an active assignment."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Availability updated",
                    content = @Content(schema = @Schema(implementation = DeliveryPartnerResponse.class))),
            @ApiResponse(responseCode = "400", description = "Direct BUSY transition or missing availability field",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Profile inactive/suspended or currently BUSY on an order",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DeliveryPartnerResponse> updateAvailability(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateDeliveryAvailabilityRequest request
    ) {
        return ResponseEntity.ok(deliveryPartnerService.updateAvailability(principal.getId(), request));
    }
}
