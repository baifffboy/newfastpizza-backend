package ru.newfastpizza.tracking.exception;

import ru.newfastpizza.common.exception.ConflictException;

/** Действие невозможно, пока у водителя есть активная доставка. */
public class DriverBusyException extends ConflictException {

    public DriverBusyException(String message) {
        super(message);
    }
}
