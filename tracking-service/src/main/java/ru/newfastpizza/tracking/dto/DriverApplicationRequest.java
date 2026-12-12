package ru.newfastpizza.tracking.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Заявка водителя на регистрацию (анкета кандидата).
 *
 * @param lastName          фамилия
 * @param firstName         имя
 * @param login             желаемый логин
 * @param password          пароль (8–72 символа)
 * @param phone             телефон (необязательно): 10–15 цифр, допускается ведущий +
 * @param city              город
 * @param experience        опыт работы курьером (необязательно), например «2 года»
 * @param licenseCategory   категория водительского удостоверения (необязательно: без удостоверения — велосипед или пешком)
 * @param licenseValidUntil срок действия удостоверения (необязательно, не в прошлом)
 * @param vehicle           транспорт, на котором кандидат готов доставлять
 * @param schedule          предпочтительный график (необязательно)
 * @param about             о себе (необязательно)
 * @param dataConsent       согласие на обработку персональных данных — обязательно {@code true}
 */
public record DriverApplicationRequest(
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(min = 3, max = 64) @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "допустимы латиница, цифры и . _ -") String login,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "телефон: 10–15 цифр, допускается ведущий +") String phone,
        @NotBlank @Size(max = 100) String city,
        @Size(max = 100) String experience,
        @Size(max = 20) String licenseCategory,
        @FutureOrPresent(message = "срок действия удостоверения истёк") LocalDate licenseValidUntil,
        @NotBlank @Size(max = 100) String vehicle,
        @Size(max = 100) String schedule,
        @Size(max = 1000) String about,
        @NotNull @AssertTrue(message = "нужно согласие на обработку персональных данных") Boolean dataConsent) {
}
