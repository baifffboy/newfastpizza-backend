package ru.newfastpizza.cart.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.cart.model.OrderStatus;
import ru.newfastpizza.common.event.KafkaTopics;
import ru.newfastpizza.common.event.OrderCancelledEvent;
import ru.newfastpizza.common.event.OrderClosedByAdminEvent;
import ru.newfastpizza.common.event.OrderConfirmedEvent;

import java.time.Instant;
import java.util.UUID;

/**
 * Публикация событий заказов в Kafka. Если вызывается внутри транзакции,
 * сообщение уходит только после успешного коммита (нет событий о несохранённых заказах).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    /** @param order подтверждённый заказ */
    public void publishConfirmed(Order order) {
        OrderConfirmedEvent event = new OrderConfirmedEvent(order.getId(), order.getCustomerId(), order.getPhone(),
                order.getAddressText(), order.getLatitude(), order.getLongitude(), order.getTotalAmount(), Instant.now());
        publishAfterCommit(KafkaTopics.ORDER_CONFIRMED, order.getId().toString(), event);
    }

    /** @param orderId отменённый заказ */
    public void publishCancelled(UUID orderId) {
        publishAfterCommit(KafkaTopics.ORDER_CANCELLED, orderId.toString(), new OrderCancelledEvent(orderId, Instant.now()));
    }

    /**
     * @param orderId заказ, закрытый администратором
     * @param status  итоговый статус (CANCELLED или DELIVERED)
     */
    public void publishClosedByAdmin(UUID orderId, OrderStatus status) {
        publishAfterCommit(KafkaTopics.ORDER_ADMIN_CLOSED, orderId.toString(),
                new OrderClosedByAdminEvent(orderId, status.name(), Instant.now()));
    }

    private void publishAfterCommit(String topic, String key, Object payload) {
        String json = serialize(payload);
        Runnable send = () -> kafkaTemplate.send(topic, key, json).whenComplete((result, error) -> {
            if (error != null) {
                log.error("Не удалось отправить событие в {} (key={})", topic, key, error);
            } else {
                log.debug("Событие отправлено в {} (key={})", topic, key);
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

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сериализовать событие", e);
        }
    }
}
