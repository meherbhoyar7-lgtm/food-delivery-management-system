package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.CreateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryAvailabilityRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerStatusRequest;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.DeliveryPartnerService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements delivery partner profile onboarding, strict self-service availability rules,
 * and administrative approval/suspension workflows.
 */
@Service
public class DeliveryPartnerServiceImpl implements DeliveryPartnerService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryPartnerServiceImpl.class);

    private final DeliveryPartnerRepository deliveryPartnerRepository;
    private final UserRepository userRepository;

    public DeliveryPartnerServiceImpl(
            DeliveryPartnerRepository deliveryPartnerRepository,
            UserRepository userRepository
    ) {
        this.deliveryPartnerRepository = deliveryPartnerRepository;
        this.userRepository = userRepository;
    }

    @Override
    public DeliveryPartnerResponse createProfile(String userId, CreateDeliveryPartnerProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user account was not found."));
        if (user.getRole() != Role.DELIVERY_PARTNER) {
            throw new ForbiddenOperationException("Only DELIVERY_PARTNER accounts may create a delivery profile.");
        }
        if (!user.isActive()) {
            throw new ResourceConflictException("Inactive accounts cannot create a delivery partner profile.");
        }
        if (deliveryPartnerRepository.existsByUserId(userId)) {
            throw new ResourceConflictException("Delivery partner profile already exists for this user.");
        }

        String effectiveName = (request.fullName() != null && !request.fullName().isBlank())
                ? request.fullName().trim()
                : user.getFullName();
        String effectivePhone = (request.phoneNumber() != null && !request.phoneNumber().isBlank())
                ? request.phoneNumber().trim()
                : user.getPhoneNumber();

        DeliveryPartner profile = DeliveryPartner.registerProfile(
                userId,
                effectiveName,
                effectivePhone,
                request.vehicleType(),
                request.vehicleNumber(),
                request.serviceCity()
        );

        DeliveryPartner saved;
        try {
            saved = deliveryPartnerRepository.save(profile);
        } catch (DuplicateKeyException ex) {
            throw new ResourceConflictException("Delivery partner profile already exists for this user.");
        }

        log.info("Delivery partner profile registered partnerId={} userId={}", saved.getId(), userId);
        return DeliveryPartnerResponse.from(saved);
    }

    @Override
    public DeliveryPartnerResponse getOwnProfile(String userId) {
        DeliveryPartner partner = requirePartnerByUserId(userId);
        return DeliveryPartnerResponse.from(partner);
    }

    @Override
    public DeliveryPartnerResponse updateOwnProfile(String userId, UpdateDeliveryPartnerProfileRequest request) {
        DeliveryPartner partner = requirePartnerByUserId(userId);
        if (!partner.isOwnedByUser(userId)) {
            throw new ForbiddenOperationException("You do not have permission to update this delivery profile.");
        }
        partner.updatePermittedDetails(
                request.fullName(),
                request.phoneNumber(),
                request.vehicleType(),
                request.vehicleNumber(),
                request.serviceCity()
        );
        DeliveryPartner saved = saveWithConflictHandling(partner);
        return DeliveryPartnerResponse.from(saved);
    }

    @Override
    public DeliveryPartnerResponse updateAvailability(String userId, UpdateDeliveryAvailabilityRequest request) {
        DeliveryAvailabilityStatus target = request.availabilityStatus();
        if (target != DeliveryAvailabilityStatus.AVAILABLE && target != DeliveryAvailabilityStatus.OFFLINE) {
            throw new InvalidRequestException("Availability can only be toggled to AVAILABLE or OFFLINE.");
        }

        DeliveryPartner partner = requirePartnerByUserId(userId);
        if (partner.getProfileStatus() != DeliveryPartnerProfileStatus.ACTIVE) {
            throw new ResourceConflictException(
                    "Delivery partner profile must be ACTIVE before changing availability (current: "
                            + partner.getProfileStatus() + ")."
            );
        }
        if (partner.hasActiveAssignment()) {
            throw new ResourceConflictException(
                    "Cannot manually change availability while assigned to an active delivery."
            );
        }

        partner.updateSelfAvailability(target);
        DeliveryPartner saved = saveWithConflictHandling(partner);
        log.info("Updated availability partnerId={} availability={}", saved.getId(), target);
        return DeliveryPartnerResponse.from(saved);
    }

    @Override
    public PagedResponse<DeliveryPartnerResponse> getAllPartners(
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<DeliveryPartner> partners = deliveryPartnerRepository.findPartnersForAdmin(
                profileStatus, availabilityStatus, pageable
        );
        return PagedResponse.from(partners.map(DeliveryPartnerResponse::from));
    }

    @Override
    public PagedResponse<DeliveryPartnerResponse> getAllPartners(
            String keyword,
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            int page,
            int size
    ) {
        if (keyword == null || keyword.isBlank()) {
            return getAllPartners(profileStatus, availabilityStatus, page, size);
        }
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<DeliveryPartner> partners = deliveryPartnerRepository.findPartnersForAdmin(
                keyword, profileStatus, availabilityStatus, pageable
        );
        return PagedResponse.from(partners.map(DeliveryPartnerResponse::from));
    }

    @Override
    public DeliveryPartnerResponse getPartnerById(String partnerId) {
        ObjectIdValidator.validate(partnerId, "delivery partner");
        DeliveryPartner partner = deliveryPartnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found."));
        return DeliveryPartnerResponse.from(partner);
    }

    @Override
    public DeliveryPartnerResponse updatePartnerProfileStatus(
            String partnerId,
            UpdateDeliveryPartnerStatusRequest request
    ) {
        ObjectIdValidator.validate(partnerId, "delivery partner");
        DeliveryPartner partner = deliveryPartnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found."));

        if (request.profileStatus() == DeliveryPartnerProfileStatus.SUSPENDED && partner.hasActiveAssignment()) {
            throw new ResourceConflictException(
                    "Cannot suspend a partner with an active assignment. Reassign or complete the delivery first."
            );
        }

        partner.updateProfileStatusByAdmin(request.profileStatus(), request.reason());
        DeliveryPartner saved = saveWithConflictHandling(partner);
        log.info("Admin updated delivery partner status partnerId={} status={}",
                saved.getId(), saved.getProfileStatus());
        return DeliveryPartnerResponse.from(saved);
    }

    private DeliveryPartner requirePartnerByUserId(String userId) {
        return deliveryPartnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Delivery partner profile not found for this account."
                ));
    }

    private DeliveryPartner saveWithConflictHandling(DeliveryPartner partner) {
        try {
            return deliveryPartnerRepository.save(partner);
        } catch (OptimisticLockingFailureException ex) {
            throw new ResourceConflictException(
                    "Delivery partner profile was modified concurrently. Please refresh and retry."
            );
        }
    }
}
