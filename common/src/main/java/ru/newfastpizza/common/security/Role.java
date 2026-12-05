package ru.newfastpizza.common.security;

/**
 * Роли пользователей системы. Роль зашивается в JWT при входе и пробрасывается
 * шлюзом в downstream-сервисы заголовком {@link HeaderNames#USER_ROLE}.
 */
public enum Role {
    /** Клиент (заказывает пиццу). */
    CUSTOMER,
    /** Водитель-курьер. */
    DRIVER,
    /** Администратор компании. */
    ADMIN
}
