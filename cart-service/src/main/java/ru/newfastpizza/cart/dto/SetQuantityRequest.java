package ru.newfastpizza.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Установка количества в строке корзины.
 *
 * @param quantity новое количество; 0 удаляет строку
 */
public record SetQuantityRequest(@Min(0) @Max(20) int quantity) {
}
