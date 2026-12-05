package ru.newfastpizza.cart.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Позиция меню.
 *
 * @param id          идентификатор
 * @param name        название
 * @param description описание
 * @param price       цена, ₽
 * @param imageKey    ключ картинки на фронтенде
 * @param ingredients ингредиенты (для подписей на главной странице)
 */
public record MenuItemResponse(Long id, String name, String description, BigDecimal price, String imageKey, List<String> ingredients) {
}
