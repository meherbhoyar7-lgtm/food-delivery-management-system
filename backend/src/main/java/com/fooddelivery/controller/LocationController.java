package com.fooddelivery.controller;

import com.fooddelivery.location.IndianLocationDirectory;
import com.fooddelivery.location.IndianLocationDirectory.LocationHub;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes verified delivery cities and locality hubs backed by {@link IndianLocationDirectory}.
 */
@RestController
@RequestMapping("/api/locations")
@Tag(name = "Locations", description = "Supported delivery cities, states, localities, and postal hubs")
public class LocationController {

    @GetMapping
    @Operation(summary = "List all supported delivery cities and locality hubs")
    public ResponseEntity<List<LocationHub>> listDeliveryHubs() {
        return ResponseEntity.ok(IndianLocationDirectory.getAllHubs());
    }
}
