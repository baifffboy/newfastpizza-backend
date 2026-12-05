package ru.newfastpizza.tracking.exception;

import ru.newfastpizza.common.exception.ForbiddenException;

/** Водитель заблокирован и не может выполнять действия. */
public class DriverBlockedException extends ForbiddenException {

    public DriverBlockedException() {
        super("Учётная запись водителя заблокирована");
    }
}
