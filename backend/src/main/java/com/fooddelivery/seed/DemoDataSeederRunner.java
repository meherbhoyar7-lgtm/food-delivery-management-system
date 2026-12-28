package com.fooddelivery.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Opt-in runner executing {@link DemoDataSeederService} only when {@code app.seed.enabled=true}.
 * Never activates during normal application startup.
 */
@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true")
public class DemoDataSeederRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeederRunner.class);

    private final DemoDataSeederService seederService;
    private final ConfigurableApplicationContext applicationContext;
    private final boolean exitAfterRun;

    public DemoDataSeederRunner(
            DemoDataSeederService seederService,
            ConfigurableApplicationContext applicationContext,
            @Value("${app.seed.exit-after-run:false}") boolean exitAfterRun
    ) {
        this.seederService = seederService;
        this.applicationContext = applicationContext;
        this.exitAfterRun = exitAfterRun;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting idempotent CraveRoute MongoDB demo seeding...");
        SeedReport report = seederService.seedAll();
        log.info(
                "Seed complete — created: customers={}, owners={}, restaurants={}, menus={}, foodItems={}; "
                        + "updated: restaurants={}, menus={}, foodItems={}; "
                        + "skipped: customers={}, owners={}, restaurants={}, menus={}, foodItems={}; "
                        + "preserved non-demo: users={}, restaurants={}, menus={}, foodItems={}; errors={}",
                report.customersCreated(),
                report.ownersCreated(),
                report.restaurantsCreated(),
                report.menusCreated(),
                report.foodItemsCreated(),
                report.restaurantsUpdated(),
                report.menusUpdated(),
                report.foodItemsUpdated(),
                report.customersSkipped(),
                report.ownersSkipped(),
                report.restaurantsSkipped(),
                report.menusSkipped(),
                report.foodItemsSkipped(),
                report.preservedUsers(),
                report.preservedRestaurants(),
                report.preservedMenus(),
                report.preservedFoodItems(),
                report.errors().size()
        );

        if (exitAfterRun) {
            int exitCode = SpringApplication.exit(applicationContext, () -> report.errors().isEmpty() ? 0 : 1);
            System.exit(exitCode);
        }
    }
}
