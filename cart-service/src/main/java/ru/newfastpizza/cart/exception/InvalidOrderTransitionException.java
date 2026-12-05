package ru.newfastpizza.cart.exception;

import ru.newfastpizza.cart.model.OrderStatus;
import ru.newfastpizza.common.exception.ConflictException;

/** Недопустимый переход статуса заказа (например, заказ уже отменён клиентом). */
public class InvalidOrderTransitionException extends ConflictException {

    public InvalidOrderTransitionException(OrderStatus from, OrderStatus to) {
        super("Недопустимый переход статуса заказа: " + from + " → " + to);
    }
}
