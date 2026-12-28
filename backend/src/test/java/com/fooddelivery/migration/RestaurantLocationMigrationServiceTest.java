package com.fooddelivery.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import java.time.LocalTime;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class RestaurantLocationMigrationServiceTest {

    @Test
    void migratesMappableRestaurantsAndFlagsAmbiguousAddressesWithoutGuessing() {
        RestaurantRepository restaurantRepository = mock(RestaurantRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        MenuRepository menuRepository = mock(MenuRepository.class);
        FoodItemRepository foodItemRepository = mock(FoodItemRepository.class);

        String ownerId = new ObjectId().toHexString();
        User owner = User.createWithRole("Owner", "o@test.com", "hash", "+91 9000011111", Role.RESTAURANT, true);
        ReflectionTestUtils.setField(owner, "id", ownerId);

        Restaurant demoMumbai = Restaurant.create(
                ownerId, "Bandra Gelato", "Desc", List.of("Desserts"),
                "Pali Hill Road, Bandra West, Mumbai", "+91 22 40000001", "k@demo.com",
                LocalTime.of(10, 0), LocalTime.of(23, 0), true
        );
        ReflectionTestUtils.setField(demoMumbai, "id", new ObjectId().toHexString());
        demoMumbai.assignSeedKey("craveroute-demo-v1:restaurant:050");

        Restaurant ambiguous = Restaurant.create(
                ownerId, "Spice Garden Kitchen", "Desc", List.of("Indian"),
                "42", "+91 9876543210", "contact@spicegarden.example.com",
                LocalTime.of(9, 0), LocalTime.of(23, 0), true
        );
        ReflectionTestUtils.setField(ambiguous, "id", new ObjectId().toHexString());

        when(restaurantRepository.findAll()).thenReturn(List.of(demoMumbai, ambiguous));
        when(userRepository.findAllById(List.of(ownerId))).thenReturn(List.of(owner));
        when(userRepository.findAllById(org.mockito.ArgumentMatchers.anyIterable())).thenReturn(List.of(owner));
        when(menuRepository.findAll()).thenReturn(List.of());
        when(foodItemRepository.findAll()).thenReturn(List.of());

        RestaurantLocationMigrationService service = new RestaurantLocationMigrationService(
                restaurantRepository, userRepository, menuRepository, foodItemRepository
        );
        RestaurantLocationMigrationService.LocationMigrationReport report = service.migrateAndAuditAll();

        assertThat(report.totalRestaurantsScanned()).isEqualTo(2);
        assertThat(report.updatedCount()).isEqualTo(1);
        assertThat(report.unmappedCount()).isEqualTo(1);
        assertThat(report.missingOwnerLinks()).isZero();
        assertThat(demoMumbai.getCity()).isEqualTo("Mumbai");
        assertThat(demoMumbai.getState()).isEqualTo("Maharashtra");
        assertThat(demoMumbai.getCountry()).isEqualTo("India");
        assertThat(ambiguous.getCity()).isNull();
        assertThat(report.unmappedRestaurants().get(0).restaurantName()).isEqualTo("Spice Garden Kitchen");

        verify(restaurantRepository).saveAll(List.of(demoMumbai));
    }
}
