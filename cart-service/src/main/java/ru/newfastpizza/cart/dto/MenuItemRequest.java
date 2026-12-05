package ru.newfastpizza.cart.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Создание / изменение позиции меню (администратор).
 *
 * @param name        название
 * @param description описание
 * @param price       цена, ₽
 * @param imageKey    ключ картинки на фронтенде
 * @param ingredients ингредиенты
 */
public record MenuItemRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 500) String description,
        @NotNull @DecimalMin("0.01") BigDecimal price,
        @NotBlank @Size(max = 100) String imageKey,
        @NotNull List<@NotBlank @Size(max = 100) String> ingredients) {
}
