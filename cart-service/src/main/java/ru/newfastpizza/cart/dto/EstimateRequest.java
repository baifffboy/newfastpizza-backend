package ru.newfastpizza.cart.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Предварительный расчёт доставки.
 *
 * @param address адрес доставки
 */
public record EstimateRequest(@NotNull @Valid DeliveryAddress address) {
}
