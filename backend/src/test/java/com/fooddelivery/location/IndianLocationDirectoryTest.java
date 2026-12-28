package com.fooddelivery.location;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class IndianLocationDirectoryTest {

    @Test
    void directoryContainsAll12SupportedCitiesAndValidCoordinates() {
        List<String> expectedCities = List.of(
                "Bengaluru", "Hyderabad", "Vijayawada", "Guntur", "Chennai", "Mumbai",
                "Delhi", "Pune", "Kolkata", "Visakhapatnam", "Kochi", "Jaipur"
        );

        List<IndianLocationDirectory.LocationHub> hubs = IndianLocationDirectory.getAllHubs();
        assertThat(hubs).hasSize(48);

        Set<String> cities = hubs.stream()
                .map(IndianLocationDirectory.LocationHub::city)
                .collect(Collectors.toSet());
        assertThat(cities).containsExactlyInAnyOrderElementsOf(expectedCities);

        for (IndianLocationDirectory.LocationHub hub : hubs) {
            assertThat(hub.locality()).isNotBlank();
            assertThat(hub.state()).isNotBlank();
            assertThat(hub.country()).isEqualTo("India");
            assertThat(hub.postalCode()).matches("^[0-9]{6}$");
            assertThat(hub.latitude()).isBetween(6.0, 38.0);
            assertThat(hub.longitude()).isBetween(68.0, 98.0);
        }
    }

    @Test
    void strictAddressResolutionNormalizesKnownCitiesAndNeverGuessesAmbiguousAddresses() {
        assertThat(IndianLocationDirectory.normalizeCity("bangalore")).isEqualTo("Bengaluru");
        assertThat(IndianLocationDirectory.normalizeCity("Bombay")).isEqualTo("Mumbai");
        assertThat(IndianLocationDirectory.normalizeCity("vizag")).isEqualTo("Visakhapatnam");

        var mumbai = IndianLocationDirectory.resolveFromAddressStrict("Pali Hill Road, Bandra West, Mumbai");
        assertThat(mumbai).isPresent();
        assertThat(mumbai.get().city()).isEqualTo("Mumbai");
        assertThat(mumbai.get().state()).isEqualTo("Maharashtra");
        assertThat(mumbai.get().locality()).isEqualTo("Bandra West");
        assertThat(mumbai.get().country()).isEqualTo("India");
        assertThat(mumbai.get().postalCode()).isEqualTo("400050");

        // Ambiguous or incomplete addresses must NEVER be guessed
        assertThat(IndianLocationDirectory.resolveFromAddressStrict("42")).isEmpty();
        assertThat(IndianLocationDirectory.resolveFromAddressStrict("42 MG Road")).isEmpty();
    }
}
