package ru.newfastpizza.cart.exception;

import ru.newfastpizza.common.exception.ConflictException;

/** У клиента уже есть активный заказ (не более одного одновременно). */
public class ActiveOrderExistsException extends ConflictException {

    public ActiveOrderExistsException() {
        super("У вас уже есть активный заказ. Новый можно оформить после доставки или отмены текущего");
    }
}
