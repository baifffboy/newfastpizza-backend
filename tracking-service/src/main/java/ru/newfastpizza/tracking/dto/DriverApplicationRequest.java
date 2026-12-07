package ru.newfastpizza.tracking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Заявка водителя на регистрацию.
 *
 * @param lastName  фамилия
 * @param firstName имя
 * @param login     желаемый логин
 * @param password  пароль (8–72 символа)
 * @param phone     телефон (необязательно): 10–15 цифр, допускается ведущий +
 */
public record DriverApplicationRequest(
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(min = 3, max = 64) @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "допустимы латиница, цифры и . _ -") String login,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "телефон: 10–15 цифр, допускается ведущий +") String phone) {
}
