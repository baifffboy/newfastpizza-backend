package ru.newfastpizza.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Добавление пиццы в корзину (количество прибавляется к имеющемуся).
 *
 * @param menuItemId идентификатор позиции меню
 * @param quantity   сколько добавить (1–20)
 */
public record AddCartItemRequest(@NotNull Long menuItemId, @Min(1) @Max(20) int quantity) {
}
