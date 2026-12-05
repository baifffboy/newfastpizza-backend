package ru.newfastpizza.cart.dto;

import java.math.BigDecimal;

/**
 * Строка корзины.
 *
 * @param menuItemId идентификатор позиции меню
 * @param name       название
 * @param imageKey   ключ картинки
 * @param unitPrice  цена за штуку (актуальная цена меню)
 * @param quantity   количество
 * @param lineTotal  сумма по строке
 */
public record CartLineResponse(Long menuItemId, String name, String imageKey, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
}
