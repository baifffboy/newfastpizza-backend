package ru.newfastpizza.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Первичный администратор, создаваемый при старте, если его ещё нет.
 *
 * @param enabled   создавать ли администратора
 * @param login     логин
 * @param password  пароль (в продакшене задаётся через переменную окружения)
 * @param firstName имя
 * @param lastName  фамилия
 */
@ConfigurationProperties(prefix = "app.bootstrap-admin")
public record BootstrapAdminProperties(boolean enabled, String login, String password, String firstName, String lastName) {
}
