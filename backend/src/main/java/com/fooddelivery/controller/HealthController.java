package com.fooddelivery.controller;

import com.fooddelivery.dto.response.HealthResponse;
import com.fooddelivery.service.HealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health check controller verifying backend availability and live MongoDB Atlas connectivity.
 */
@RestController
@RequestMapping("/api/health")
@Tag(name = "Health", description = "Application and MongoDB Atlas connectivity checks")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping
    @Operation(
            summary = "Verify application and MongoDB Atlas health",
            description = "Executes a live { ping: 1 } command against MongoDB Atlas and returns connectivity status."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Service and MongoDB Atlas database are reachable",
                    content = @Content(schema = @Schema(implementation = HealthResponse.class))
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Service is running, but MongoDB Atlas ping failed",
                    content = @Content(schema = @Schema(implementation = HealthResponse.class))
            )
    })
    public ResponseEntity<HealthResponse> getHealth() {
        HealthResponse response = healthService.checkHealth();
        HttpStatus httpStatus = "UP".equals(response.status())
                ? HttpStatus.OK
                : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(httpStatus).body(response);
    }
}
