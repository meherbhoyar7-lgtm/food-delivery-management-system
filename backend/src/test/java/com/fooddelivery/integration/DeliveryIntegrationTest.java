package com.fooddelivery.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.CreateDeliveryPartnerProfileRequest;
import com.fooddelivery.dto.request.UpdateDeliveryAvailabilityRequest;
import com.fooddelivery.dto.request.UpdateDeliveryPartnerStatusRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.dto.response.OrderDeliveryTrackingResponse;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.DeliveryPartnerService;
import com.fooddelivery.service.OrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * End-to-end delivery assignment, automatic least-recently-assigned dispatch,
 * partial unique index concurrency guard, and full order status sync against MongoDB Atlas.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.secret=${JWT_SECRET:dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==}",
        "app.jwt.expiration=${JWT_EXPIRATION:3600000}"
})
@EnabledIfEnvironmentVariable(named = "MONGODB_URI", matches = ".+")
class DeliveryIntegrationTest {

    @Autowired
    private DeliveryPartnerService partnerService;

    @Autowired
    private DeliveryAssignmentService assignmentService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private DeliveryPartnerRepository partnerRepository;

    @Autowired
    private DeliveryAssignmentRepository assignmentRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void persistsPartnerWorkflowAutoAssignOnReadyAtomicConcurrencyGuardsAndAtlasIndexes() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        User customer = null;
        User owner = null;
        User dpUser = null;
        Restaurant restaurant = null;
        Order order = null;
        DeliveryPartnerResponse partnerProfile = null;
        String createdAssignmentId = null;

        try {
            customer = userRepository.save(User.createCustomer(
                    "Delivery Buyer", "p6-cust-" + tag + "@test.local",
                    "$2a$10$hashhashhashhashhashhashhashhashhashhashhashhash", "+91 9810000001"
            ));
            owner = userRepository.save(User.createWithRole(
                    "Delivery Owner", "p6-owner-" + tag + "@test.local",
                    "$2a$10$hashhashhashhashhashhashhashhashhashhashhashhash", "+91 9810000002", Role.RESTAURANT, true
            ));
            dpUser = userRepository.save(User.createWithRole(
                    "Delivery Rider", "p6-rider-" + tag + "@test.local",
                    "$2a$10$hashhashhashhashhashhashhashhashhashhashhashhash", "+91 9810000003", Role.DELIVERY_PARTNER, true
            ));

            restaurant = restaurantRepository.save(Restaurant.create(
                    owner.getId(), "Express Kitchen " + tag, "Fast prep", List.of("North Indian"),
                    "MG Road, Bengaluru", "+91 9810000002", "p6k-" + tag + "@test.local",
                    LocalTime.of(8, 0), LocalTime.of(23, 0), true
            ));

            FoodItem dish = FoodItem.create(restaurant.getId(), new org.bson.types.ObjectId().toHexString(),
                    "Paneer Roll", "Wrap", "Rolls", new BigDecimal("200.00"), null, true, true, 12);
            ReflectionTestUtils.setField(dish, "id", new org.bson.types.ObjectId().toHexString());

            order = orderRepository.save(Order.place(
                    "CR-20261220-D6" + tag.toUpperCase(),
                    customer.getId(),
                    restaurant.getId(),
                    restaurant.getRestaurantName(),
                    null,
                    List.of(OrderItem.snapshotFrom(dish, 1)),
                    new BigDecimal("200.00"),
                    new BigDecimal("40.00"),
                    new BigDecimal("10.00"),
                    new BigDecimal("250.00"),
                    "INR",
                    DeliveryAddress.snapshot("Delivery Buyer", "+91 9810000001", "Flat 5, Church St", "",
                            "MG Road", "Bengaluru", "Karnataka", "560001", "India"),
                    "Leave with guard",
                    Instant.now()
            ));

            // 1. Register delivery partner -> Admin activates -> Partner becomes AVAILABLE
            partnerProfile = partnerService.createProfile(
                    dpUser.getId(),
                    new CreateDeliveryPartnerProfileRequest(null, null, VehicleType.BIKE, "KA01P6" + tag, "Bengaluru")
            );
            partnerService.updatePartnerProfileStatus(
                    partnerProfile.id(),
                    new UpdateDeliveryPartnerStatusRequest(DeliveryPartnerProfileStatus.ACTIVE, "Atlas Verified")
            );
            partnerService.updateAvailability(
                    dpUser.getId(),
                    new UpdateDeliveryAvailabilityRequest(DeliveryAvailabilityStatus.AVAILABLE)
            );

            // 2. Advance order to READY_FOR_PICKUP -> verify auto-assignment triggers & reserves partner atomically
            orderService.updateOrderStatus(owner.getId(), order.getId(),
                    new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, "Accepted"));
            orderService.updateOrderStatus(owner.getId(), order.getId(),
                    new UpdateOrderStatusRequest(OrderStatus.PREPARING, "Cooking"));
            orderService.updateOrderStatus(owner.getId(), order.getId(),
                    new UpdateOrderStatusRequest(OrderStatus.READY_FOR_PICKUP, "Ready"));

