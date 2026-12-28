package com.fooddelivery.domain.model;

import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent restaurant profile stored in the {@code restaurants} MongoDB collection.
 */
@Document(collection = "restaurants")
@CompoundIndex(name = "idx_restaurants_active_accepting", def = "{'active': 1, 'acceptingOrders': 1}")
@CompoundIndex(name = "idx_restaurants_city_state_active", def = "{'city': 1, 'state': 1, 'active': 1, 'acceptingOrders': 1}")
@CompoundIndex(name = "idx_restaurants_city_suspended_active", def = "{'city': 1, 'adminSuspended': 1, 'active': 1, 'acceptingOrders': 1}")
public class Restaurant extends BaseDocument {

    @Indexed
    private String ownerId;

    @Indexed
    private String restaurantName;

    private String description;

    @Indexed
    private List<String> cuisineTypes = new ArrayList<>();

    private String address;

    @Indexed
    private String locality;

    @Indexed
    private String city;

    @Indexed
    private String state;

    private String country;

    private String postalCode;

    private Double latitude;

    private Double longitude;

    private String contactNumber;

    private String email;

    private LocalTime openingTime;

    private LocalTime closingTime;

    private double averageRating;

    private boolean active;

    private boolean acceptingOrders;

    private boolean adminSuspended = false;

    private String suspensionReason;

    private Instant suspendedAt;

    private String suspendedByAdminId;

    private String imageUrl;

    protected Restaurant() {
    }

    private Restaurant(
            String ownerId,
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            boolean acceptingOrders
    ) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId must not be null");
        this.averageRating = 0.0;
        this.active = true;
        updateDetails(
                restaurantName,
                description,
                cuisineTypes,
                address,
                contactNumber,
                email,
                openingTime,
                closingTime,
                acceptingOrders
        );
    }

    public static Restaurant create(
            String ownerId,
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            boolean acceptingOrders
    ) {
        return new Restaurant(
                ownerId,
                restaurantName,
                description,
                cuisineTypes,
                address,
                contactNumber,
                email,
                openingTime,
                closingTime,
                acceptingOrders
        );
    }

    public void updateDetails(
            String restaurantName,
            String description,
            List<String> cuisineTypes,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            boolean acceptingOrders
    ) {
        this.restaurantName = Objects.requireNonNull(restaurantName, "restaurantName must not be null").trim();
        this.description = description != null ? description.trim() : "";
        this.cuisineTypes = normalizeCuisines(cuisineTypes);
        this.address = Objects.requireNonNull(address, "address must not be null").trim();
        this.contactNumber = Objects.requireNonNull(contactNumber, "contactNumber must not be null").trim();
        this.email = User.normalizeEmail(email);
        this.openingTime = Objects.requireNonNull(openingTime, "openingTime must not be null");
        this.closingTime = Objects.requireNonNull(closingTime, "closingTime must not be null");
        this.acceptingOrders = acceptingOrders;
    }

    public void updateAcceptingOrders(boolean acceptingOrders) {
        this.acceptingOrders = acceptingOrders;
    }

    public void assignImageUrl(String imageUrl) {
        this.imageUrl = imageUrl != null ? imageUrl.trim() : "";
    }

    public void assignLocation(
            String locality,
            String city,
            String state,
            String country,
            String postalCode,
            Double latitude,
            Double longitude
    ) {
        this.locality = trimOrNull(locality);
        this.city = trimOrNull(city);
        this.state = trimOrNull(state);
        this.country = trimOrNull(country);
        this.postalCode = trimOrNull(postalCode);
        this.latitude = latitude;
        this.longitude = longitude;
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public void assignSeedRating(double rating) {
        if (rating < 0.0 || rating > 5.0) {
            throw new IllegalArgumentException("rating must be between 0.0 and 5.0");
        }
        this.averageRating = rating;
    }

    public void deactivate() {
        this.active = false;
        this.acceptingOrders = false;
    }

    public void activateByAdmin(boolean acceptingOrders) {
        this.active = true;
        if (!this.adminSuspended) {
            this.acceptingOrders = acceptingOrders;
        }
    }

    public void suspendByAdmin(String adminUserId, String reason, Instant at) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("suspension reason must not be blank");
        }
        this.adminSuspended = true;
        this.acceptingOrders = false;
        this.suspensionReason = reason.trim();
        this.suspendedAt = Objects.requireNonNull(at, "suspendedAt must not be null");
        this.suspendedByAdminId = Objects.requireNonNull(adminUserId, "adminUserId must not be null");
    }

    public void reinstateByAdmin(boolean acceptingOrders) {
        this.adminSuspended = false;
        this.suspensionReason = null;
        this.suspendedAt = null;
        this.suspendedByAdminId = null;
        if (this.active) {
            this.acceptingOrders = acceptingOrders;
        }
    }

    public boolean isOwnedBy(String userId) {
        return ownerId != null && ownerId.equals(userId);
    }

    private static List<String> normalizeCuisines(List<String> rawCuisines) {
        if (rawCuisines == null) {
            return new ArrayList<>();
        }
        List<String> normalized = new ArrayList<>();
        for (String cuisine : rawCuisines) {
            if (cuisine != null && !cuisine.isBlank()) {
                normalized.add(cuisine.trim().toLowerCase(Locale.ROOT));
            }
        }
        return normalized;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getCuisineTypes() {
        return Collections.unmodifiableList(cuisineTypes);
    }

    public String getAddress() {
        return address;
    }

    public String getLocality() {
        return locality;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public String getCountry() {
        return country;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public String getEmail() {
        return email;
    }

    public LocalTime getOpeningTime() {
        return openingTime;
    }

    public LocalTime getClosingTime() {
        return closingTime;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isAcceptingOrders() {
        return acceptingOrders;
    }

    public boolean isAdminSuspended() {
        return adminSuspended;
    }

    public String getSuspensionReason() {
        return suspensionReason;
    }

    public Instant getSuspendedAt() {
        return suspendedAt;
    }

    public String getSuspendedByAdminId() {
        return suspendedByAdminId;
    }

    public String getImageUrl() {
        return imageUrl;
    }
}
