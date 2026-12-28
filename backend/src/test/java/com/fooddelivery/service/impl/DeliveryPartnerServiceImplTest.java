package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.CreateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryAvailabilityRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerStatusRequest;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.UserRepository;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class DeliveryPartnerServiceImplTest {

    private DeliveryPartnerRepository partnerRepository;
    private UserRepository userRepository;
    private DeliveryPartnerServiceImpl partnerService;

    private String partnerUserId;
    private String customerUserId;
    private String partnerId;

    @BeforeEach
    void setUp() {
        partnerRepository = mock(DeliveryPartnerRepository.class);
        userRepository = mock(UserRepository.class);
        partnerService = new DeliveryPartnerServiceImpl(partnerRepository, userRepository);

        partnerUserId = new ObjectId().toHexString();
        customerUserId = new ObjectId().toHexString();
        partnerId = new ObjectId().toHexString();

        when(partnerRepository.save(any(DeliveryPartner.class))).thenAnswer(inv -> {
            DeliveryPartner p = inv.getArgument(0);
            if (p.getId() == null) {
                ReflectionTestUtils.setField(p, "id", partnerId);
            }
            return p;
        });
    }

    @Test
    void createsRetrievesUpdatesOwnProfileAndRejectsCustomerRoleAndDuplicates() {
        User dpUser = User.createWithRole(
                "Vikram Nair", "vikram@delivery.com", "hash", "+91 9811223344", Role.DELIVERY_PARTNER, true
        );
        ReflectionTestUtils.setField(dpUser, "id", partnerUserId);
        User customerUser = User.createCustomer("Customer", "cust@test.com", "hash", "+91 9800000000");
        ReflectionTestUtils.setField(customerUser, "id", customerUserId);

        when(userRepository.findById(partnerUserId)).thenReturn(Optional.of(dpUser));
        when(userRepository.findById(customerUserId)).thenReturn(Optional.of(customerUser));
        when(partnerRepository.existsByUserId(partnerUserId)).thenReturn(false);

        DeliveryPartnerResponse created = partnerService.createProfile(
                partnerUserId,
                new CreateDeliveryPartnerProfileRequest(null, null, VehicleType.BIKE, "ka01ab1234", "Bengaluru")
        );
        assertThat(created.profileStatus()).isEqualTo(DeliveryPartnerProfileStatus.PENDING_VERIFICATION);
        assertThat(created.availabilityStatus()).isEqualTo(DeliveryAvailabilityStatus.OFFLINE);
        assertThat(created.vehicleNumber()).isEqualTo("KA01AB1234");
        assertThat(created.fullName()).isEqualTo("Vikram Nair");

        // Customer blocked from creating delivery profile -> 403
        assertThatThrownBy(() -> partnerService.createProfile(
                customerUserId,
                new CreateDeliveryPartnerProfileRequest(null, null, VehicleType.BICYCLE, null, null)))
                .isInstanceOf(ForbiddenOperationException.class);

        // Duplicate profile blocked -> 409
        when(partnerRepository.existsByUserId(partnerUserId)).thenReturn(true);
        assertThatThrownBy(() -> partnerService.createProfile(
                partnerUserId,
                new CreateDeliveryPartnerProfileRequest(null, null, VehicleType.BIKE, null, null)))
                .isInstanceOf(ResourceConflictException.class);

        // Retrieve & update own profile cleanly without elevating profileStatus
        DeliveryPartner saved = DeliveryPartner.registerProfile(
                partnerUserId, "Vikram Nair", "+91 9811223344", VehicleType.BIKE, "KA01AB1234", "Bengaluru"
        );
        ReflectionTestUtils.setField(saved, "id", partnerId);
        when(partnerRepository.findByUserId(partnerUserId)).thenReturn(Optional.of(saved));

        assertThat(partnerService.getOwnProfile(partnerUserId).id()).isEqualTo(partnerId);
        DeliveryPartnerResponse updated = partnerService.updateOwnProfile(
                partnerUserId,
                new UpdateDeliveryPartnerProfileRequest("Vikram N.", "+91 9811223355", VehicleType.EV_SCOOTER, "KA01EV9999", "Bengaluru")
        );
        assertThat(updated.vehicleType()).isEqualTo(VehicleType.EV_SCOOTER);
        assertThat(updated.profileStatus()).isEqualTo(DeliveryPartnerProfileStatus.PENDING_VERIFICATION);
    }

    @Test
    void enforcesAvailabilityTogglesBusyGuardAndAdminSuspensionRules() {
        DeliveryPartner partner = DeliveryPartner.registerProfile(
                partnerUserId, "Vikram Nair", "+91 9811223344", VehicleType.BIKE, "KA01AB1234", "Bengaluru"
        );
        ReflectionTestUtils.setField(partner, "id", partnerId);
        when(partnerRepository.findByUserId(partnerUserId)).thenReturn(Optional.of(partner));
        when(partnerRepository.findById(partnerId)).thenReturn(Optional.of(partner));

        // PENDING_VERIFICATION partner cannot become AVAILABLE
        assertThatThrownBy(() -> partnerService.updateAvailability(
                partnerUserId, new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.AVAILABLE)))
                .isInstanceOf(ResourceConflictException.class);

        // Cannot send BUSY manually
        assertThatThrownBy(() -> partnerService.updateAvailability(
                partnerUserId, new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.BUSY)))
                .isInstanceOf(InvalidRequestException.class);

        // Admin activates partner -> partner toggles AVAILABLE <-> OFFLINE
        DeliveryPartnerResponse activated = partnerService.updatePartnerProfileStatus(
                partnerId, new UpdateDeliveryPartnerStatusRequest(DeliveryPartnerProfileStatus.ACTIVE, "Verified")
        );
        assertThat(activated.profileStatus()).isEqualTo(DeliveryPartnerProfileStatus.ACTIVE);

        DeliveryPartnerResponse available = partnerService.updateAvailability(
                partnerUserId, new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.AVAILABLE)
        );
        assertThat(available.availabilityStatus()).isEqualTo(DeliveryAvailabilityStatus.AVAILABLE);

        DeliveryPartnerResponse offline = partnerService.updateAvailability(
                partnerUserId, new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.OFFLINE)
        );
        assertThat(offline.availabilityStatus()).isEqualTo(DeliveryAvailabilityStatus.OFFLINE);

        // Busy partner with active assignment cannot switch availability or be suspended until reassigned
        ReflectionTestUtils.setField(partner, "availabilityStatus", DeliveryAvailabilityStatus.BUSY);
        ReflectionTestUtils.setField(partner, "currentAssignedOrderId", "order-1");
        assertThatThrownBy(() -> partnerService.updateAvailability(
                partnerUserId, new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.OFFLINE)))
                .isInstanceOf(ResourceConflictException.class);
        assertThatThrownBy(() -> partnerService.updatePartnerProfileStatus(
                partnerId, new UpdateDeliveryPartnerStatusRequest(DeliveryPartnerProfileStatus.SUSPENDED, "Suspend")))
                .isInstanceOf(ResourceConflictException.class);

        // When unbusy, Admin suspending partner automatically forces AVAILABLE -> OFFLINE and blocks turning AVAILABLE
        ReflectionTestUtils.setField(partner, "currentAssignedOrderId", null);
        partner.updateSelfAvailability(DeliveryAvailabilityStatus.AVAILABLE);
        DeliveryPartnerResponse suspended = partnerService.updatePartnerProfileStatus(
                partnerId, new UpdateDeliveryPartnerStatusRequest(DeliveryPartnerProfileStatus.SUSPENDED, "Policy violation")
        );
        assertThat(suspended.profileStatus()).isEqualTo(DeliveryPartnerProfileStatus.SUSPENDED);
        assertThat(suspended.availabilityStatus()).isEqualTo(DeliveryAvailabilityStatus.OFFLINE);

        assertThatThrownBy(() -> partnerService.updateAvailability(
                partnerUserId, new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.AVAILABLE)))
                .isInstanceOf(ResourceConflictException.class);
    }
}
