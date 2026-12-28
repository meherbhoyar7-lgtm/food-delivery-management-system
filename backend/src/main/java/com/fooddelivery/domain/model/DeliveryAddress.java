package com.fooddelivery.domain.model;

import java.util.Objects;

/**
 * Immutable embedded delivery address snapshot captured at checkout so later account edits
 * never alter historical order records. Does not store location coordinates.
 */
public class DeliveryAddress {

    private String recipientName;
    private String contactPhone;
    private String addressLine1;
    private String addressLine2;
    private String locality;
    private String city;
    private String state;
    private String postalCode;
    private String country;

    protected DeliveryAddress() {
    }

    private DeliveryAddress(
            String recipientName,
            String contactPhone,
            String addressLine1,
            String addressLine2,
            String locality,
            String city,
            String state,
            String postalCode,
            String country
    ) {
        this.recipientName = Objects.requireNonNull(recipientName, "recipientName must not be null").trim();
        this.contactPhone = Objects.requireNonNull(contactPhone, "contactPhone must not be null").trim();
        this.addressLine1 = Objects.requireNonNull(addressLine1, "addressLine1 must not be null").trim();
        this.addressLine2 = trimToEmpty(addressLine2);
        this.locality = trimToEmpty(locality);
        this.city = Objects.requireNonNull(city, "city must not be null").trim();
        this.state = Objects.requireNonNull(state, "state must not be null").trim();
        this.postalCode = Objects.requireNonNull(postalCode, "postalCode must not be null").trim();
        String normalizedCountry = country != null ? country.trim() : "";
        this.country = normalizedCountry.isEmpty() ? "India" : normalizedCountry;
    }

    public static DeliveryAddress snapshot(
            String recipientName,
            String contactPhone,
            String addressLine1,
            String addressLine2,
            String locality,
            String city,
            String state,
            String postalCode,
            String country
    ) {
        return new DeliveryAddress(
                recipientName,
                contactPhone,
                addressLine1,
                addressLine2,
                locality,
                city,
                state,
                postalCode,
                country
        );
    }

    private static String trimToEmpty(String value) {
        return value != null ? value.trim() : "";
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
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

    public String getPostalCode() {
        return postalCode;
    }

    public String getCountry() {
        return country;
    }
}
