package ru.newfastpizza.common.web;

import java.time.Instant;
import java.util.List;

/**
 * Единый формат ошибки, который возвращают все сервисы.
 *
 * @param timestamp время ошибки
 * @param status    HTTP-статус
 * @param error     краткое название статуса (например, {@code Not Found})
 * @param message   человекочитаемое описание
 * @param path      путь запроса
 * @param details   детали (например, ошибки валидации по полям)
 */
public record ApiError(Instant timestamp, int status, String error, String message, String path, List<String> details) {
}
