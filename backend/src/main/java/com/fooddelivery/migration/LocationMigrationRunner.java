package com.fooddelivery.migration;

import com.fooddelivery.migration.RestaurantLocationMigrationService.LocationMigrationReport;
import com.fooddelivery.migration.RestaurantLocationMigrationService.UnmappedRestaurantRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Opt-in startup runner for auditing and migrating restaurant location metadata in MongoDB Atlas.
 */
@Component
@ConditionalOnProperty(name = "app.migration.location.enabled", havingValue = "true")
public class LocationMigrationRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(LocationMigrationRunner.class);

    private final RestaurantLocationMigrationService migrationService;
    private final ConfigurableApplicationContext context;
    private final boolean exitAfterRun;

    public LocationMigrationRunner(
            RestaurantLocationMigrationService migrationService,
            ConfigurableApplicationContext context,
            @Value("${app.migration.location.exit-after-run:false}") boolean exitAfterRun
    ) {
        this.migrationService = migrationService;
        this.context = context;
        this.exitAfterRun = exitAfterRun;
    }

    @Override
    public void run(String... args) {
        log.info("Starting idempotent restaurant location migration and audit...");
        LocationMigrationReport report = migrationService.migrateAndAuditAll();
        log.info(
                "Location migration complete — scanned={}, updated={}, alreadyConsistent={}, unmapped={}, missingOwners={}",
                report.totalRestaurantsScanned(),
                report.updatedCount(),
                report.alreadyConsistentCount(),
                report.unmappedCount(),
                report.missingOwnerLinks()
        );
        log.info("Active restaurants by city: {}", report.activeRestaurantsByCity());
        log.info("Available food items by city: {}", report.foodItemsByCity());
        for (UnmappedRestaurantRecord rec : report.unmappedRestaurants()) {
            log.warn(
                    "Manual location review needed — id={}, name='{}', address='{}', ownerId={}, reason='{}'",
                    rec.id(),
                    rec.restaurantName(),
                    rec.address(),
                    rec.ownerId(),
                    rec.reason()
            );
        }

        if (exitAfterRun) {
            int exitCode = SpringApplication.exit(context, () -> 0);
            System.exit(exitCode);
        }
    }
}
