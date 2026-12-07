package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.common.contract.OrderStatsResponse;

/**
 * Сводка для обзорной страницы администратора.
 *
 * @param orders              счётчики заказов (из cart-service)
 * @param drivers             счётчики водителей
 * @param pendingApplications заявок водителей на рассмотрении
 */
public record DashboardResponse(OrderStatsResponse orders, DriverStats drivers, long pendingApplications) {

    /**
     * @param total   всего водителей
     * @param blocked заблокированных
     * @param free    свободных (не заблокированы)
     * @param onRoute в пути
     * @param atBranch в филиале
     */
    public record DriverStats(long total, long blocked, long free, long onRoute, long atBranch) {
    }
}
