package ru.newfastpizza.common.contract;

/**
 * Счётчики заказов (cart-service → администратор и tracking-service для дашборда).
 *
 * @param total     всего заказов
 * @param active    в работе (принят, готовится, в пути)
 * @param delivered доставлено
 * @param cancelled отменено
 */
public record OrderStatsResponse(long total, long active, long delivered, long cancelled) {
}
