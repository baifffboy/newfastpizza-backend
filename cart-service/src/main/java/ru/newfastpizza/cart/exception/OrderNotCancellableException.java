package ru.newfastpizza.cart.exception;

import ru.newfastpizza.cart.model.OrderStatus;
import ru.newfastpizza.common.exception.ConflictException;

/** Заказ нельзя отменить: его уже принял водитель или он завершён. */
public class OrderNotCancellableException extends ConflictException {

    public OrderNotCancellableException(OrderStatus status) {
        super("Заказ нельзя отменить в статусе «" + status.getLabel() + "»: отмена доступна только до принятия водителем");
    }
}
