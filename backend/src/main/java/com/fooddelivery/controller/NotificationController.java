package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.NotificationResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UnreadNotificationCountResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Recipient-isolated REST endpoints for authenticated users across all roles to read and manage their notifications.
 */
@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("isAuthenticated()")
@Tag(name = "Notifications", description = "Authenticated user in-app notification retrieval and read/delete management APIs (all roles, isolated to owner)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(
            summary = "List paginated notifications belonging to the authenticated user",
            description = "Returns notifications ordered newest-first with optional read status and notification type filters."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notifications retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination or filter parameter",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<NotificationResponse>> getMyNotifications(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Optional read filter") @RequestParam(required = false) Boolean read,
            @Parameter(description = "Optional notification type filter") @RequestParam(required = false) NotificationType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                notificationService.getMyNotifications(principal.getId(), read, type, page, size)
        );
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count for the authenticated user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Unread count retrieved",
                    content = @Content(schema = @Schema(implementation = UnreadNotificationCountResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<UnreadNotificationCountResponse> getUnreadCount(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(notificationService.getUnreadCount(principal.getId()));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark one owned notification as read")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notification marked as read",
                    content = @Content(schema = @Schema(implementation = NotificationResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid notification ID format",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Notification belongs to another user",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Notification not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<NotificationResponse> markAsRead(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the notification") @PathVariable String id
    ) {
        return ResponseEntity.ok(notificationService.markAsRead(principal.getId(), id));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all unread notifications as read for the authenticated user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "All unread notifications marked read"),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Map<String, Long>> markAllAsRead(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        long updated = notificationService.markAllAsRead(principal.getId());
        return ResponseEntity.ok(Map.of("updatedCount", updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete one owned notification")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Notification deleted"),
            @ApiResponse(responseCode = "400", description = "Invalid notification ID format",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Notification belongs to another user",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Notification not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> deleteNotification(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the notification") @PathVariable String id
    ) {
        notificationService.deleteNotification(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
