package ru.newfastpizza.cart.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.cart.service.OrderService;
import ru.newfastpizza.common.event.DriverAssignedEvent;
import ru.newfastpizza.common.event.DriverReleasedEvent;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DeliveryEventsListenerTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Mock
    private OrderService orderService;

    @Test
    @DisplayName("JSON из топика order.driver-assigned разбирается и передаётся в OrderService")
    void assignedEventIsParsedAndDelegated() throws Exception {
        DriverAssignedEvent event = new DriverAssignedEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 25, 3200, Instant.now());
        DeliveryEventsListener listener = new DeliveryEventsListener(orderService, objectMapper);

        listener.onDriverAssigned(objectMapper.writeValueAsString(event));

        ArgumentCaptor<DriverAssignedEvent> captor = ArgumentCaptor.forClass(DriverAssignedEvent.class);
        verify(orderService).onDriverAssigned(captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(event.orderId());
        assertThat(captor.getValue().driverId()).isEqualTo(event.driverId());
        assertThat(captor.getValue().etaMinutes()).isEqualTo(25);
    }

    @Test
    @DisplayName("JSON из топика order.driver-released разбирается и передаётся в OrderService")
    void releasedEventIsParsedAndDelegated() throws Exception {
        DriverReleasedEvent event = new DriverReleasedEvent(UUID.randomUUID(), UUID.randomUUID(), Instant.now());
        DeliveryEventsListener listener = new DeliveryEventsListener(orderService, objectMapper);

        listener.onDriverReleased(objectMapper.writeValueAsString(event));

        ArgumentCaptor<DriverReleasedEvent> captor = ArgumentCaptor.forClass(DriverReleasedEvent.class);
        verify(orderService).onDriverReleased(captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(event.orderId());
    }
}
