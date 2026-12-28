package com.fooddelivery.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class DemoDataSeederServiceTest {

    private UserRepository userRepository;
    private RestaurantRepository restaurantRepository;
    private MenuRepository menuRepository;
    private FoodItemRepository foodItemRepository;
    private PasswordEncoder passwordEncoder;

    private Map<String, User> userStore;
    private Map<String, Restaurant> restaurantStore;
    private Map<String, Menu> menuStore;
    private Map<String, FoodItem> itemStore;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        menuRepository = mock(MenuRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();

        userStore = new HashMap<>();
        restaurantStore = new HashMap<>();
        menuStore = new HashMap<>();
        itemStore = new HashMap<>();

        wireInMemoryRepositoryBehavior();
    }

    @Test
    void catalogMeetsAllCountUniquenessCityAndDishRequirements() {
        List<SeedDatasetCatalog.CustomerBlueprint> customers = SeedDatasetCatalog.buildCustomers();
        List<SeedDatasetCatalog.RestaurantBlueprint> restaurants = SeedDatasetCatalog.buildRestaurants();

        assertThat(customers).hasSize(100);
        assertThat(restaurants).hasSize(100);

        Set<String> uniqueNames = new HashSet<>();
        Set<String> uniqueRestaurantImages = new HashSet<>();
        Set<String> uniqueOwnerEmails = new HashSet<>();
        Set<String> citiesRepresented = new HashSet<>();
        int totalMenus = 0;
        int totalItems = 0;

        List<String> expectedCities = List.of(
                "Bengaluru", "Hyderabad", "Vijayawada", "Guntur", "Chennai", "Mumbai",
                "Delhi", "Pune", "Kolkata", "Visakhapatnam", "Kochi", "Jaipur"
        );

        for (SeedDatasetCatalog.RestaurantBlueprint rb : restaurants) {
            uniqueNames.add(rb.restaurantName());
            uniqueOwnerEmails.add(rb.ownerEmail());
            assertThat(rb.locality()).isNotBlank();
            assertThat(rb.city()).isIn(expectedCities);
            assertThat(rb.state()).isNotBlank();
            assertThat(rb.country()).isEqualTo("India");
            assertThat(rb.postalCode()).matches("^[0-9]{6}$");
            assertThat(rb.latitude()).isBetween(6.0, 38.0);
            assertThat(rb.longitude()).isBetween(68.0, 98.0);
            assertThat(rb.imageUrl()).startsWith("https://");
            assertThat(rb.imageUrl()).hasSizeLessThanOrEqualTo(500);
            uniqueRestaurantImages.add(rb.imageUrl());
            for (String city : expectedCities) {
                if (rb.address().contains(city)) {
                    citiesRepresented.add(city);
                }
            }
            assertThat(rb.menus()).hasSizeGreaterThanOrEqualTo(3);
            totalMenus += rb.menus().size();
            totalItems += rb.dishes().size();

            for (SeedDatasetCatalog.DishTemplate dt : rb.dishes()) {
                assertThat(dt.name()).isNotBlank();
                assertThat(dt.basePrice()).isGreaterThan(0.0);
                assertThat(dt.prepMinutes()).isGreaterThan(0);
                assertThat(dt.imageUrl()).startsWith("https://");
                assertThat(dt.imageUrl()).hasSizeLessThanOrEqualTo(500);
            }
        }

        assertThat(uniqueNames).hasSize(100);
        assertThat(uniqueRestaurantImages).hasSize(100);
        assertThat(uniqueOwnerEmails).hasSize(100);
        assertThat(citiesRepresented).containsExactlyInAnyOrderElementsOf(expectedCities);
        assertThat(totalMenus).isGreaterThanOrEqualTo(300);
        assertThat(totalItems).isGreaterThanOrEqualTo(1000);
    }

    @Test
    void seedAllPersistsCompleteDatasetAndIsIdempotentOnRerun() {
        // Pre-seed one existing non-demo restaurant owner (must remain untouched)
        User existingNonDemoOwner = User.createWithRole(
                "Real Restaurant Owner",
                "real.owner@example.com",
                passwordEncoder.encode("ExistingPass#1"),
                "+91 9000011111",
                Role.RESTAURANT,
                true
        );
        ReflectionTestUtils.setField(existingNonDemoOwner, "id", new ObjectId().toHexString());
        userStore.put(existingNonDemoOwner.getId(), existingNonDemoOwner);

        DemoDataSeederService seeder = new DemoDataSeederService(
                userRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                passwordEncoder,
                "TestSeedPass#2026"
        );

        SeedReport firstRun = seeder.seedAll();

        assertThat(firstRun.errors()).isEmpty();
        assertThat(firstRun.customersCreated()).isEqualTo(100);
        assertThat(firstRun.ownersCreated()).isEqualTo(100);
        assertThat(firstRun.restaurantsCreated()).isEqualTo(100);
        assertThat(firstRun.menusCreated()).isEqualTo(400);
        assertThat(firstRun.foodItemsCreated()).isEqualTo(1100);
        assertThat(firstRun.preservedUsers()).isEqualTo(1L);

        // Verify password hashing, role assignment, and foreign references
        User sampleCustomer = userStore.values().stream()
                .filter(u -> "customer001@craveroute.demo".equals(u.getEmail()))
                .findFirst()
                .orElseThrow();
        assertThat(sampleCustomer.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(sampleCustomer.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("TestSeedPass#2026", sampleCustomer.getPassword())).isTrue();

        Restaurant sampleRestaurant = restaurantStore.values().stream()
                .filter(r -> "craveroute-demo-v1:restaurant:001".equals(r.getSeedKey()))
                .findFirst()
                .orElseThrow();
        assertThat(userStore).containsKey(sampleRestaurant.getOwnerId());
        assertThat(userStore.get(sampleRestaurant.getOwnerId()).getRole()).isEqualTo(Role.RESTAURANT);

        FoodItem sampleItem = itemStore.values().iterator().next();
        assertThat(restaurantStore).containsKey(sampleItem.getRestaurantId());
        assertThat(menuStore).containsKey(sampleItem.getMenuId());
        assertThat(sampleItem.getPrice()).isGreaterThan(BigDecimal.ZERO);

        // Second run must be completely idempotent
        SeedReport secondRun = seeder.seedAll();
        assertThat(secondRun.errors()).isEmpty();
        assertThat(secondRun.customersCreated()).isZero();
        assertThat(secondRun.ownersCreated()).isZero();
        assertThat(secondRun.restaurantsCreated()).isZero();
        assertThat(secondRun.menusCreated()).isZero();
        assertThat(secondRun.foodItemsCreated()).isZero();
        assertThat(secondRun.customersSkipped()).isEqualTo(100);
        assertThat(secondRun.ownersSkipped()).isEqualTo(100);
        assertThat(secondRun.restaurantsSkipped()).isEqualTo(100);
        assertThat(secondRun.menusSkipped()).isEqualTo(400);
        assertThat(secondRun.foodItemsSkipped()).isEqualTo(1100);
        assertThat(userStore.get(existingNonDemoOwner.getId())).isSameAs(existingNonDemoOwner);
    }

    @Test
    void seedAllRequiresNonBlankDemoPassword() {
        DemoDataSeederService seeder = new DemoDataSeederService(
                userRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                passwordEncoder,
                ""
        );

        assertThatThrownBy(seeder::seedAll)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SEED_DEMO_PASSWORD");
    }

    @Test
    void refreshExistingUpdatesOnlyDemoRecordsAndPreservesNonDemoRecords() {
        User nonDemoOwner = User.createWithRole(
                "Legacy Partner",
                "legacy.partner@example.com",
                passwordEncoder.encode("Legacy#1"),
                "+91 9000022222",
                Role.RESTAURANT,
                true
        );
        ReflectionTestUtils.setField(nonDemoOwner, "id", new ObjectId().toHexString());
        userStore.put(nonDemoOwner.getId(), nonDemoOwner);

        Restaurant nonDemoRestaurant = Restaurant.create(
                nonDemoOwner.getId(),
                "Legacy Kitchen",
                "Untouched custom restaurant",
                List.of("Indian"),
                "12 Custom Street, Bengaluru",
                "+91 8011223344",
                "legacy@kitchen.com",
                java.time.LocalTime.of(9, 0),
                java.time.LocalTime.of(22, 0),
                true
        );
        ReflectionTestUtils.setField(nonDemoRestaurant, "id", new ObjectId().toHexString());
        restaurantStore.put(nonDemoRestaurant.getId(), nonDemoRestaurant);

        DemoDataSeederService initial = new DemoDataSeederService(
                userRepository, restaurantRepository, menuRepository, foodItemRepository,
                passwordEncoder, "TestSeedPass#2026", false
        );
        initial.seedAll();

        Restaurant demoRest = restaurantStore.values().stream()
                .filter(Restaurant::isDemoRecord)
                .findFirst()
                .orElseThrow();
        demoRest.assignImageUrl("https://stale.example.com/old.jpg");
        String originalDemoRestId = demoRest.getId();

        DemoDataSeederService refresher = new DemoDataSeederService(
                userRepository, restaurantRepository, menuRepository, foodItemRepository,
                passwordEncoder, "TestSeedPass#2026", true
        );
        SeedReport refreshReport = refresher.seedAll();

        assertThat(refreshReport.errors()).isEmpty();
        assertThat(refreshReport.restaurantsCreated()).isZero();
        assertThat(refreshReport.restaurantsUpdated()).isEqualTo(100);
        assertThat(refreshReport.menusUpdated()).isEqualTo(400);
        assertThat(refreshReport.foodItemsUpdated()).isEqualTo(1100);
        assertThat(refreshReport.preservedRestaurants()).isEqualTo(1L);
        assertThat(restaurantStore.get(originalDemoRestId).getImageUrl())
                .isNotEqualTo("https://stale.example.com/old.jpg")
                .startsWith("https://");
        assertThat(restaurantStore.get(nonDemoRestaurant.getId()).getRestaurantName())
                .isEqualTo("Legacy Kitchen");
    }

    @SuppressWarnings("unchecked")
    private void wireInMemoryRepositoryBehavior() {
        when(userRepository.countBySeedKeyIsNull())
                .thenAnswer(inv -> userStore.values().stream().filter(u -> !u.isDemoRecord()).count());
        when(restaurantRepository.countBySeedKeyIsNull())
                .thenAnswer(inv -> restaurantStore.values().stream().filter(r -> !r.isDemoRecord()).count());
        when(menuRepository.countBySeedKeyIsNull())
                .thenAnswer(inv -> menuStore.values().stream().filter(m -> !m.isDemoRecord()).count());
        when(foodItemRepository.countBySeedKeyIsNull())
                .thenAnswer(inv -> itemStore.values().stream().filter(f -> !f.isDemoRecord()).count());

        when(userRepository.findByEmailIn(anyCollection())).thenAnswer(inv -> {
            Set<String> emails = new HashSet<>((java.util.Collection<String>) inv.getArgument(0));
            return userStore.values().stream().filter(u -> emails.contains(u.getEmail())).toList();
        });
        when(userRepository.findBySeedKeyIsNotNull()).thenAnswer(inv ->
                userStore.values().stream().filter(User::isDemoRecord).toList());
        when(restaurantRepository.findBySeedKeyIsNotNull()).thenAnswer(inv ->
                restaurantStore.values().stream().filter(Restaurant::isDemoRecord).toList());
        when(menuRepository.findBySeedKeyIsNotNull()).thenAnswer(inv ->
                menuStore.values().stream().filter(Menu::isDemoRecord).toList());
        when(foodItemRepository.findBySeedKeyIsNotNull()).thenAnswer(inv ->
                itemStore.values().stream().filter(FoodItem::isDemoRecord).toList());

        when(userRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<User> list = new ArrayList<>((List<User>) inv.getArgument(0));
            for (User u : list) {
                if (u.getId() == null) {
                    ReflectionTestUtils.setField(u, "id", new ObjectId().toHexString());
                }
                userStore.put(u.getId(), u);
            }
            return list;
        });

        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> {
            Restaurant r = inv.getArgument(0);
            if (r.getId() == null) {
                ReflectionTestUtils.setField(r, "id", new ObjectId().toHexString());
            }
            restaurantStore.put(r.getId(), r);
            return r;
        });

        when(menuRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<Menu> list = new ArrayList<>((List<Menu>) inv.getArgument(0));
            for (Menu m : list) {
                if (m.getId() == null) {
                    ReflectionTestUtils.setField(m, "id", new ObjectId().toHexString());
                }
                menuStore.put(m.getId(), m);
            }
            return list;
        });

        when(foodItemRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<FoodItem> list = new ArrayList<>((List<FoodItem>) inv.getArgument(0));
            for (FoodItem f : list) {
                if (f.getId() == null) {
                    ReflectionTestUtils.setField(f, "id", new ObjectId().toHexString());
                }
                itemStore.put(f.getId(), f);
            }
            return list;
        });
    }
}
