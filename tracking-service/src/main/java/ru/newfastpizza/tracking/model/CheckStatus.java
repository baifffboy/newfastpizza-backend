package ru.newfastpizza.tracking.model;

/** Результат проверки кандидата перед допуском к работе (отмечает администратор). */
public enum CheckStatus {
    /** Проверка ещё не проводилась. */
    NOT_CHECKED,
    /** Проверка пройдена. */
    PASSED,
    /** Проверка не пройдена. */
    FAILED
}
