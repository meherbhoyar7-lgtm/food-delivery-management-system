package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.AddToCartRequest;
import com.fooddelivery.dto.request.AdminReinstateRestaurantRequest;
import com.fooddelivery.dto.request.AdminSuspendRestaurantRequest;
import com.fooddelivery.dto.request.AdminUpdateRestaurantStatusRequest;
import com.fooddelivery.dto.request.AdminUpdateUserStatusRequest;
import com.fooddelivery.dto.request.RestaurantStatusRequest;
import com.fooddelivery.dto.response.AdminRestaurantResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.CartRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.AdminAuditService;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class AdminUserAndRestaurantServiceTest {

    private UserRepository userRepository;
    private RestaurantRepository restaurantRepository;
    private MenuRepository menuRepository;
    private FoodItemRepository foodItemRepository;
    private CartRepository cartRepository;
    private AdminAuditService auditService;

    private AdminUserServiceImpl adminUserService;
    private AdminRestaurantServiceImpl adminRestaurantService;
    private RestaurantServiceImpl restaurantService;
    private CartServiceImpl cartService;

    private String adminId;
    private String secondAdminId;
    private String customerId;
    private String ownerId;
    private String restaurantId;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        menuRepository = mock(MenuRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        cartRepository = mock(CartRepository.class);
        auditService = mock(AdminAuditService.class);

        ObjectProvider<AdminAuditService> auditProvider = singleBeanProvider(auditService);
        adminUserService = new AdminUserServiceImpl(userRepository, auditProvider);
        adminRestaurantService = new AdminRestaurantServiceImpl(restaurantRepository, auditProvider);
        restaurantService = new RestaurantServiceImpl(restaurantRepository, menuRepository, foodItemRepository);
        cartService = new CartServiceImpl(cartRepository, foodItemRepository, menuRepository, restaurantRepository);

        adminId = new ObjectId().toHexString();
        secondAdminId = new ObjectId().toHexString();
        customerId = new ObjectId().toHexString();
        ownerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
    }

    @Test
    void searchAndInspectUsersExposesSafeProfileWithoutPasswordHash() {
        User customer = User.createWithRole("Aarav Mehta", "aarav@demo.com", "$2a$12$secretBcryptHash", "+91 9876543210", Role.CUSTOMER, true);
        ReflectionTestUtils.setField(customer, "id", customerId);

        when(userRepository.findUsersForAdmin(eq("aarav"), eq(Role.CUSTOMER), eq(true), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(customer)));
        when(userRepository.findById(customerId)).thenReturn(Optional.of(customer));

        PagedResponse<UserResponse> page = adminUserService.getUsers("aarav", Role.CUSTOMER, true, 0, 10);
        UserResponse single = adminUserService.getUserById(customerId);

        assertThat(page.content()).hasSize(1);
        assertThat(single.email()).isEqualTo("aarav@demo.com");
        assertThat(single.role()).isEqualTo(Role.CUSTOMER);
        assertThat(single.toString()).doesNotContain("secretBcryptHash");
    }

    @Test
    void deactivateUserRecordsAuditAndPreventsSelfDeactivationAndLastAdminLockout() {
        User admin = User.createWithRole("Platform Admin", "admin@craveroute.com", "hash", "+91 9000000001", Role.ADMIN, true);
        ReflectionTestUtils.setField(admin, "id", adminId);

        User otherAdmin = User.createWithRole("Second Admin", "admin2@craveroute.com", "hash", "+91 9000000002", Role.ADMIN, true);
        ReflectionTestUtils.setField(otherAdmin, "id", secondAdminId);

        User customer = User.createWithRole("Maya Nair", "maya@demo.com", "hash", "+91 9111111111", Role.CUSTOMER, true);
        ReflectionTestUtils.setField(customer, "id", customerId);

        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(userRepository.findById(secondAdminId)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        // Self-deactivation blocked + failure audit logged
        assertThatThrownBy(() -> adminUserService.updateUserActiveStatus(
                adminId, adminId, new AdminUpdateUserStatusRequest(false, "Testing self lockout")
        ))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("own active account");
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.USER_STATUS_UPDATED), eq("USER"), eq(adminId),
                eq(false), any(), any()
        );

        // Deactivating last active ADMIN blocked even for a non-self target when active admin count <= 1
        when(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).thenReturn(1L);
        assertThatThrownBy(() -> adminUserService.updateUserActiveStatus(
                adminId, secondAdminId, new AdminUpdateUserStatusRequest(false, "Removing last admin")
        ))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("last remaining active administrator");

        // Deactivating customer succeeds & persists safe deactivation without deleting user
        UserResponse deactivated = adminUserService.updateUserActiveStatus(
                adminId, customerId, new AdminUpdateUserStatusRequest(false, "Policy hold")
        );
        assertThat(deactivated.active()).isFalse();
        verify(userRepository, never()).delete(any());
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.USER_STATUS_UPDATED), eq("USER"), eq(customerId),
                eq(true), eq("Policy hold"), any()
        );
    }

    @Test
    void invalidObjectIdThrowsBadRequestForUserAndRestaurant() {
        assertThatThrownBy(() -> adminUserService.getUserById("not-an-object-id"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> adminRestaurantService.getRestaurantById("bad-id"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void suspendRestaurantBlocksOwnerOverrideDiscoveryAndCartUntilReinstated() {
        Restaurant restaurant = Restaurant.create(
                ownerId, "Biryani House", "Slow cooked dum biryani", List.of("Biryani"),
                "Indiranagar, Bengaluru", "+91 9811112222", "owner@biryani.com",
                LocalTime.of(10, 0), LocalTime.of(23, 0), true
        );
        ReflectionTestUtils.setField(restaurant, "id", restaurantId);

        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Admin suspends restaurant
        AdminRestaurantResponse suspended = adminRestaurantService.suspendRestaurant(
                adminId, restaurantId, new AdminSuspendRestaurantRequest("Failed food packaging compliance check")
        );
        assertThat(suspended.adminSuspended()).isTrue();
        assertThat(suspended.acceptingOrders()).isFalse();
        assertThat(suspended.suspendedByAdminId()).isEqualTo(adminId);
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.RESTAURANT_SUSPENDED), eq("RESTAURANT"), eq(restaurantId),
                eq(true), any(), any()
        );

        // 2. Duplicate suspension fails cleanly
        assertThatThrownBy(() -> adminRestaurantService.suspendRestaurant(
                adminId, restaurantId, new AdminSuspendRestaurantRequest("Second attempt")
        )).isInstanceOf(ResourceConflictException.class);

        // 3. Public active-restaurant lookup hides suspended restaurant
        when(restaurantRepository.findByIdAndActiveTrue(restaurantId)).thenReturn(Optional.of(restaurant));
        assertThatThrownBy(() -> restaurantService.getActiveRestaurantById(restaurantId))
                .isInstanceOf(ResourceNotFoundException.class);

        // 4. Owner CANNOT override administrative suspension to reopen orders
        assertThatThrownBy(() -> restaurantService.updateAcceptingOrders(
                ownerId, restaurantId, new RestaurantStatusRequest(true)
        ))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("suspended by platform administration");

        // 5. Customer cannot add item from suspended restaurant to cart
        String menuId = new ObjectId().toHexString();
        String itemId = new ObjectId().toHexString();
        Menu menu = Menu.create(restaurantId, "Mains", "Lunch & Dinner");
        ReflectionTestUtils.setField(menu, "id", menuId);
        FoodItem dish = FoodItem.create(restaurantId, menuId, "Dum Biryani", "Classic", "Biryani",
                new BigDecimal("320.00"), null, false, true, 25);
        ReflectionTestUtils.setField(dish, "id", itemId);
        when(foodItemRepository.findById(itemId)).thenReturn(Optional.of(dish));
        when(menuRepository.findByIdAndActiveTrue(menuId)).thenReturn(Optional.of(menu));

        assertThatThrownBy(() -> cartService.addItem(customerId, new AddToCartRequest(itemId, 1)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("suspended");

        // 6. Admin status activation cannot enable orders while still suspended
        AdminRestaurantResponse activatedStillSuspended = adminRestaurantService.updateRestaurantStatus(
                adminId, restaurantId, new AdminUpdateRestaurantStatusRequest(true, true, "Ensure active stays controlled")
        );
        assertThat(activatedStillSuspended.active()).isTrue();
        assertThat(activatedStillSuspended.adminSuspended()).isTrue();
        assertThat(activatedStillSuspended.acceptingOrders()).isFalse();

        // 7. Admin reinstates restaurant
        AdminRestaurantResponse reinstated = adminRestaurantService.reinstateRestaurant(
                adminId, restaurantId, new AdminReinstateRestaurantRequest(true, "Compliance audit passed")
        );
        assertThat(reinstated.adminSuspended()).isFalse();
        assertThat(reinstated.acceptingOrders()).isTrue();
        assertThat(reinstated.suspensionReason()).isNull();
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.RESTAURANT_REINSTATED), eq("RESTAURANT"), eq(restaurantId),
                eq(true), eq("Compliance audit passed"), any()
        );
    }

    private static <T> ObjectProvider<T> singleBeanProvider(T bean) {
        return new ObjectProvider<>() {
            @Override
            public T getObject(Object... args) throws BeansException {
                return bean;
            }

            @Override
            public T getIfAvailable() throws BeansException {
                return bean;
            }

            @Override
            public void ifAvailable(Consumer<T> dependencyConsumer) throws BeansException {
                dependencyConsumer.accept(bean);
            }

            @Override
            public T getIfUnique() throws BeansException {
                return bean;
            }

            @Override
            public Iterator<T> iterator() {
                return List.of(bean).iterator();
            }
        };
    }
}