            DeliveryAssignmentResponse active = assignmentService.getActivePartnerAssignment(dpUser.getId());
            createdAssignmentId = active.id();
            assertThat(active.orderId()).isEqualTo(order.getId());
            assertThat(active.status()).isEqualTo(DeliveryAssignmentStatus.ASSIGNED);

            // 3. Atomic MongoDB reservation rejects concurrent second order grabbing the BUSY partner!
            assertThat(partnerRepository.atomicallyReserveIfAvailable(
                    partnerProfile.id(), "other-concurrent-order", Instant.now()
            )).isEmpty();

            // 4. MongoDB partial unique index rejects inserting a second active assignment for the same order
            final Order finalOrder = order;
            assertThatThrownBy(() -> assignmentRepository.save(
                    DeliveryAssignment.createPendingUnassigned(finalOrder, "SYS", Role.ADMIN, Instant.now(), "Dup")
            )).isInstanceOf(DuplicateKeyException.class);

            // 5. Partner accepts -> picks up (Order -> OUT_FOR_DELIVERY) -> delivers (Order -> DELIVERED)
            assignmentService.acceptAssignment(dpUser.getId(), createdAssignmentId);
            assignmentService.markPickedUp(dpUser.getId(), createdAssignmentId);
            Order midOrder = orderRepository.findById(order.getId()).orElseThrow();
            assertThat(midOrder.getOrderStatus()).isEqualTo(OrderStatus.OUT_FOR_DELIVERY);

            DeliveryAssignmentResponse delivered = assignmentService.markDelivered(dpUser.getId(), createdAssignmentId);
            assertThat(delivered.status()).isEqualTo(DeliveryAssignmentStatus.DELIVERED);
            assertThat(delivered.assignmentHistory()).hasSize(4);

            Order deliveredOrder = orderRepository.findById(order.getId()).orElseThrow();
            assertThat(deliveredOrder.getOrderStatus()).isEqualTo(OrderStatus.DELIVERED);

            DeliveryPartnerResponse partnerAfter = partnerService.getPartnerById(partnerProfile.id());
            assertThat(partnerAfter.availabilityStatus()).isEqualTo(DeliveryAvailabilityStatus.AVAILABLE);
            assertThat(partnerAfter.currentAssignedOrderId()).isNull();
            assertThat(partnerAfter.totalDeliveriesCompleted()).isEqualTo(1L);

            OrderDeliveryTrackingResponse tracking = assignmentService.getDeliveryTrackingForOrder(
                    customer.getId(), Role.CUSTOMER, order.getId()
            );
            assertThat(tracking.liveTrackingAvailable()).isFalse();
            assertThat(tracking.assignmentStatus()).isEqualTo(DeliveryAssignmentStatus.DELIVERED);

            // 6. Verify MongoDB Atlas indexes on delivery_partners and delivery_assignments
            List<IndexInfo> partnerIndexes = mongoTemplate.indexOps("delivery_partners").getIndexInfo();
            List<IndexInfo> assignmentIndexes = mongoTemplate.indexOps("delivery_assignments").getIndexInfo();

            assertThat(partnerIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "userId".equals(f.getKey()));
            });
            assertThat(assignmentIndexes).anySatisfy(idx ->
                    assertThat(idx.getName()).isEqualTo("uniq_active_assignment_per_order"));
            assertThat(assignmentIndexes).anySatisfy(idx ->
                    assertThat(idx.getName()).isEqualTo("uniq_active_assignment_per_partner"));
        } finally {
            if (createdAssignmentId != null) {
                assignmentRepository.deleteById(createdAssignmentId);
            }
            if (order != null && order.getId() != null) {
                assignmentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId())
                        .ifPresent(assignmentRepository::delete);
                orderRepository.deleteById(order.getId());
            }
            if (partnerProfile != null && partnerProfile.id() != null) {
                partnerRepository.deleteById(partnerProfile.id());
            }
            if (restaurant != null && restaurant.getId() != null) {
                restaurantRepository.deleteById(restaurant.getId());
            }
            if (dpUser != null && dpUser.getId() != null) {
                userRepository.deleteById(dpUser.getId());
            }
            if (owner != null && owner.getId() != null) {
                userRepository.deleteById(owner.getId());
            }
            if (customer != null && customer.getId() != null) {
                userRepository.deleteById(customer.getId());
            }
        }
    }
}
