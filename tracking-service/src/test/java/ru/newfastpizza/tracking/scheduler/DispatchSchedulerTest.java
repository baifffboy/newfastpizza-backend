package ru.newfastpizza.tracking.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.tracking.service.DeliveryService;
import ru.newfastpizza.tracking.service.DispatchService;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchSchedulerTest {

    @Mock
    private DeliveryService deliveryService;
    @Mock
    private DispatchService dispatchService;

    @InjectMocks
    private DispatchScheduler scheduler;

    @Test
    @DisplayName("Тик: снимает просроченные назначения и пытается назначить все ожидающие доставки")
    void tickReleasesExpiredAndDispatchesPending() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(dispatchService.pendingDeliveryIds()).thenReturn(List.of(first, second));

        scheduler.tick();

        verify(deliveryService).releaseTimedOut();
        verify(dispatchService).tryAssign(first);
        verify(dispatchService).tryAssign(second);
    }

    @Test
    @DisplayName("Ошибка на одной доставке не мешает назначить остальные")
    void oneFailureDoesNotStopTheRest() {
        UUID broken = UUID.randomUUID();
        UUID healthy = UUID.randomUUID();
        when(dispatchService.pendingDeliveryIds()).thenReturn(List.of(broken, healthy));
        when(dispatchService.tryAssign(broken)).thenThrow(new IllegalStateException("boom"));

        scheduler.tick();

        verify(dispatchService).tryAssign(healthy);
    }

    @Test
    @DisplayName("Сбой при снятии просроченных назначений не останавливает диспетчеризацию")
    void releaseFailureDoesNotBlockDispatching() {
        UUID pending = UUID.randomUUID();
        when(deliveryService.releaseTimedOut()).thenThrow(new IllegalStateException("db down"));
        when(dispatchService.pendingDeliveryIds()).thenReturn(List.of(pending));

        scheduler.tick();

        verify(dispatchService).tryAssign(pending);
    }
}
