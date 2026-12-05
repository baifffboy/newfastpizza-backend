package ru.newfastpizza.auth.exception;

import ru.newfastpizza.common.exception.UnauthorizedException;

/** Неверный логин/пароль или недействительный токен. */
public class InvalidCredentialsException extends UnauthorizedException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
