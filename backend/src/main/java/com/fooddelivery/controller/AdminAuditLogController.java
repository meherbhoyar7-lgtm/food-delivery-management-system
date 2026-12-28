package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.dto.response.AdminAuditLogResponse;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.service.AdminAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for inspecting platform-wide administrative audit logs.
 */
@RestController
@RequestMapping("/api/admin/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Audit Logs (Admin)", description = "Administrative action audit history APIs (requires ADMIN role)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminAuditLogController {

    private final AdminAuditService adminAuditService;

    public AdminAuditLogController(AdminAuditService adminAuditService) {
        this.adminAuditService = adminAuditService;
    }

    @GetMapping
    @Operation(summary = "List paginated administrative audit events with optional filters")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Audit logs retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid filter or timestamp range",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<AdminAuditLogResponse>> getAuditLogs(
            @Parameter(description = "Optional admin user ID filter") @RequestParam(required = false) String adminUserId,
            @Parameter(description = "Optional action type filter") @RequestParam(required = false) AdminAuditActionType actionType,
            @Parameter(description = "Optional target entity (USER, RESTAURANT, ORDER, DELIVERY_PARTNER, DELIVERY_ASSIGNMENT, PAYMENT)")
            @RequestParam(required = false) String targetEntity,
            @Parameter(description = "Optional target entity ID filter") @RequestParam(required = false) String targetEntityId,
            @Parameter(description = "Optional inclusive start timestamp (ISO-8601 UTC)") @RequestParam(required = false) Instant from,
            @Parameter(description = "Optional inclusive end timestamp (ISO-8601 UTC)") @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminAuditService.getAuditLogs(
                adminUserId, actionType, targetEntity, targetEntityId, from, to, page, size
        ));
    }
}
