package ru.newfastpizza.cart.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

/**
 * Адрес доставки: либо текст, либо координаты выбранной на карте точки.
 *
 * @param text      адрес текстом
 * @param latitude  широта
 * @param longitude долгота
 */
public record DeliveryAddress(
        @Size(max = 500) String text,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude) {
}
