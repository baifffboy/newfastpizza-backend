package ru.newfastpizza.auth.exception;

import ru.newfastpizza.common.exception.ConflictException;

/** Пользователь с таким логином уже существует. */
public class LoginAlreadyExistsException extends ConflictException {

    public LoginAlreadyExistsException(String login) {
        super("Логин '" + login + "' уже занят");
    }
}
