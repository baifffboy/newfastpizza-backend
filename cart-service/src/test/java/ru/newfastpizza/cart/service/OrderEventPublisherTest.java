package ru.newfastpizza.cart.service;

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
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.common.event.KafkaTopics;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderEventPublisherTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private OrderEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new OrderEventPublisher(kafkaTemplate, new ObjectMapper().findAndRegisterModules());
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void cleanUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private Order order() {
        Order order = new Order();
        order.setId(UUID.randomUUID());
        order.setCustomerId(UUID.randomUUID());
        order.setPhone("+79990000000");
        order.setAddressText("Нижний Новгород");
        order.setLatitude(56.33);
        order.setLongitude(44.01);
        order.setTotalAmount(new BigDecimal("1747.00"));
        return order;
    }

    @Test
    @DisplayName("Без транзакции событие уходит сразу: ключ — id заказа, топик order.confirmed")
    void publishesImmediatelyWithoutTransaction() {
        Order order = order();

        publisher.publishConfirmed(order);

        verify(kafkaTemplate).send(eq(KafkaTopics.ORDER_CONFIRMED), eq(order.getId().toString()), contains(order.getId().toString()));
    }

    @Test
    @DisplayName("Внутри транзакции событие отправляется только ПОСЛЕ коммита (не уходит, если транзакция откатилась)")
    void publishesOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        Order order = order();

        publisher.publishConfirmed(order);

        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        verify(kafkaTemplate).send(eq(KafkaTopics.ORDER_CONFIRMED), eq(order.getId().toString()), anyString());
    }

    @Test
    @DisplayName("Отмена публикуется в order.cancelled с ключом = id заказа")
    void cancelledEventGoesToCancelledTopic() {
        UUID orderId = UUID.randomUUID();

        publisher.publishCancelled(orderId);

        verify(kafkaTemplate).send(eq(KafkaTopics.ORDER_CANCELLED), eq(orderId.toString()), contains("\"orderId\""));
    }

    @Test
    @DisplayName("Закрытие админом уходит в order.admin-closed со статусом")
    void adminClosedEventGoesToItsTopic() {
        UUID orderId = UUID.randomUUID();

        publisher.publishClosedByAdmin(orderId, ru.newfastpizza.cart.model.OrderStatus.DELIVERED);

        verify(kafkaTemplate).send(eq(KafkaTopics.ORDER_ADMIN_CLOSED), eq(orderId.toString()), contains("DELIVERED"));
    }
}
