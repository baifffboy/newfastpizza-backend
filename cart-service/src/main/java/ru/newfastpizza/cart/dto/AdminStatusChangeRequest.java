package ru.newfastpizza.cart.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.newfastpizza.cart.model.OrderStatus;

/**
 * Ручная смена статуса администратором. Допустимы только {@code CANCELLED} и {@code DELIVERED};
 * остальные переходы выполняются системой автоматически.
 *
 * @param status  целевой статус
 * @param comment причина (необязательно, попадает в историю заказа)
 */
public record AdminStatusChangeRequest(@NotNull OrderStatus status, @Size(max = 500) String comment) {
}
