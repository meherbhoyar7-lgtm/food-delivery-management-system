package com.fooddelivery.migration;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.location.IndianLocationDirectory;
import com.fooddelivery.location.IndianLocationDirectory.ResolvedLocation;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.seed.SeedDatasetCatalog;
import com.fooddelivery.seed.SeedDatasetCatalog.RestaurantBlueprint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/**
 * Idempotent migration & audit service that backfills structured location fields on existing
 * restaurants, validates owner/menu/food-item linkage, and flags unmappable addresses without guessing.
 */
@Service
public class RestaurantLocationMigrationService {

    public record UnmappedRestaurantRecord(
            String id,
            String restaurantName,
            String address,
            String ownerId,
            boolean active,
            String reason
    ) {
    }

    public record LocationMigrationReport(
            int totalRestaurantsScanned,
            int updatedCount,
            int alreadyConsistentCount,
            int unmappedCount,
            int missingOwnerLinks,
            Map<String, Integer> activeRestaurantsByCity,
            Map<String, Integer> foodItemsByCity,
            List<UnmappedRestaurantRecord> unmappedRestaurants
    ) {
    }

    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;
    private final MenuRepository menuRepository;
    private final FoodItemRepository foodItemRepository;

    public RestaurantLocationMigrationService(
            RestaurantRepository restaurantRepository,
            UserRepository userRepository,
            MenuRepository menuRepository,
            FoodItemRepository foodItemRepository
    ) {
        this.restaurantRepository = restaurantRepository;
        this.userRepository = userRepository;
        this.menuRepository = menuRepository;
        this.foodItemRepository = foodItemRepository;
    }

    public LocationMigrationReport migrateAndAuditAll() {
        List<Restaurant> allRestaurants = restaurantRepository.findAll();

        Map<String, RestaurantBlueprint> blueprintBySeedKey = new HashMap<>();
        for (RestaurantBlueprint bp : SeedDatasetCatalog.buildRestaurants()) {
            blueprintBySeedKey.put(bp.restaurantSeedKey(), bp);
        }

        Set<String> ownerIds = new HashSet<>();
        for (Restaurant r : allRestaurants) {
            if (r.getOwnerId() != null) {
                ownerIds.add(r.getOwnerId());
            }
        }
        Set<String> existingOwnerIds = new HashSet<>();
        if (!ownerIds.isEmpty()) {
            for (User u : userRepository.findAllById(ownerIds)) {
                if (u.getId() != null) {
                    existingOwnerIds.add(u.getId());
                }
            }
        }

        int updated = 0;
        int alreadyConsistent = 0;
        int missingOwnerLinks = 0;
        List<UnmappedRestaurantRecord> unmapped = new ArrayList<>();
        List<Restaurant> toSave = new ArrayList<>();

        Map<String, Integer> restaurantsByCity = new TreeMap<>();
        Map<String, String> restaurantCityById = new HashMap<>();

        for (Restaurant restaurant : allRestaurants) {
            if (restaurant.getOwnerId() == null || !existingOwnerIds.contains(restaurant.getOwnerId())) {
                missingOwnerLinks++;
            }

            ResolvedLocation target = resolveCanonicalTarget(restaurant, blueprintBySeedKey);
            if (target == null || target.city() == null || target.state() == null) {
                if (restaurant.getCity() != null && restaurant.getState() != null && restaurant.isActive()) {
                    restaurantsByCity.merge(restaurant.getCity(), 1, Integer::sum);
                    restaurantCityById.put(restaurant.getId(), restaurant.getCity());
                    alreadyConsistent++;
                } else {
                    unmapped.add(new UnmappedRestaurantRecord(
                            restaurant.getId(),
                            restaurant.getRestaurantName(),
                            restaurant.getAddress(),
                            restaurant.getOwnerId(),
                            restaurant.isActive(),
                            "Address cannot be confidently mapped to a supported city/state without guessing"
                    ));
                }
                continue;
            }

            if (needsLocationUpdate(restaurant, target)) {
                restaurant.assignLocation(
                        target.locality(),
                        target.city(),
                        target.state(),
                        target.country(),
                        target.postalCode(),
                        target.latitude(),
                        target.longitude()
                );
                toSave.add(restaurant);
                updated++;
            } else {
                alreadyConsistent++;
            }

            if (restaurant.isActive() && target.city() != null) {
                restaurantsByCity.merge(target.city(), 1, Integer::sum);
                restaurantCityById.put(restaurant.getId(), target.city());
            }
        }

        if (!toSave.isEmpty()) {
            restaurantRepository.saveAll(toSave);
        }

        // Count linked food items per mapped city via active menus
        Map<String, Integer> foodItemsByCity = new LinkedHashMap<>();
        for (String city : restaurantsByCity.keySet()) {
            foodItemsByCity.put(city, 0);
        }
        Set<String> activeMenuIds = new HashSet<>();
        for (Menu m : menuRepository.findAll()) {
            if (m.isActive() && m.getId() != null) {
                activeMenuIds.add(m.getId());
            }
        }
        for (FoodItem item : foodItemRepository.findAll()) {
            if (item.isAvailable() && activeMenuIds.contains(item.getMenuId())) {
                String city = restaurantCityById.get(item.getRestaurantId());
                if (city != null) {
                    foodItemsByCity.merge(city, 1, Integer::sum);
                }
            }
        }

        return new LocationMigrationReport(
                allRestaurants.size(),
                updated,
                alreadyConsistent,
                unmapped.size(),
                missingOwnerLinks,
                restaurantsByCity,
                foodItemsByCity,
                unmapped
        );
    }

    private ResolvedLocation resolveCanonicalTarget(
            Restaurant restaurant,
            Map<String, RestaurantBlueprint> blueprintBySeedKey
    ) {
        if (restaurant.getSeedKey() != null) {
            RestaurantBlueprint bp = blueprintBySeedKey.get(restaurant.getSeedKey());
            if (bp != null) {
                return new ResolvedLocation(
                        bp.locality(),
                        bp.city(),
                        bp.state(),
                        bp.country(),
                        bp.postalCode(),
                        bp.latitude(),
                        bp.longitude()
                );
            }
        }

        Optional<ResolvedLocation> strict = IndianLocationDirectory.resolveFromAddressStrict(restaurant.getAddress());
        if (strict.isPresent()) {
            return strict.get();
        }

        if (restaurant.getCity() != null && !restaurant.getCity().isBlank()) {
            return IndianLocationDirectory.resolveForSave(
                    restaurant.getAddress(),
                    restaurant.getLocality(),
                    restaurant.getCity(),
                    restaurant.getState(),
                    restaurant.getCountry(),
                    restaurant.getPostalCode(),
                    restaurant.getLatitude(),
                    restaurant.getLongitude()
            );
        }
        return null;
    }

    private static boolean needsLocationUpdate(Restaurant r, ResolvedLocation target) {
        return !Objects.equals(r.getLocality(), target.locality())
                || !Objects.equals(r.getCity(), target.city())
                || !Objects.equals(r.getState(), target.state())
                || !Objects.equals(r.getCountry(), target.country())
                || !Objects.equals(r.getPostalCode(), target.postalCode())
                || !Objects.equals(r.getLatitude(), target.latitude())
                || !Objects.equals(r.getLongitude(), target.longitude());
    }
}
