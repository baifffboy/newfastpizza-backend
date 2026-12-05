package ru.newfastpizza.cart.model;

/**
 * Статус заказа. Клиенту показывается {@link #getLabel()}:
 * «принят», «готовится», «в пути», «доставлен», «отменён».
 */
public enum OrderStatus {
    /** Заказ принят системой, идёт поиск водителя. */
    CREATED("принят"),
    /** Заказ назначен водителю, ждём его подтверждения. */
    ASSIGNED("принят"),
    /** Водитель принял заказ, заказ готовится. */
    PREPARING("готовится"),
    /** Водитель везёт заказ. */
    ON_THE_WAY("в пути"),
    /** Заказ доставлен. */
    DELIVERED("доставлен"),
    /** Заказ отменён клиентом. */
    CANCELLED("отменён");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    /** @return название статуса для клиента */
    public String getLabel() {
        return label;
    }

    /** @return {@code true}, если заказ ещё не завершён (учитывается в лимите «один активный заказ») */
    public boolean isActive() {
        return this != DELIVERED && this != CANCELLED;
    }

    /** @return {@code true}, если клиент ещё может отменить заказ (водитель его не принял) */
    public boolean isCancellableByCustomer() {
        return this == CREATED || this == ASSIGNED;
    }

    /**
     * Допустимые переходы автомата статусов.
     *
     * @param target целевой статус
     * @return {@code true}, если переход разрешён
     */
    public boolean canTransitionTo(OrderStatus target) {
        return switch (this) {
            case CREATED -> target == ASSIGNED || target == PREPARING || target == CANCELLED;
            case ASSIGNED -> target == CREATED || target == ASSIGNED || target == PREPARING || target == CANCELLED;
            case PREPARING -> target == ON_THE_WAY;
            case ON_THE_WAY -> target == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
