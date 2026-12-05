package ru.newfastpizza.cart.dto;

import java.math.BigDecimal;

/**
 * Позиция заказа.
 *
 * @param menuItemId идентификатор позиции меню
 * @param name       название на момент заказа
 * @param unitPrice  цена за штуку на момент заказа
 * @param quantity   количество
 * @param lineTotal  сумма по строке
 */
public record OrderItemResponse(Long menuItemId, String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
}
