package ru.newfastpizza.cart.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Оформление заказа на основе корзины.
 *
 * @param phone   телефон для связи курьера с клиентом
 * @param address адрес доставки
 */
public record CreateOrderRequest(
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "телефон: 10–15 цифр, допускается ведущий +") String phone,
        @NotNull @Valid DeliveryAddress address) {
}
