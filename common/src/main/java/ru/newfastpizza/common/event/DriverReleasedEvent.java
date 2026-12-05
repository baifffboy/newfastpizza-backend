package ru.newfastpizza.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Водитель снят с заказа (отказался, не ответил за отведённое время, заблокирован).
 * Заказ возвращается в очередь на назначение.
 *
 * @param orderId    идентификатор заказа
 * @param driverId   идентификатор водителя, снятого с заказа
 * @param occurredAt время события
 */
public record DriverReleasedEvent(UUID orderId, UUID driverId, Instant occurredAt) {
}
