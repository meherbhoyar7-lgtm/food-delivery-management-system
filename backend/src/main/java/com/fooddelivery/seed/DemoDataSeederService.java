package com.fooddelivery.seed;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.seed.SeedDatasetCatalog.CustomerBlueprint;
import com.fooddelivery.seed.SeedDatasetCatalog.DishTemplate;
import com.fooddelivery.seed.SeedDatasetCatalog.MenuTemplate;
import com.fooddelivery.seed.SeedDatasetCatalog.RestaurantBlueprint;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Idempotent, non-destructive demo dataset seeder persisting realistic users,
 * restaurants, menus, and food items through Spring Data MongoDB repositories.
 */
@Service
public class DemoDataSeederService {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeederService.class);

    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuRepository menuRepository;
    private final FoodItemRepository foodItemRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;
    private final boolean refreshExisting;

    public DemoDataSeederService(
            UserRepository userRepository,
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository,
            PasswordEncoder passwordEncoder,
            String demoPassword
    ) {
        this(
                userRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                passwordEncoder,
                demoPassword,
                false
        );
    }

    @Autowired
    public DemoDataSeederService(
            UserRepository userRepository,
            RestaurantRepository restaurantRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.demo-password:}") String demoPassword,
            @Value("${app.seed.refresh-existing:false}") boolean refreshExisting
    ) {
        this.userRepository = userRepository;
        this.restaurantRepository = restaurantRepository;
        this.menuRepository = menuRepository;
        this.foodItemRepository = foodItemRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
        this.refreshExisting = refreshExisting;
    }

    public SeedReport seedAll() {
        if (demoPassword == null || demoPassword.isBlank()) {
            throw new IllegalStateException(
                    "APP_SEED_DEMO_PASSWORD environment variable must be set when demo seeding is enabled."
            );
        }

        long preservedUsers = userRepository.countBySeedKeyIsNull();
        long preservedRestaurants = restaurantRepository.countBySeedKeyIsNull();
        long preservedMenus = menuRepository.countBySeedKeyIsNull();
        long preservedFoodItems = foodItemRepository.countBySeedKeyIsNull();

        List<CustomerBlueprint> customerBlueprints = SeedDatasetCatalog.buildCustomers();
        List<RestaurantBlueprint> restaurantBlueprints = SeedDatasetCatalog.buildRestaurants();

        List<String> candidateEmails = new ArrayList<>(
                customerBlueprints.size() + restaurantBlueprints.size()
        );
        for (CustomerBlueprint c : customerBlueprints) {
            candidateEmails.add(User.normalizeEmail(c.email()));
        }
        for (RestaurantBlueprint r : restaurantBlueprints) {
            candidateEmails.add(User.normalizeEmail(r.ownerEmail()));
        }

        Map<String, User> existingByEmail = new HashMap<>();
        for (User u : userRepository.findByEmailIn(candidateEmails)) {
            existingByEmail.put(u.getEmail(), u);
        }

        Map<String, User> existingUsersBySeedKey = new HashMap<>();
        for (User u : userRepository.findBySeedKeyIsNotNull()) {
            existingUsersBySeedKey.put(u.getSeedKey(), u);
        }

        Map<String, Restaurant> existingRestaurantsBySeedKey = new HashMap<>();
        for (Restaurant r : restaurantRepository.findBySeedKeyIsNotNull()) {
            existingRestaurantsBySeedKey.put(r.getSeedKey(), r);
        }

        Map<String, Menu> existingMenusBySeedKey = new HashMap<>();
        for (Menu m : menuRepository.findBySeedKeyIsNotNull()) {
            existingMenusBySeedKey.put(m.getSeedKey(), m);
        }

        Map<String, FoodItem> existingItemsBySeedKey = new HashMap<>();
        for (FoodItem f : foodItemRepository.findBySeedKeyIsNotNull()) {
            existingItemsBySeedKey.put(f.getSeedKey(), f);
        }

        String encodedDemoPassword = passwordEncoder.encode(demoPassword);
        List<String> errors = new ArrayList<>();

        int customersCreated = 0;
        int customersSkipped = 0;
        List<User> newCustomers = new ArrayList<>();
        for (CustomerBlueprint cb : customerBlueprints) {
            String normalizedEmail = User.normalizeEmail(cb.email());
            if (existingUsersBySeedKey.containsKey(cb.seedKey()) || existingByEmail.containsKey(normalizedEmail)) {
                customersSkipped++;
                continue;
            }
            User customer = User.createCustomer(
                    cb.fullName(),
                    normalizedEmail,
                    encodedDemoPassword,
                    cb.phoneNumber()
            );
            customer.assignSeedKey(cb.seedKey());
            newCustomers.add(customer);
        }
        if (!newCustomers.isEmpty()) {
            List<User> savedCustomers = userRepository.saveAll(newCustomers);
            customersCreated = savedCustomers.size();
            for (User saved : savedCustomers) {
                existingUsersBySeedKey.put(saved.getSeedKey(), saved);
                existingByEmail.put(saved.getEmail(), saved);
            }
        }

        int ownersCreated = 0;
        int ownersSkipped = 0;
        List<User> newOwners = new ArrayList<>();
        for (RestaurantBlueprint rb : restaurantBlueprints) {
            String normalizedOwnerEmail = User.normalizeEmail(rb.ownerEmail());
            if (existingUsersBySeedKey.containsKey(rb.ownerSeedKey())
                    || existingByEmail.containsKey(normalizedOwnerEmail)) {
                ownersSkipped++;
                continue;
            }
            User owner = User.createWithRole(
                    rb.ownerName(),
                    normalizedOwnerEmail,
                    encodedDemoPassword,
                    rb.ownerPhone(),
                    Role.RESTAURANT,
                    true
            );
            owner.assignSeedKey(rb.ownerSeedKey());
            newOwners.add(owner);
        }
        if (!newOwners.isEmpty()) {
            List<User> savedOwners = userRepository.saveAll(newOwners);
            ownersCreated = savedOwners.size();
            for (User saved : savedOwners) {
                existingUsersBySeedKey.put(saved.getSeedKey(), saved);
                existingByEmail.put(saved.getEmail(), saved);
            }
        }

        int restaurantsCreated = 0;
        int restaurantsSkipped = 0;
        int restaurantsUpdated = 0;
        int menusCreated = 0;
        int menusSkipped = 0;
        int menusUpdated = 0;
        int foodItemsCreated = 0;
        int foodItemsSkipped = 0;
        int foodItemsUpdated = 0;

        for (RestaurantBlueprint rb : restaurantBlueprints) {
            try {
                User owner = existingUsersBySeedKey.get(rb.ownerSeedKey());
                if (owner == null) {
                    User byEmail = existingByEmail.get(User.normalizeEmail(rb.ownerEmail()));
                    if (byEmail != null && byEmail.isDemoRecord() && byEmail.getRole() == Role.RESTAURANT) {
                        owner = byEmail;
                    }
                }
                if (owner == null || owner.getId() == null) {
                    errors.add("Skipped restaurant " + rb.restaurantSeedKey() + ": owner account unavailable.");
                    continue;
                }

                Restaurant restaurant = existingRestaurantsBySeedKey.get(rb.restaurantSeedKey());
                if (restaurant == null) {
                    Restaurant newRestaurant = Restaurant.create(
                            owner.getId(),
                            rb.restaurantName(),
                            rb.description(),
                            rb.cuisines(),
                            rb.address(),
                            rb.contactNumber(),
                            rb.restaurantEmail(),
                            rb.openingTime(),
                            rb.closingTime(),
                            rb.acceptingOrders()
                    );
                    newRestaurant.assignLocation(
                            rb.locality(),
                            rb.city(),
                            rb.state(),
                            rb.country(),
                            rb.postalCode(),
                            rb.latitude(),
                            rb.longitude()
                    );
                    newRestaurant.assignImageUrl(rb.imageUrl());
                    newRestaurant.assignSeedRating(rb.rating());
                    newRestaurant.assignSeedKey(rb.restaurantSeedKey());
                    restaurant = restaurantRepository.save(newRestaurant);
                    existingRestaurantsBySeedKey.put(rb.restaurantSeedKey(), restaurant);
                    restaurantsCreated++;
                } else if (refreshExisting && restaurant.isDemoRecord()) {
                    restaurant.updateDetails(
                            rb.restaurantName(),
                            rb.description(),
                            rb.cuisines(),
                            rb.address(),
                            rb.contactNumber(),
                            rb.restaurantEmail(),
                            rb.openingTime(),
                            rb.closingTime(),
                            rb.acceptingOrders()
                    );
                    restaurant.assignLocation(
                            rb.locality(),
                            rb.city(),
                            rb.state(),
                            rb.country(),
                            rb.postalCode(),
                            rb.latitude(),
                            rb.longitude()
                    );
                    restaurant.assignImageUrl(rb.imageUrl());
                    restaurant.assignSeedRating(rb.rating());
                    restaurant = restaurantRepository.save(restaurant);
                    existingRestaurantsBySeedKey.put(rb.restaurantSeedKey(), restaurant);
                    restaurantsUpdated++;
                } else {
                    restaurantsSkipped++;
                }

                List<Menu> resolvedMenus = new ArrayList<>(rb.menus().size());
                List<Menu> menusToSave = new ArrayList<>();
                List<Integer> menuSaveSlots = new ArrayList<>();
                List<Boolean> menuIsNew = new ArrayList<>();

                for (int mIdx = 0; mIdx < rb.menus().size(); mIdx++) {
                    MenuTemplate mt = rb.menus().get(mIdx);
                    String menuSeedKey = String.format("craveroute-demo-v1:menu:%03d:%d", rb.index(), mIdx + 1);
                    Menu existingMenu = existingMenusBySeedKey.get(menuSeedKey);
                    if (existingMenu == null) {
                        Menu newMenu = Menu.create(restaurant.getId(), mt.name(), mt.description());
                        newMenu.assignSeedKey(menuSeedKey);
                        resolvedMenus.add(newMenu);
                        menusToSave.add(newMenu);
                        menuSaveSlots.add(mIdx);
                        menuIsNew.add(true);
                    } else if (refreshExisting && existingMenu.isDemoRecord()) {
                        existingMenu.updateDetails(mt.name(), mt.description(), existingMenu.isActive());
                        resolvedMenus.add(existingMenu);
                        menusToSave.add(existingMenu);
                        menuSaveSlots.add(mIdx);
                        menuIsNew.add(false);
                    } else {
                        resolvedMenus.add(existingMenu);
                        menusSkipped++;
                    }
                }

                if (!menusToSave.isEmpty()) {
                    List<Menu> savedMenus = menuRepository.saveAll(menusToSave);
                    for (int k = 0; k < savedMenus.size(); k++) {
                        Menu savedMenu = savedMenus.get(k);
                        resolvedMenus.set(menuSaveSlots.get(k), savedMenu);
                        existingMenusBySeedKey.put(savedMenu.getSeedKey(), savedMenu);
                        if (Boolean.TRUE.equals(menuIsNew.get(k))) {
                            menusCreated++;
                        } else {
                            menusUpdated++;
                        }
                    }
                }

                List<FoodItem> itemsToSave = new ArrayList<>();
                List<Boolean> itemIsNew = new ArrayList<>();
                for (int dIdx = 0; dIdx < rb.dishes().size(); dIdx++) {
                    DishTemplate dt = rb.dishes().get(dIdx);
                    String itemSeedKey = String.format("craveroute-demo-v1:item:%03d:%02d", rb.index(), dIdx + 1);
                    FoodItem existingItem = existingItemsBySeedKey.get(itemSeedKey);
                    boolean available = !(rb.index() % 10 == 0 && dIdx == rb.dishes().size() - 1);
                    BigDecimal price = SeedDatasetCatalog.varyPrice(dt.basePrice(), rb.index(), dIdx);

                    if (existingItem == null) {
                        Menu parentMenu = resolvedMenus.get(dt.menuSlot() % resolvedMenus.size());
                        FoodItem item = FoodItem.create(
                                restaurant.getId(),
                                parentMenu.getId(),
                                dt.name(),
                                dt.description(),
                                dt.category(),
                                price,
                                dt.imageUrl(),
                                dt.vegetarian(),
                                available,
                                dt.prepMinutes()
                        );
                        item.assignSeedKey(itemSeedKey);
                        itemsToSave.add(item);
                        itemIsNew.add(true);
                    } else if (refreshExisting && existingItem.isDemoRecord()) {
                        existingItem.updateDetails(
                                dt.name(),
                                dt.description(),
                                dt.category(),
                                price,
                                dt.imageUrl(),
                                dt.vegetarian(),
                                available,
                                dt.prepMinutes()
                        );
                        itemsToSave.add(existingItem);
                        itemIsNew.add(false);
                    } else {
                        foodItemsSkipped++;
                    }
                }

                if (!itemsToSave.isEmpty()) {
                    List<FoodItem> savedItems = foodItemRepository.saveAll(itemsToSave);
                    for (int k = 0; k < savedItems.size(); k++) {
                        FoodItem saved = savedItems.get(k);
                        existingItemsBySeedKey.put(saved.getSeedKey(), saved);
                        if (Boolean.TRUE.equals(itemIsNew.get(k))) {
                            foodItemsCreated++;
                        } else {
                            foodItemsUpdated++;
                        }
                    }
                }
            } catch (RuntimeException ex) {
                log.warn("Partial seed failure for restaurant {} ({})", rb.restaurantSeedKey(), ex.getClass().getSimpleName());
                errors.add("Failed restaurant " + rb.restaurantSeedKey() + ": " + ex.getClass().getSimpleName());
            }
        }

        return new SeedReport(
                customersCreated,
                customersSkipped,
                ownersCreated,
                ownersSkipped,
                restaurantsCreated,
                restaurantsSkipped,
                restaurantsUpdated,
                menusCreated,
                menusSkipped,
                menusUpdated,
                foodItemsCreated,
                foodItemsSkipped,
                foodItemsUpdated,
                preservedUsers,
                preservedRestaurants,
                preservedMenus,
                preservedFoodItems,
                errors
        );
    }
}