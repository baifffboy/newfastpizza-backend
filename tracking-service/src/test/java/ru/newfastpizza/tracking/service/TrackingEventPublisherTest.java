package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.newfastpizza.common.event.KafkaTopics;
import ru.newfastpizza.tracking.model.Delivery;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrackingEventPublisherTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private TrackingEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new TrackingEventPublisher(kafkaTemplate, new ObjectMapper().findAndRegisterModules());
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void cleanUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private Delivery delivery() {
        Delivery delivery = new Delivery();
        delivery.setId(UUID.randomUUID());
        delivery.setOrderId(UUID.randomUUID());
        delivery.setDriverId(UUID.randomUUID());
        delivery.setEtaMinutes(25);
        delivery.setDistanceMeters(3200);
        return delivery;
    }

    @Test
    @DisplayName("Назначение водителя уходит в order.driver-assigned с ключом = id заказа")
    void assignedEventGoesToAssignedTopic() {
        Delivery delivery = delivery();

        publisher.publishAssigned(delivery);

        verify(kafkaTemplate).send(eq(KafkaTopics.DRIVER_ASSIGNED), eq(delivery.getOrderId().toString()),
                contains(delivery.getDriverId().toString()));
    }

    @Test
    @DisplayName("Снятие водителя уходит в order.driver-released")
    void releasedEventGoesToReleasedTopic() {
        UUID orderId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();

        publisher.publishReleased(orderId, driverId);

        verify(kafkaTemplate).send(eq(KafkaTopics.DRIVER_RELEASED), eq(orderId.toString()), contains(driverId.toString()));
    }

    @Test
    @DisplayName("Внутри транзакции событие отправляется только после коммита")
    void publishesOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        Delivery delivery = delivery();

        publisher.publishAssigned(delivery);
        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(kafkaTemplate).send(eq(KafkaTopics.DRIVER_ASSIGNED), anyString(), anyString());
    }
}
