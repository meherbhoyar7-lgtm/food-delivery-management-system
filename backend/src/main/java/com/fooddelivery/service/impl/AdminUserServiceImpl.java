package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.AdminUpdateUserStatusRequest;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.AdminUserService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements safe administrative user oversight without exposing credentials or permitting
 * admin self-lockout / last-admin deactivation.
 */
@Service
public class AdminUserServiceImpl implements AdminUserService {

    private final UserRepository userRepository;
    private final ObjectProvider<AdminAuditService> auditServiceProvider;

    public AdminUserServiceImpl(UserRepository userRepository) {
        this(userRepository, null);
    }

    @Autowired
    public AdminUserServiceImpl(
            UserRepository userRepository,
            ObjectProvider<AdminAuditService> auditServiceProvider
    ) {
        this.userRepository = userRepository;
        this.auditServiceProvider = auditServiceProvider;
    }

    @Override
    public PagedResponse<UserResponse> getUsers(String keyword, Role role, Boolean active, int page, int size) {
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<User> users = userRepository.findUsersForAdmin(keyword, role, active, pageable);
        return PagedResponse.from(users.map(UserResponse::from));
    }

    @Override
    public UserResponse getUserById(String userId) {
        ObjectIdValidator.validate(userId, "user");
        User user = userRepository.findById(userId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return UserResponse.from(user);
    }

    @Override
    public UserResponse updateUserActiveStatus(
            String adminUserId,
            String userId,
            AdminUpdateUserStatusRequest request
    ) {
        ObjectIdValidator.validate(userId, "user");
        String trimmedTargetId = userId.trim();
        User target = userRepository.findById(trimmedTargetId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        boolean desiredActive = Boolean.TRUE.equals(request.active());
        boolean previousActive = target.isActive();

        if (!desiredActive && trimmedTargetId.equals(adminUserId)) {
            recordAudit(adminUserId, trimmedTargetId, false, "Blocked self-deactivation",
                    Map.of("targetRole", target.getRole().name()));
            throw new ResourceConflictException("Administrators cannot deactivate their own active account.");
        }

        if (!desiredActive && target.getRole() == Role.ADMIN && previousActive) {
            long activeAdminCount = userRepository.countByRoleAndActiveTrue(Role.ADMIN);
            if (activeAdminCount <= 1L) {
                recordAudit(adminUserId, trimmedTargetId, false, "Blocked last active admin deactivation",
                        Map.of("targetRole", target.getRole().name()));
                throw new ResourceConflictException(
                        "Cannot deactivate the last remaining active administrator account."
                );
            }
        }

        if (desiredActive) {
            target.activate();
        } else {
            target.deactivate();
        }

        User saved = userRepository.save(target);
        String summary = (request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : (desiredActive ? "Account activated by administrator" : "Account deactivated by administrator");

        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("previousActive", String.valueOf(previousActive));
        metadata.put("newActive", String.valueOf(saved.isActive()));
        metadata.put("targetRole", saved.getRole().name());
        recordAudit(adminUserId, saved.getId(), true, summary, metadata);

        return UserResponse.from(saved);
    }

    private void recordAudit(
            String adminUserId,
            String targetUserId,
            boolean success,
            String summary,
            Map<String, String> metadata
    ) {
        if (auditServiceProvider != null) {
            auditServiceProvider.ifAvailable(svc -> svc.recordAction(
                    adminUserId,
                    AdminAuditActionType.USER_STATUS_UPDATED,
                    "USER",
                    targetUserId,
                    success,
                    summary,
                    metadata
            ));
        }
    }
}
