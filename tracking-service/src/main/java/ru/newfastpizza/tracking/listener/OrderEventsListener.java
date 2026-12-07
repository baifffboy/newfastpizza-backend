package ru.newfastpizza.tracking.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.newfastpizza.common.event.KafkaTopics;
import ru.newfastpizza.common.event.OrderCancelledEvent;
import ru.newfastpizza.common.event.OrderClosedByAdminEvent;
import ru.newfastpizza.common.event.OrderConfirmedEvent;
import ru.newfastpizza.tracking.service.DeliveryService;
import ru.newfastpizza.tracking.service.DispatchService;

import java.io.IOException;

/** Потребитель событий cart-service. Сообщения — JSON-строки. */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventsListener {

    private static final String GROUP = "tracking-service";

    private final DeliveryService deliveryService;
    private final DispatchService dispatchService;
    private final ObjectMapper objectMapper;

    /** Создаёт доставку и сразу пытается назначить водителя (цель — в пределах нескольких секунд). */
    @KafkaListener(topics = KafkaTopics.ORDER_CONFIRMED, groupId = GROUP)
    public void onOrderConfirmed(String payload) throws IOException {
        OrderConfirmedEvent event = objectMapper.readValue(payload, OrderConfirmedEvent.class);
        log.info("Получен подтверждённый заказ {}", event.orderId());
        deliveryService.createFromEvent(event).ifPresent(dispatchService::tryAssign);
    }

    @KafkaListener(topics = KafkaTopics.ORDER_CANCELLED, groupId = GROUP)
    public void onOrderCancelled(String payload) throws IOException {
        OrderCancelledEvent event = objectMapper.readValue(payload, OrderCancelledEvent.class);
        deliveryService.cancelFromEvent(event.orderId());
    }

    /** Администратор вручную закрыл заказ: закрываем доставку и освобождаем водителя. */
    @KafkaListener(topics = KafkaTopics.ORDER_ADMIN_CLOSED, groupId = GROUP)
    public void onOrderClosedByAdmin(String payload) throws IOException {
        OrderClosedByAdminEvent event = objectMapper.readValue(payload, OrderClosedByAdminEvent.class);
        deliveryService.closeByAdmin(event.orderId(), event.status());
    }
}
