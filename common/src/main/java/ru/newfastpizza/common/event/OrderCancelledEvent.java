package ru.newfastpizza.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Клиент отменил заказ до принятия его водителем.
 *
 * @param orderId    идентификатор заказа
 * @param occurredAt время события
 */
public record OrderCancelledEvent(UUID orderId, Instant occurredAt) {
}
