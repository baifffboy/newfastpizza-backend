package ru.newfastpizza.auth.exception;

import ru.newfastpizza.common.exception.ForbiddenException;

/** Учётная запись заблокирована администратором. */
public class UserBlockedException extends ForbiddenException {

    public UserBlockedException() {
        super("Учётная запись заблокирована");
    }
}
