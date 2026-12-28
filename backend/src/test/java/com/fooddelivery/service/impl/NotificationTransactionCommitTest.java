package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.model.Notification;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.event.OrderPlacedEvent;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.NotificationRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.NotificationService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Verifies {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} suppresses
 * notification persistence when an active transaction rolls back, and delivers only upon commit.
 */
@SpringJUnitConfig(classes = NotificationTransactionCommitTest.Config.class)
class NotificationTransactionCommitTest {

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void rolledBackTransactionDoesNotCreateNotificationsWhileCommittedTransactionDoes() {
        String orderId = new ObjectId().toHexString();
        String customerId = new ObjectId().toHexString();
        String restaurantId = new ObjectId().toHexString();

        when(notificationRepository.existsByDedupKey(any())).thenReturn(false);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionTemplate template = new TransactionTemplate(transactionManager);

        // 1. Rolled-back transaction -> ZERO notifications persisted
        assertThatThrownBy(() -> template.executeWithoutResult(status -> {
            eventPublisher.publishEvent(new OrderPlacedEvent(
                    orderId, "CR-20261220-RB01", customerId, restaurantId, "Spice Hut",
                    new BigDecimal("250.00"), "INR", Instant.now()
            ));
            throw new IllegalStateException("Simulated downstream failure forcing rollback");
        })).isInstanceOf(IllegalStateException.class);

        verify(notificationRepository, never()).save(any());

        // 2. Committed transaction -> Customer notification persisted once after commit
        template.executeWithoutResult(status -> eventPublisher.publishEvent(new OrderPlacedEvent(
                orderId, "CR-20261220-CM01", customerId, restaurantId, "Spice Hut",
                new BigDecimal("250.00"), "INR", Instant.now()
        )));

        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Configuration
    @EnableTransactionManagement
    static class Config {

        @Bean
        PlatformTransactionManager transactionManager() {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() throws TransactionException {
                    return new Object();
                }

                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                }

                @Override
                protected void doCommit(DefaultTransactionStatus status) {
                }

                @Override
                protected void doRollback(DefaultTransactionStatus status) {
                }
            };
        }

        @Bean
        NotificationRepository notificationRepository() {
            return mock(NotificationRepository.class);
        }

        @Bean
        RestaurantRepository restaurantRepository() {
            RestaurantRepository repo = mock(RestaurantRepository.class);
            when(repo.findById(any())).thenReturn(Optional.<Restaurant>empty());
            return repo;
        }

        @Bean
        NotificationService notificationService(NotificationRepository repo) {
            return new NotificationServiceImpl(repo);
        }

        @Bean
        DomainNotificationEventListener domainNotificationEventListener(
                NotificationService notificationService,
                RestaurantRepository restaurantRepository
        ) {
            return new DomainNotificationEventListener(
                    notificationService,
                    restaurantRepository,
                    mock(DeliveryPartnerRepository.class),
                    mock(DeliveryAssignmentRepository.class),
                    mock(OrderRepository.class),
                    mock(UserRepository.class)
            );
        }
    }
}
