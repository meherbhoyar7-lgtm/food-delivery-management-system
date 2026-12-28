package com.fooddelivery.service;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.dto.request.CreateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryAvailabilityRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerStatusRequest;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.dto.response.PagedResponse;

/**
 * Service contract managing delivery partner onboarding, self-service availability, and admin governance.
 */
public interface DeliveryPartnerService {

    DeliveryPartnerResponse createProfile(String userId, CreateDeliveryPartnerProfileRequest request);

    DeliveryPartnerResponse getOwnProfile(String userId);

    DeliveryPartnerResponse updateOwnProfile(String userId, UpdateDeliveryPartnerProfileRequest request);

    DeliveryPartnerResponse updateAvailability(String userId, UpdateDeliveryAvailabilityRequest request);

    PagedResponse<DeliveryPartnerResponse> getAllPartners(
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            int page,
            int size
    );

    PagedResponse<DeliveryPartnerResponse> getAllPartners(
            String keyword,
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            int page,
            int size
    );

    DeliveryPartnerResponse getPartnerById(String partnerId);

    DeliveryPartnerResponse updatePartnerProfileStatus(
            String partnerId,
            UpdateDeliveryPartnerStatusRequest request
    );
}
