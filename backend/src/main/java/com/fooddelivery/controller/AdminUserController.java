package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.request.AdminUpdateUserStatusRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.AdminUserService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for administrative user inspection and safe account activation/deactivation.
 */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Users (Admin)", description = "Administrative user search, role inspection, and account activation APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    @Operation(summary = "List paginated users with optional name/email search, role, and active filters")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Users retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<UserResponse>> getUsers(
            @Parameter(description = "Search by name or email") @RequestParam(required = false) String keyword,
            @Parameter(description = "Optional role filter") @RequestParam(required = false) Role role,
            @Parameter(description = "Optional active flag filter") @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(adminUserService.getUsers(keyword, role, active, page, size));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Inspect safe user profile details by ID (never exposes password hashes)")
    public ResponseEntity<UserResponse> getUserById(
            @Parameter(description = "MongoDB ObjectId of the user") @PathVariable String userId
    ) {
        return ResponseEntity.ok(adminUserService.getUserById(userId));
    }

    @PatchMapping("/{userId}/status")
    @Operation(summary = "Safely activate or deactivate a user account (prevents self-lockout and last-admin removal)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User status updated",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "409", description = "Self-deactivation or last active admin protection triggered",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<UserResponse> updateUserStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the user") @PathVariable String userId,
            @Valid @RequestBody AdminUpdateUserStatusRequest request
    ) {
        return ResponseEntity.ok(adminUserService.updateUserActiveStatus(principal.getId(), userId, request));
    }
}
