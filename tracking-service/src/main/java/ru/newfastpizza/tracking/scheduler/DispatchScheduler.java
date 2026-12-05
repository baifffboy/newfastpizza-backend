package ru.newfastpizza.tracking.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.newfastpizza.tracking.service.DeliveryService;
import ru.newfastpizza.tracking.service.DispatchService;

import java.util.UUID;

/**
 * Периодические задачи: снятие водителей, не ответивших вовремя, и повторная попытка назначить заказы,
 * для которых свободного водителя не нашлось. Блокировки строк в БД защищают и от запуска нескольких
 * экземпляров сервиса.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DispatchScheduler {

    private final DeliveryService deliveryService;
    private final DispatchService dispatchService;

    @Scheduled(fixedDelayString = "${app.delivery.retry-interval:PT5S}")
    public void tick() {
        try {
            deliveryService.releaseTimedOut();
        } catch (RuntimeException e) {
            log.error("Ошибка снятия просроченных назначений", e);
        }
        for (UUID deliveryId : dispatchService.pendingDeliveryIds()) {
            try {
                dispatchService.tryAssign(deliveryId);
            } catch (RuntimeException e) {
                log.warn("Не удалось назначить водителя на доставку {}: {}", deliveryId, e.getMessage());
            }
        }
    }
}
