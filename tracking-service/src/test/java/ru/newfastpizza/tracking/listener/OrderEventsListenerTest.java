package ru.newfastpizza.tracking.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.common.event.OrderCancelledEvent;
import ru.newfastpizza.common.event.OrderConfirmedEvent;
import ru.newfastpizza.tracking.service.DeliveryService;
import ru.newfastpizza.tracking.service.DispatchService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderEventsListenerTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Mock
    private DeliveryService deliveryService;
    @Mock
    private DispatchService dispatchService;

    private OrderEventsListener listener() {
        return new OrderEventsListener(deliveryService, dispatchService, objectMapper);
    }

    private String confirmedJson(UUID orderId) throws Exception {
        return objectMapper.writeValueAsString(new OrderConfirmedEvent(orderId, UUID.randomUUID(), "+79990000000",
                "Нижний Новгород", 56.34, 44.02, new BigDecimal("1747.00"), Instant.now()));
    }

    @Test
    @DisplayName("order.confirmed: создаётся доставка и сразу запускается поиск водителя")
    void confirmedOrderCreatesDeliveryAndDispatches() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID deliveryId = UUID.randomUUID();
        when(deliveryService.createFromEvent(any())).thenReturn(Optional.of(deliveryId));

        listener().onOrderConfirmed(confirmedJson(orderId));

        ArgumentCaptor<OrderConfirmedEvent> captor = ArgumentCaptor.forClass(OrderConfirmedEvent.class);
        verify(deliveryService).createFromEvent(captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(orderId);
        assertThat(captor.getValue().totalAmount()).isEqualByComparingTo("1747.00");
        verify(dispatchService).tryAssign(deliveryId);
    }

    @Test
    @DisplayName("Дубликат события: доставка уже есть, повторного назначения нет")
    void duplicateEventDoesNotDispatch() throws Exception {
        when(deliveryService.createFromEvent(any())).thenReturn(Optional.empty());

        listener().onOrderConfirmed(confirmedJson(UUID.randomUUID()));

        verifyNoInteractions(dispatchService);
    }

    @Test
    @DisplayName("order.cancelled передаётся в DeliveryService")
    void cancelledOrderIsForwarded() throws Exception {
        UUID orderId = UUID.randomUUID();

        listener().onOrderCancelled(objectMapper.writeValueAsString(new OrderCancelledEvent(orderId, Instant.now())));

        verify(deliveryService).cancelFromEvent(orderId);
    }
}
