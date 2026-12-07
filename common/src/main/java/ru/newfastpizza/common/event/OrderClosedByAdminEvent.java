package ru.newfastpizza.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Администратор вручную закрыл заказ (отменил или отметил доставленным). tracking-service закрывает доставку
 * и освобождает водителя.
 *
 * @param orderId    идентификатор заказа
 * @param status     итоговый статус: {@code CANCELLED} или {@code DELIVERED}
 * @param occurredAt время события
 */
public record OrderClosedByAdminEvent(UUID orderId, String status, Instant occurredAt) {
}
