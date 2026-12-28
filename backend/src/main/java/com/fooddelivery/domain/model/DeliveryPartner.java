package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.VehicleType;
import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent delivery partner profile stored in {@code delivery_partners}.
 * Linked 1-to-1 with an authenticated {@link User} carrying {@code Role.DELIVERY_PARTNER}.
 */
@Document(collection = "delivery_partners")
@CompoundIndex(
        name = "idx_partners_eligibility",
        def = "{'profileStatus': 1, 'availabilityStatus': 1, 'lastAssignedAt': 1}"
)
public class DeliveryPartner extends BaseDocument {

    public static final Comparator<DeliveryPartner> LEAST_RECENTLY_ASSIGNED_ORDER = Comparator
            .comparing(DeliveryPartner::getLastAssignedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(DeliveryPartner::getId, Comparator.nullsLast(String::compareTo));

    @Indexed(unique = true)
    private String userId;

    private String fullName;

    private String phoneNumber;

    private VehicleType vehicleType;

    private String vehicleNumber;

    @Indexed
    private String serviceCity;

    private DeliveryPartnerProfileStatus profileStatus;

    private DeliveryAvailabilityStatus availabilityStatus;

    @Indexed(sparse = true)
    private String currentAssignedOrderId;

    private Instant lastAssignedAt;

    private long totalDeliveriesCompleted;

    private String statusReason;

    @Version
    private Long version;

    protected DeliveryPartner() {
    }

    private DeliveryPartner(
            String userId,
            String fullName,
            String phoneNumber,
            VehicleType vehicleType,
            String vehicleNumber,
            String serviceCity
    ) {
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.profileStatus = DeliveryPartnerProfileStatus.PENDING_VERIFICATION;
        this.availabilityStatus = DeliveryAvailabilityStatus.OFFLINE;
        this.totalDeliveriesCompleted = 0L;
        updatePermittedDetails(fullName, phoneNumber, vehicleType, vehicleNumber, serviceCity);
    }

    public static DeliveryPartner registerProfile(
            String userId,
            String fullName,
            String phoneNumber,
            VehicleType vehicleType,
            String vehicleNumber,
            String serviceCity
    ) {
        return new DeliveryPartner(userId, fullName, phoneNumber, vehicleType, vehicleNumber, serviceCity);
    }

    public void updatePermittedDetails(
            String fullName,
            String phoneNumber,
            VehicleType vehicleType,
            String vehicleNumber,
            String serviceCity
    ) {
        this.fullName = Objects.requireNonNull(fullName, "fullName must not be null").trim();
        this.phoneNumber = Objects.requireNonNull(phoneNumber, "phoneNumber must not be null").trim();
        this.vehicleType = Objects.requireNonNull(vehicleType, "vehicleType must not be null");
        this.vehicleNumber = normalizeOptionalUppercase(vehicleNumber);
        this.serviceCity = normalizeOptional(serviceCity);
    }

    public void updateProfileStatusByAdmin(DeliveryPartnerProfileStatus targetStatus, String reason) {
        this.profileStatus = Objects.requireNonNull(targetStatus, "targetStatus must not be null");
        this.statusReason = normalizeOptional(reason);
        if (targetStatus != DeliveryPartnerProfileStatus.ACTIVE
                && this.availabilityStatus == DeliveryAvailabilityStatus.AVAILABLE) {
            this.availabilityStatus = DeliveryAvailabilityStatus.OFFLINE;
        }
    }

    public void updateSelfAvailability(DeliveryAvailabilityStatus requestedStatus) {
        this.availabilityStatus = Objects.requireNonNull(requestedStatus, "requestedStatus must not be null");
    }

    public boolean isOwnedByUser(String candidateUserId) {
        return userId != null && userId.equals(candidateUserId);
    }

    public boolean isEligibleForAssignment() {
        return profileStatus == DeliveryPartnerProfileStatus.ACTIVE
                && availabilityStatus == DeliveryAvailabilityStatus.AVAILABLE
                && currentAssignedOrderId == null;
    }

    public boolean hasActiveAssignment() {
        return currentAssignedOrderId != null || availabilityStatus == DeliveryAvailabilityStatus.BUSY;
    }

    private static String normalizeOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }

    private static String normalizeOptionalUppercase(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    public String getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public String getServiceCity() {
        return serviceCity;
    }

    public DeliveryPartnerProfileStatus getProfileStatus() {
        return profileStatus;
    }

    public DeliveryAvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    public String getCurrentAssignedOrderId() {
        return currentAssignedOrderId;
    }

    public Instant getLastAssignedAt() {
        return lastAssignedAt;
    }

    public long getTotalDeliveriesCompleted() {
        return totalDeliveriesCompleted;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public Long getVersion() {
        return version;
    }
}
