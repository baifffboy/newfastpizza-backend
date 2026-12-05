package ru.newfastpizza.cart.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.cart.dto.AddCartItemRequest;
import ru.newfastpizza.cart.dto.CartResponse;
import ru.newfastpizza.cart.dto.SetQuantityRequest;
import ru.newfastpizza.cart.service.CartService;
import ru.newfastpizza.common.security.HeaderNames;

import java.util.UUID;

/** Корзина текущего клиента (CUSTOMER). */
@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
@Tag(name = "Cart", description = "Корзина клиента")
@SecurityRequirement(name = "bearerAuth")
public class CartController {

    private final CartService cartService;

    @Operation(summary = "Получить корзину")
    @GetMapping
    public CartResponse get(@RequestHeader(HeaderNames.USER_ID) UUID userId) {
        return cartService.get(userId);
    }

    @Operation(summary = "Добавить пиццу (количество прибавляется)")
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse addItem(@RequestHeader(HeaderNames.USER_ID) UUID userId,
                                @Valid @RequestBody AddCartItemRequest request) {
        return cartService.addItem(userId, request.menuItemId(), request.quantity());
    }

    @Operation(summary = "Установить количество (0 — удалить)")
    @PatchMapping("/items/{menuItemId}")
    public CartResponse setQuantity(@RequestHeader(HeaderNames.USER_ID) UUID userId,
                                    @PathVariable Long menuItemId,
                                    @Valid @RequestBody SetQuantityRequest request) {
        return cartService.setQuantity(userId, menuItemId, request.quantity());
    }

    @Operation(summary = "Удалить пиццу из корзины")
    @DeleteMapping("/items/{menuItemId}")
    public CartResponse removeItem(@RequestHeader(HeaderNames.USER_ID) UUID userId, @PathVariable Long menuItemId) {
        return cartService.removeItem(userId, menuItemId);
    }

    @Operation(summary = "Очистить корзину")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@RequestHeader(HeaderNames.USER_ID) UUID userId) {
        cartService.clear(userId);
    }
}
