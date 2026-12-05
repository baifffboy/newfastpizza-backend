package ru.newfastpizza.cart.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Корзина клиента. Стоимость всегда считает сервер.
 *
 * @param items      строки корзины
 * @param itemsCount общее количество пицц
 * @param total      итоговая сумма
 */
public record CartResponse(List<CartLineResponse> items, int itemsCount, BigDecimal total) {
}
