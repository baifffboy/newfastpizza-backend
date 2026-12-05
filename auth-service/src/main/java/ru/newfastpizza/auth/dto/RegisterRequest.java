package ru.newfastpizza.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Регистрация клиента.
 *
 * @param login     логин (латиница, цифры, . _ -)
 * @param password  пароль, 8–72 символа (ограничение BCrypt)
 * @param firstName имя
 * @param lastName  фамилия
 */
@Schema(description = "Регистрация клиента")
public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 64) @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "допустимы латиница, цифры и . _ -")
        String login,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {
}
