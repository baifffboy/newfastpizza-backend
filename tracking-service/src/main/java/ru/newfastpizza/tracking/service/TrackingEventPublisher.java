package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.newfastpizza.common.event.DriverAssignedEvent;
import ru.newfastpizza.common.event.DriverReleasedEvent;
import ru.newfastpizza.common.event.KafkaTopics;
import ru.newfastpizza.tracking.model.Delivery;

import java.time.Instant;
import java.util.UUID;

/** Публикация событий доставки в Kafka (после коммита транзакции, если она активна). */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrackingEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    /** @param delivery доставка, которой назначен водитель */
    public void publishAssigned(Delivery delivery) {
        DriverAssignedEvent event = new DriverAssignedEvent(delivery.getOrderId(), delivery.getId(), delivery.getDriverId(),
                delivery.getEtaMinutes(), delivery.getDistanceMeters(), Instant.now());
        publishAfterCommit(KafkaTopics.DRIVER_ASSIGNED, delivery.getOrderId().toString(), event);
    }

    /**
     * @param orderId  заказ
     * @param driverId водитель, снятый с заказа
     */
    public void publishReleased(UUID orderId, UUID driverId) {
        publishAfterCommit(KafkaTopics.DRIVER_RELEASED, orderId.toString(), new DriverReleasedEvent(orderId, driverId, Instant.now()));
    }

    private void publishAfterCommit(String topic, String key, Object payload) {
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сериализовать событие", e);
        }
        Runnable send = () -> kafkaTemplate.send(topic, key, json).whenComplete((result, error) -> {
            if (error != null) {
                log.error("Не удалось отправить событие в {} (key={})", topic, key, error);
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
