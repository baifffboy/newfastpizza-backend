package ru.newfastpizza.cart.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.newfastpizza.cart.service.OrderService;
import ru.newfastpizza.common.event.DriverAssignedEvent;
import ru.newfastpizza.common.event.DriverReleasedEvent;
import ru.newfastpizza.common.event.KafkaTopics;

import java.io.IOException;

/** Потребитель событий tracking-service. Сообщения — JSON-строки. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryEventsListener {

    private static final String GROUP = "cart-service";

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = KafkaTopics.DRIVER_ASSIGNED, groupId = GROUP)
    public void onDriverAssigned(String payload) throws IOException {
        DriverAssignedEvent event = objectMapper.readValue(payload, DriverAssignedEvent.class);
        log.info("Назначен водитель {} на заказ {}", event.driverId(), event.orderId());
        orderService.onDriverAssigned(event);
    }

    @KafkaListener(topics = KafkaTopics.DRIVER_RELEASED, groupId = GROUP)
    public void onDriverReleased(String payload) throws IOException {
        DriverReleasedEvent event = objectMapper.readValue(payload, DriverReleasedEvent.class);
        log.info("Водитель {} снят с заказа {}", event.driverId(), event.orderId());
        orderService.onDriverReleased(event);
    }
}
