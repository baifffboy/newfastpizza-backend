package ru.newfastpizza.cart.dto;

import ru.newfastpizza.cart.model.OrderStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Запись истории заказа.
 *
 * @param fromStatus  прежний статус ({@code null} для создания заказа)
 * @param toStatus    новый статус
 * @param toLabel     новый статус для показа
 * @param actor       кто изменил: CUSTOMER, DRIVER, ADMIN или SYSTEM
 * @param actorId     идентификатор клиента, водителя или администратора (для SYSTEM — может быть водитель из события)
 * @param comment     комментарий (например, причина отмены администратором)
 * @param createdAt   время изменения
 */
public record OrderHistoryEntryResponse(
        OrderStatus fromStatus,
        OrderStatus toStatus,
        String toLabel,
        String actor,
        UUID actorId,
        String comment,
        Instant createdAt) {
}
